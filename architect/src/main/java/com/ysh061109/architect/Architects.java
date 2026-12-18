package com.ysh061109.architect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.ShowcasePacket;
import com.ysh061109.architect.net.StatePacket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The one job in progress per player, from the moment a schematic is uploaded to the moment it's done attacking. */
@Mod.EventBusSubscriber(modid = Architect.ID)
public final class Architects {
	public enum Phase { FIRE, HOLOGRAM, ASSEMBLE, CHOOSE, ACTIVE }
	public enum Choice { SLAM, ORBIT, LAUNCH }

	/** Ticks the structure wobbles on the ground after a slam lands, before it's removed. */
	private static final int SLAM_SETTLE_TICKS = 10;
	/** The block's size while it flies, as Create draws its launched blocks. */
	private static final float FLYING_SCALE = 0.3f;

	private static final Map<UUID, Job> JOBS = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

	/**
	 * Vanilla keeps one crack overlay per breaker id, so every cracked block needs an id of its own. These start at a
	 * value no entity uses and count up from there.
	 */
	private static final int CRACK_ID_BASE = 0x41524348;
	private static int nextCrackId;
	/** How long the ground stays cracked after a slam, in ticks. */
	private static final int CRACK_TICKS = 100;
	/** The furthest from the middle a crack reaches, in blocks, so a huge build doesn't crack the whole world. */
	private static final int CRACK_REACH = 16;

	/** A ground block showing a crack overlay, which is cleared at {@code until} (game time). */
	record Crack(ServerLevel level, BlockPos pos, int breaker, long until) {}
	private static final List<Crack> CRACKS = new ArrayList<>();

	private Architects() {}

	/**
	 * One block on its way from the barrel to its spot, flown the way Create's schematicannon throws it: along an arc
	 * that is {@code throwHeight} high at the middle, over {@code flight} ticks, spinning as it goes.
	 */
	record Shot(int index, int startTick, int flight, Vec3 start, Vec3 target, double throwHeight, Ghost ghost) {}

	public static final class Job {
		final Player player;
		final ServerLevel level;
		final Schem schem;
		final String name;
		/** One slot per cell, filled when that block lands; the hologram is drawn client-side, not from these. */
		final List<Ghost> ghosts = new ArrayList<>();
		final List<Display.ItemDisplay> cannons = new ArrayList<>();
		final List<Shot> shots = new ArrayList<>();
		final Vec3 corner; // the schematic's own (0,0,0), moves once a maneuver is under way
		final Vec3 forward; // snapped to a cardinal direction, established when the cannon fired
		final Vec3 cannonCenter; // the cannon's pivot, in front of the player
		final double damage;
		final int[] order; // the order blocks are fired in: bottom layer first
		public Phase phase = Phase.FIRE;
		int timer;
		int nextShot;
		int built;
		int lastFire = -1000;
		Vec3 aim; // where the barrel points: the block just fired at, or the structure's middle when idle
		public Choice choice;
		double traveled;
		double angle;
		int segmentEnd; // the active maneuver's current client-side glide ends at this timer value
		final Map<UUID, Integer> lastHit = new HashMap<>();
		Vec3 moving; // current corner position while a maneuver runs

		private Job(Player player, Schem schem, String name, Vec3 corner, Vec3 forward, Vec3 cannonCenter) {
			this.player = player;
			this.level = (ServerLevel) player.level();
			this.schem = schem;
			this.name = name;
			this.corner = corner;
			this.moving = corner;
			this.forward = forward;
			this.cannonCenter = cannonCenter;
			this.damage = Math.min(Config.MAX_DAMAGE.get(),
				Config.BASE_DAMAGE.get() + Config.DAMAGE_PER_BLOCK.get() * schem.count());
			this.order = bottomUpOrder(schem);
			for (int i = 0; i < schem.cells().size(); i++)
				ghosts.add(null);
		}

		public AABB box() {
			return new AABB(moving, moving.add(schem.sizeX(), schem.sizeY(), schem.sizeZ()));
		}
	}

	/** Create-style firing order: the cannon works the structure one layer at a time, from the bottom up. */
	static int[] bottomUpOrder(Schem schem) {
		List<Schem.Cell> cells = schem.cells();
		List<Integer> indices = new ArrayList<>();
		for (int i = 0; i < cells.size(); i++)
			indices.add(i);
		indices.sort(Comparator.<Integer>comparingInt(i -> cells.get(i).y())
			.thenComparingInt(i -> cells.get(i).z())
			.thenComparingInt(i -> cells.get(i).x()));
		return indices.stream().mapToInt(Integer::intValue).toArray();
	}

	public static Job job(Player player) {
		return JOBS.get(player.getUUID());
	}

	public static int cooldownTicks(Player player) {
		Long until = COOLDOWN_UNTIL.get(player.getUUID());
		return until == null ? 0 : (int) Math.max(0, until - player.level().getGameTime());
	}

	/** Starts a build from a freshly uploaded and parsed schematic. */
	public static void begin(Player player, Schem schem) {
		begin(player, schem, "");
	}

	public static void begin(Player player, Schem schem, String name) {
		if (JOBS.containsKey(player.getUUID()) || cooldownTicks(player) > 0)
			return;
		double yaw = Math.round(player.getYRot() / 90.0) * 90.0;
		double rad = Math.toRadians(yaw);
		Vec3 forward = new Vec3(-Math.sin(rad), 0, Math.cos(rad)).normalize();
		Vec3 feet = player.position();
		Vec3 target = feet.add(forward.scale(4));
		Vec3 corner = new Vec3(target.x - schem.sizeX() / 2.0, feet.y, target.z - schem.sizeZ() / 2.0);
		// the blueprint hangs in the air over the build site; blocks pour out of it and fall into place
		Vec3 cannonCenter = new Vec3(target.x, feet.y + schem.sizeY() + SHEET_HEIGHT, target.z);
		Job job = new Job(player, schem, name, corner, forward, cannonCenter);
		job.cannons.add(spawnSheet(job.level, cannonCenter, schem));
		JOBS.put(player.getUUID(), job);
		Showcases.send(player, ShowcasePacket.BUILDING, name, -1);
		player.level().playSound(null, player.blockPosition(), Sounds.FIRE.get(), SoundSource.PLAYERS, 1f, 1f);
		Particles.burst((ServerLevel) player.level(), Particles.FLASH.get(), target, 20, 0.4, 0.3);
		if (schem.count() < schem.originalCount())
			player.displayClientMessage(Component.translatable("architect.too_big", schem.originalCount(), schem.count()), false);
		if (schem.fallbackCount() > 0)
			player.displayClientMessage(Component.translatable("architect.fallback", schem.fallbackCount()), false);
	}

	/** How far above the top of the structure the blueprint hangs, in blocks. */
	private static final double SHEET_HEIGHT = 5.0;

	/** The sheet's size: a margin around the footprint, never smaller than a few blocks. */
	private static float sheetWidth(int size) {
		return Math.max(4, size + 2);
	}

	/** The big floating blueprint: a flat sheet as wide as the build, lying level in the air above it. */
	private static Display.ItemDisplay spawnSheet(ServerLevel level, Vec3 center, Schem schem) {
		Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(center);
		entity.getPersistentData().putBoolean(Ghost.TAG, true);
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		CompoundTag item = new CompoundTag();
		item.putString("id", Items.BLUEPRINT_SHEET.getId().toString());
		item.putByte("Count", (byte) 1);
		tag.put("item", item);
		tag.putString("item_display", "fixed");
		CompoundTag light = new CompoundTag();
		light.putInt("sky", 15);
		light.putInt("block", 15);
		tag.put("brightness", light);
		tag.putFloat("view_range", 4f);
		tag.put("transformation", sheetTransformation(0.05f, 0.05f));
		entity.load(tag);
		level.addFreshEntity(entity);
		unfurl(entity, sheetWidth(schem.sizeX()), sheetWidth(schem.sizeZ()));
		return entity;
	}

	private static CompoundTag sheetTransformation(float sx, float sz) {
		CompoundTag t = Ghost.transformation(new Vector3f(), new Quaternionf(), 1f);
		ListTag scale = new ListTag();
		scale.add(FloatTag.valueOf(sx));
		scale.add(FloatTag.valueOf(1f));
		scale.add(FloatTag.valueOf(sz));
		t.put("scale", scale);
		return t;
	}

	/** The sheet opens out to its full size over a few ticks. */
	private static void unfurl(Display.ItemDisplay sheet, float sx, float sz) {
		CompoundTag tag = sheet.saveWithoutId(new CompoundTag());
		tag.put("transformation", sheetTransformation(sx, sz));
		tag.putInt("interpolation_duration", 8);
		tag.putInt("start_interpolation", 0);
		sheet.load(tag);
	}

	public static void choose(Player player, Choice choice) {
		Job job = JOBS.get(player.getUUID());
		if (job != null && job.phase == Phase.CHOOSE) {
			job.choice = choice;
			job.phase = Phase.ACTIVE;
			job.timer = 0;
			job.traveled = 0;
			job.angle = 0;
			job.segmentEnd = 0;
			job.lastHit.clear();
			job.cannons.forEach(Display.ItemDisplay::discard); // the cannon packs up once the attack starts
			job.cannons.clear();
			Showcases.send(player, ShowcasePacket.CHOSEN, job.name, choice.ordinal());
			var sound = switch (choice) {
				case SLAM -> Sounds.MARCH.get();
				case ORBIT -> Sounds.ORBIT.get();
				case LAUNCH -> Sounds.LAUNCH.get();
			};
			job.level.playSound(null, job.player.blockPosition(), sound, SoundSource.PLAYERS, 1.1f, 1f);
		}
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Crack> it = CRACKS.iterator(); it.hasNext();) {
			Crack crack = it.next();
			if (crack.level().getGameTime() >= crack.until()) {
				crack.level().destroyBlockProgress(crack.breaker(), crack.pos(), -1); // -1 clears the overlay
				it.remove();
			}
		}
		for (var it = JOBS.entrySet().iterator(); it.hasNext();) {
			Job job = it.next().getValue();
			if (!job.player.isAlive()) {
				cleanup(job);
				it.remove();
				continue;
			}
			if (tick(job)) {
				cleanup(job);
				COOLDOWN_UNTIL.put(job.player.getUUID(), job.player.level().getGameTime() + Config.COOLDOWN_SECONDS.get() * 20L);
				it.remove();
			}
		}
	}

	/** Returns true once the job is completely finished and should be removed. */
	private static boolean tick(Job job) {
		job.timer++;
		switch (job.phase) {
			case FIRE -> {
				if (job.timer % 3 == 0)
					Particles.burst(job.level, Particles.BLUEPRINT.get(), job.corner.add(job.schem.sizeX() / 2.0, 0.5,
						job.schem.sizeZ() / 2.0), 3, 0.3, 0.02);
				if (job.timer >= 8) {
					job.phase = Phase.HOLOGRAM;
					job.timer = 0;
					Holograms.show(job.player, job.corner, job.schem, job.order);
					job.level.playSound(null, job.player.blockPosition(), Sounds.HOLOGRAM.get(), SoundSource.PLAYERS, 1f, 1f);
				}
			}
			case HOLOGRAM -> {
				if (job.timer % 6 == 0 && !job.schem.cells().isEmpty()) {
					var cell = job.schem.cells().get(job.player.getRandom().nextInt(job.schem.cells().size()));
					Particles.burst(job.level, Particles.BLUEPRINT.get(), job.corner.add(cell.x() + 0.5, cell.y() + 0.5,
						cell.z() + 0.5), 1, 0.15, 0.01);
				}
				if (job.timer >= Config.HOLOGRAM_TICKS.get()) {
					job.phase = Phase.ASSEMBLE;
					job.timer = 0;
					job.level.playSound(null, job.player.blockPosition(), Sounds.ASSEMBLE.get(), SoundSource.PLAYERS, 1f, 1f);
				}
			}
			case ASSEMBLE -> {
				tickAssembly(job);
				if (job.built >= job.order.length && job.shots.isEmpty() && job.timer >= Config.ASSEMBLE_TICKS.get()) {
					job.phase = Phase.CHOOSE;
					job.timer = 0;
					Holograms.off(job.player);
					sendChoicePrompt(job);
					Showcases.send(job.player, ShowcasePacket.CHOOSING, job.name, -1);
				}
			}
			case CHOOSE -> {
				if (job.timer >= Config.CHOICE_TIMEOUT_SECONDS.get() * 20)
					choose(job.player, Choice.LAUNCH);
			}
			case ACTIVE -> {
				return tickActive(job);
			}
		}
		return false;
	}

	/**
	 * The cannon fires a few blocks per tick, spread over ASSEMBLE_TICKS. Each block leaves the barrel as a real
	 * block display, arcs through the air, and lands on its spot (where it becomes part of the structure).
	 */
	private static void tickAssembly(Job job) {
		int total = job.order.length;
		int perTick = total == 0 ? 0 : (int) Math.ceil(total / (double) Math.max(1, Config.ASSEMBLE_TICKS.get()));
		boolean fired = false;
		for (int k = 0; k < perTick && job.nextShot < total; k++) {
			int index = job.order[job.nextShot++];
			Schem.Cell cell = job.schem.cells().get(index);
			Vec3 target = job.corner.add(cell.x() + 0.5, cell.y() + 0.5, cell.z() + 0.5);
			// the block slips out of the sheet right above its spot and falls straight down onto it
			Vec3 start = new Vec3(target.x, job.cannonCenter.y - 0.3, target.z);
			double drop = start.y - target.y;
			int flight = (int) Math.max(8, Math.sqrt(Math.max(1, drop)) * 3.5);
			Ghost projectile = Ghost.spawn(job.level, start.subtract(0.5, 0.5, 0.5), cell.block(), cell.props());
			Shot shot = new Shot(index, job.timer, flight, start, target, 0, projectile);
			flightPose(shot, 0, 0);
			job.shots.add(shot);
			job.aim = target;
			job.lastFire = job.timer;
			fired = true;
		}
		if (fired && job.timer % 4 == 1)
			job.level.playSound(null, job.cannonCenter.x, job.cannonCenter.y, job.cannonCenter.z,
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5f, 1.4f);
		for (Iterator<Shot> it = job.shots.iterator(); it.hasNext();) {
			Shot shot = it.next();
			int elapsed = job.timer - shot.startTick();
			if (elapsed >= shot.flight()) {
				// landed: the flying block becomes the real one in the structure
				shot.ghost().move(shot.target().subtract(0.5, 0.5, 0.5));
				shot.ghost().resize(1f);
				shot.ghost().built(2);
				job.ghosts.set(shot.index(), shot.ghost());
				Particles.burst(job.level, Particles.SPARK.get(), shot.target(), 4, 0.35, 0.05);
				job.built++;
				it.remove();
				Holograms.progress(job.player, job.built);
			} else {
				// the fall is animated by the client in three glides; the server only sends an update at each seam
				int f = shot.flight();
				int b1 = Math.max(2, Math.round(f * 0.45f)), b2 = Math.max(b1 + 1, Math.round(f * 0.8f));
				if (elapsed == 1)
					flightPose(shot, (double) b1 / f, b1 - 1);
				else if (elapsed == b1)
					flightPose(shot, (double) b2 / f, b2 - b1);
				else if (elapsed == b2)
					flightPose(shot, 1.0, f - b2);
				if (elapsed % 6 == 0 && shot.index() % 4 == 0)
					Particles.burst(job.level, Particles.BLUEPRINT.get(), arc(shot, elapsed / (double) f), 1, 0.05, 0.0);
			}
		}
	}

	/** Sends the glide to where the falling block is at progress t (0 at the sheet, 1 at its spot). */
	private static void flightPose(Shot shot, double t, int ticks) {
		float drop = (float) ((shot.target().y - shot.start().y) * t * t);
		float size = (float) (FLYING_SCALE + (1 - FLYING_SCALE) * t);
		float turn = (float) (Math.PI * 0.5 * (1 - t));
		shot.ghost().glide(new org.joml.Vector3f(0, drop, 0), size, turn, turn, ticks);
	}

	/**
	 * Where a falling block is at progress {@code t} (0 at the sheet, 1 at its spot).
	 */
	private static Vec3 arc(Shot shot, double t) {
		Vec3 a = shot.start(), b = shot.target();
		double fall = t * t; // gravity: slow out of the sheet, quick at the end
		return new Vec3(a.x, a.y + (b.y - a.y) * fall, a.z);
	}

	private static void sendChoicePrompt(Job job) {
		if (job.player instanceof ServerPlayer serverPlayer)
			Network.sendTo(serverPlayer, new StatePacket(job.phase.ordinal(), job.schem.count(), (int) Math.round(job.damage)));
	}

	/** Moves the whole structure for the chosen maneuver; true once it's done and ready to clean up. */
	private static boolean tickActive(Job job) {
		switch (job.choice) {
			case SLAM -> {
				int landAt = Config.SLAM_RISE_TICKS.get() + Config.SLAM_HOLD_TICKS.get() + Config.SLAM_FALL_TICKS.get();
				double lift = slamLift(job.timer);
				if (job.timer == landAt)
					slamImpact(job);
				job.moving = job.corner.add(0, lift, 0);
				if (job.timer >= landAt + SLAM_SETTLE_TICKS)
					return true;
			}
			case ORBIT -> {
				job.angle += Config.ORBIT_SPEED.get();
				double r = Config.ORBIT_RADIUS.get();
				Vec3 center = job.player.position();
				Vec3 offset = new Vec3(Math.cos(job.angle), 0, Math.sin(job.angle)).scale(r);
				job.moving = center.add(offset).subtract(job.schem.sizeX() / 2.0, 0, job.schem.sizeZ() / 2.0);
				damageOverlapping(job, false);
				if (job.timer >= Config.ORBIT_TICKS.get())
					return true;
			}
			case LAUNCH -> {
				double speed = Config.LAUNCH_SPEED.get();
				job.moving = job.moving.add(job.forward.scale(speed));
				job.traveled += speed;
				if (damageOverlapping(job, true))
					return true;
				if (job.traveled >= Config.LAUNCH_RANGE.get())
					return true;
			}
		}
		glideGhosts(job);
		return false;
	}

	/** The drop lands: everything under the structure's footprint takes the hit and is knocked away from its middle. */
	private static void slamImpact(Job job) {
		Vec3 middle = job.corner.add(job.schem.sizeX() / 2.0, 0, job.schem.sizeZ() / 2.0);
		AABB box = new AABB(job.corner.x - 1, job.corner.y - 0.5, job.corner.z - 1,
			job.corner.x + job.schem.sizeX() + 1, job.corner.y + 2.5, job.corner.z + job.schem.sizeZ() + 1);
		List<LivingEntity> hit = job.level.getEntitiesOfClass(LivingEntity.class, box,
			e -> e != job.player && e.isAlive() && !e.isSpectator());
		// the ground under the drop: its block is what gets thrown up as dust
		BlockPos under = BlockPos.containing(middle.x, job.corner.y - 0.5, middle.z);
		BlockState ground = job.level.getBlockState(under);
		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
		for (LivingEntity target : hit) {
			target.hurt(job.level.damageSources().playerAttack(job.player), (float) job.damage);
			target.knockback(0.9, middle.x - target.getX(), middle.z - target.getZ());
			Particles.burst(job.level, dust, target.getBoundingBox().getCenter(), 14, 0.3, 0.15);
		}
		double radius = Math.max(job.schem.sizeX(), job.schem.sizeZ()) / 2.0 + 1.5;
		Particles.burst(job.level, dust, middle.add(0, 0.2, 0), 140, radius * 0.6, 0.4);
		// a ring of dust puffs that races outward from the footprint's edge
		for (int k = 0; k < 24; k++) {
			double a = 2 * Math.PI * k / 24;
			Particles.burst(job.level, ParticleTypes.POOF,
				new Vec3(middle.x + Math.cos(a) * radius, job.corner.y + 0.2, middle.z + Math.sin(a) * radius), 1, 0.05, 0.08);
		}
		Particles.burst(job.level, ParticleTypes.EXPLOSION, middle.add(0, 0.5, 0), 3, radius * 0.4, 0.0);
		cracks(job, middle, radius);
		job.level.playSound(null, middle.x, middle.y, middle.z, Sounds.IMPACT.get(), SoundSource.PLAYERS, 1.4f, 0.8f);
	}

	/**
	 * Cracks the ground under the drop with vanilla's block-break overlay, so every nearby player sees it. The cracks
	 * are densest near the middle and thin out toward the rim, and clear themselves after CRACK_TICKS.
	 */
	private static void cracks(Job job, Vec3 middle, double radius) {
		int reach = Math.min(CRACK_REACH, (int) Math.ceil(radius) + 1);
		int cx = Mth.floor(middle.x), cz = Mth.floor(middle.z), y = Mth.floor(job.corner.y) - 1;
		long until = job.level.getGameTime() + CRACK_TICKS;
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				double d = Math.hypot(dx, dz);
				if (d > reach || job.player.getRandom().nextFloat() < 0.45f)
					continue; // only some blocks crack, so the cracks read as lines rather than a flat tint
				BlockPos pos = new BlockPos(cx + dx, y, cz + dz);
				if (job.level.getBlockState(pos).isAir())
					continue;
				int stage = Mth.clamp((int) Math.round(7 * (1 - d / reach) + job.player.getRandom().nextInt(3)), 1, 8);
				int breaker = CRACK_ID_BASE + nextCrackId++;
				job.level.destroyBlockProgress(breaker, pos, stage);
				CRACKS.add(new Crack(job.level, pos, breaker, until));
			}
		}
	}

	/** How high the slam has lifted the structure {@code t} ticks into the maneuver. */
	private static double slamLift(int t) {
		int rise = Config.SLAM_RISE_TICKS.get(), hold = Config.SLAM_HOLD_TICKS.get();
		int fall = Config.SLAM_FALL_TICKS.get();
		double height = Config.SLAM_HEIGHT.get();
		int dropAt = rise + hold, landAt = dropAt + fall;
		if (t <= rise) {
			double f = t / (double) rise;
			return height * f * f * (3 - 2 * f); // smoothstep: eases off at the top
		}
		if (t <= dropAt)
			return height;
		if (t <= landAt) {
			double g = (t - dropAt) / (double) fall;
			return height * (1 - g * g); // the drop speeds up as it falls
		}
		// after the impact, the structure bounces a few times and dies down
		double s = t - landAt;
		return s < SLAM_SETTLE_TICKS ? 0.35 * Math.exp(-s / 3.0) * Math.abs(Math.sin(s * 1.2)) : 0;
	}

	/** Where the structure's corner is {@code t} ticks into the active maneuver. */
	private static Vec3 pose(Job job, int t) {
		return switch (job.choice) {
			case SLAM -> job.corner.add(0, slamLift(t), 0);
			case ORBIT -> {
				double a = Config.ORBIT_SPEED.get() * t, r = Config.ORBIT_RADIUS.get();
				yield job.player.position().add(Math.cos(a) * r, 0, Math.sin(a) * r)
					.subtract(job.schem.sizeX() / 2.0, 0, job.schem.sizeZ() / 2.0);
			}
			case LAUNCH -> job.corner.add(job.forward.scale(Config.LAUNCH_SPEED.get() * t));
		};
	}

	/**
	 * Moves what everyone sees. Instead of teleporting every block every tick (thousands of updates a tick for a big
	 * blueprint, which stalls the server and loses blocks for other players), each block gets one glide per stretch
	 * and the client animates the rest.
	 */
	private static void glideGhosts(Job job) {
		if (job.timer < job.segmentEnd)
			return;
		int rise = Config.SLAM_RISE_TICKS.get(), hold = Config.SLAM_HOLD_TICKS.get(), fall = Config.SLAM_FALL_TICKS.get();
		int len = switch (job.choice) {
			case SLAM -> job.timer < rise ? Math.max(1, rise / 3) : job.timer < rise + hold ? rise + hold - job.timer + 1
				: job.timer < rise + hold + fall ? Math.max(1, fall / 4) : 3;
			case ORBIT -> 4;
			case LAUNCH -> Math.max(1, (int) Math.ceil((Config.LAUNCH_RANGE.get() - job.traveled) / Config.LAUNCH_SPEED.get()));
		};
		Vec3 to = pose(job, job.timer + len).subtract(job.corner);
		org.joml.Vector3f offset = new org.joml.Vector3f((float) to.x, (float) to.y, (float) to.z);
		for (Ghost ghost : job.ghosts)
			if (ghost != null)
				ghost.glide(offset, 1f, 0f, 0f, len);
		job.segmentEnd = job.timer + len;
	}

	/** Hurts the first (or every, for the lingering maneuvers) living thing the box touches; true on a hit. */
	private static boolean damageOverlapping(Job job, boolean stopOnHit) {
		AABB box = job.box();
		List<LivingEntity> hit = job.level.getEntitiesOfClass(LivingEntity.class, box,
			e -> e != job.player && e.isAlive() && !e.isSpectator());
		boolean any = false;
		for (LivingEntity target : hit) {
			if (!stopOnHit) {
				Integer last = job.lastHit.get(target.getUUID());
				int now = (int) job.level.getGameTime();
				if (last != null && now - last < Config.HIT_INTERVAL_TICKS.get())
					continue;
				job.lastHit.put(target.getUUID(), now);
			}
			target.hurt(job.level.damageSources().playerAttack(job.player), (float) job.damage);
			target.knockback(1.0, job.player.getX() - target.getX(), job.player.getZ() - target.getZ());
			Particles.burst(job.level, Particles.FLASH.get(), target.getBoundingBox().getCenter(), 14, 0.3, 0.2);
			job.level.playSound(null, target.blockPosition(), Sounds.IMPACT.get(), SoundSource.PLAYERS, 1.1f, 1f);
			any = true;
			if (stopOnHit)
				return true;
		}
		return stopOnHit && any;
	}

	/** Removes the job's virtual entities without telling anyone; used when the server itself is going down. */
	private static void discard(Job job) {
		job.ghosts.forEach(g -> {
			if (g != null)
				g.remove();
		});
		job.shots.forEach(s -> s.ghost().remove());
		job.shots.clear();
		job.cannons.forEach(Display.ItemDisplay::discard);
	}

	/** Removes the job's virtual entities, hides the hologram and tells every tracking client the sheet is closed. */
	private static void cleanup(Job job) {
		discard(job);
		Holograms.off(job.player);
		Showcases.send(job.player, ShowcasePacket.CLOSED, "", -1);
	}

	public static void cancel(Player player) {
		Job job = JOBS.remove(player.getUUID());
		if (job != null)
			cleanup(job);
	}

	/** 죽거나 다른 차원으로 가거나 다시 태어나면 머리 위 청사진과 홀로그램을 모두 접습니다. */
	private static void closeAll(Player player) {
		cancel(player);
		Showcases.send(player, ShowcasePacket.CLOSED, "", -1);
		Holograms.off(player);
	}

	@SubscribeEvent
	public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
		if (event.getEntity() instanceof Player player)
			closeAll(player);
	}

	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
		closeAll(event.getEntity());
	}

	@SubscribeEvent
	public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		closeAll(event.getEntity());
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		cancel(event.getEntity());
		COOLDOWN_UNTIL.remove(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		JOBS.values().forEach(Architects::discard);
		JOBS.clear();
		COOLDOWN_UNTIL.clear();
		CRACKS.clear();
	}
}
