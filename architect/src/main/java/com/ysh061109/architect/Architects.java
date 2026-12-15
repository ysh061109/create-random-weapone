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
		Vec3 cannonCenter = feet.add(forward.scale(1.0)).add(0, 1.4, 0);
		Job job = new Job(player, schem, name, corner, forward, cannonCenter);
		job.cannons.add(spawnCannon(job.level, cannonCenter, forward));
		JOBS.put(player.getUUID(), job);
		Showcases.send(player, ShowcasePacket.BUILDING, name, -1);
		player.level().playSound(null, player.blockPosition(), Sounds.FIRE.get(), SoundSource.PLAYERS, 1f, 1f);
		Particles.burst((ServerLevel) player.level(), Particles.FLASH.get(), target, 20, 0.4, 0.3);
		if (schem.count() < schem.originalCount())
			player.displayClientMessage(Component.translatable("architect.too_big", schem.originalCount(), schem.count()), false);
		if (schem.fallbackCount() > 0)
			player.displayClientMessage(Component.translatable("architect.fallback", schem.fallbackCount()), false);
	}

	/** The virtual cannon: a blueprint cannon item display sitting in front of the player, aimed at the build. */
	private static Display.ItemDisplay spawnCannon(ServerLevel level, Vec3 center, Vec3 forward) {
		Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(center);
		entity.getPersistentData().putBoolean(Ghost.TAG, true);
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		CompoundTag item = new CompoundTag();
		item.putString("id", Items.BLUEPRINT_CANNON.getId().toString());
		item.putByte("Count", (byte) 1);
		tag.put("item", item);
		tag.putString("item_display", "fixed");
		// the barrel runs along +X in the model; turn it so +X points along the forward direction
		float yaw = (float) Math.atan2(-forward.z, forward.x);
		tag.put("transformation", Ghost.transformation(new Vector3f(), new Quaternionf().rotationY(yaw), 1.2f));
		entity.load(tag);
		level.addFreshEntity(entity);
		return entity;
	}

	/**
	 * Points the barrel at {@code aim} with Create's angle: the pitch comes from the vertical, plus 10 degrees, and the
	 * barrel kicks back on each shot. Create's recoil is 11 hundredths of a block on the shot, easing off over 10 ticks.
	 */
	private static void aimCannon(Job job) {
		if (job.cannons.isEmpty())
			return;
		Display.ItemDisplay cannon = job.cannons.get(0);
		Vec3 d = job.aim.subtract(job.cannonCenter);
		double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
		double pitch = Math.toDegrees(Math.atan2(horizontal, d.y * 3 + horizontal * 2)) + 10;
		// the barrel model lies along +X, so its elevation above the horizon is 90 degrees less the pitch from vertical
		Quaternionf rotation = new Quaternionf()
			.rotationY((float) Math.atan2(-d.z, d.x))
			.rotateZ((float) Math.toRadians(90 - pitch));
		int sinceShot = job.timer - job.lastFire;
		double kick = Math.max(0, 11 - sinceShot) / 100.0;
		Vec3 dir = d.normalize().scale(-kick);
		CompoundTag tag = cannon.saveWithoutId(new CompoundTag());
		tag.put("transformation", Ghost.transformation(new Vector3f((float) dir.x, (float) dir.y, (float) dir.z),
			rotation, 1.2f));
		cannon.load(tag);
	}

	public static void choose(Player player, Choice choice) {
		Job job = JOBS.get(player.getUUID());
		if (job != null && job.phase == Phase.CHOOSE) {
			job.choice = choice;
			job.phase = Phase.ACTIVE;
			job.timer = 0;
			job.traveled = 0;
			job.angle = 0;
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
			Vec3 barrel = job.cannonCenter;
			// Create's launch: the arc is 0.6 of the distance high, plus the height difference, and the block
			// leaves 2 blocks out along that arc. The flight takes max(10, 4 * sqrt(distance)) ticks.
			Vec3 distance = target.subtract(barrel);
			double throwHeight = distance.length() * 0.6 + distance.y;
			Vec3 start = barrel.add(distance.add(0, throwHeight, 0).normalize().scale(2));
			int flight = (int) Math.max(10, Math.sqrt(barrel.distanceTo(target)) * 4);
			if (job.nextShot == 1)
				Particles.burst(job.level, ParticleTypes.CLOUD, barrel, 10, 0.3, 0.02); // the first shot puffs smoke
			Ghost projectile = Ghost.spawn(job.level, start.subtract(0.5, 0.5, 0.5), cell.block(), cell.props());
			projectile.resize(FLYING_SCALE);
			job.shots.add(new Shot(index, job.timer, flight, start, target, throwHeight, projectile));
			job.aim = target;
			job.lastFire = job.timer;
			fired = true;
		}
		if (fired) // Create's launch sound is the vanilla explosion; here one plays per tick that fires
			job.level.playSound(null, job.cannonCenter.x, job.cannonCenter.y, job.cannonCenter.z,
				SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.6f, 1f);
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
				double t = elapsed / (double) shot.flight();
				Vec3 p = arc(shot, t);
				// the block turns a full revolution about X and Y over its flight, as Create's does
				shot.ghost().spin(FLYING_SCALE, (float) (2 * Math.PI * t), (float) (2 * Math.PI * t));
				shot.ghost().move(p.subtract(0.5, 0.5, 0.5));
				Particles.burst(job.level, Particles.SPARK.get(), p, 1, 0.04, 0.0);
			}
		}
		if (job.aim == null)
			job.aim = job.corner.add(job.schem.sizeX() / 2.0, job.schem.sizeY() / 2.0, job.schem.sizeZ() / 2.0);
		aimCannon(job);
	}

	/**
	 * Where a flying block is at progress {@code t} (0 at the barrel, 1 at its spot). Create's curve: the horizontal
	 * position moves in a straight line, and the height follows {@code 2(1-t)t * throwHeight + t^2 * dy}.
	 */
	private static Vec3 arc(Shot shot, double t) {
		Vec3 a = shot.start(), b = shot.target();
		double dy = b.y - a.y;
		double y = a.y + 2 * (1 - t) * t * shot.throwHeight() + t * t * dy;
		return new Vec3(a.x + (b.x - a.x) * t, y, a.z + (b.z - a.z) * t);
	}

	private static void sendChoicePrompt(Job job) {
		if (job.player instanceof ServerPlayer serverPlayer)
			Network.sendTo(serverPlayer, new StatePacket(job.phase.ordinal(), job.schem.count(), (int) Math.round(job.damage)));
	}

	/** Moves the whole structure for the chosen maneuver; true once it's done and ready to clean up. */
	private static boolean tickActive(Job job) {
		switch (job.choice) {
			case SLAM -> {
				int rise = Config.SLAM_RISE_TICKS.get(), hold = Config.SLAM_HOLD_TICKS.get();
				int fall = Config.SLAM_FALL_TICKS.get();
				double height = Config.SLAM_HEIGHT.get();
				int dropAt = rise + hold, landAt = dropAt + fall;
				double lift;
				if (job.timer <= rise) {
					double f = job.timer / (double) rise;
					lift = height * f * f * (3 - 2 * f); // smoothstep: eases off at the top
				} else if (job.timer <= dropAt) {
					lift = height;
				} else if (job.timer <= landAt) {
					double g = (job.timer - dropAt) / (double) fall;
					lift = height * (1 - g * g); // the drop speeds up as it falls
				} else {
					// after the impact, the structure bounces a few times and dies down
					double s = job.timer - landAt;
					lift = s < SLAM_SETTLE_TICKS ? 0.35 * Math.exp(-s / 3.0) * Math.abs(Math.sin(s * 1.2)) : 0;
				}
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
		moveGhosts(job);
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

	private static void moveGhosts(Job job) {
		for (int i = 0; i < job.ghosts.size(); i++) {
			Ghost ghost = job.ghosts.get(i);
			if (ghost == null)
				continue;
			Schem.Cell cell = job.schem.cells().get(i);
			ghost.entity().setPos(job.moving.add(cell.x(), cell.y(), cell.z()));
		}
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
