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

import com.ysh061109.architect.net.ShowcasePacket;
import com.ysh061109.architect.net.StatePacket;
import com.ysh061109.architect.net.Network;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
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
	public enum Choice { FORWARD, ORBIT, LAUNCH }

	/** Ticks a block spends in the air between the cannon's muzzle and its place in the structure. */
	private static final int FLIGHT_TICKS = 6;

	private static final Map<UUID, Job> JOBS = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

	private Architects() {}

	/** One block on its way from the muzzle to its spot. */
	record Shot(int index, int startTick, Vec3 target) {}

	public static final class Job {
		final Player player;
		final ServerLevel level;
		final Schem schem;
		final String name;
		final List<Ghost> ghosts = new ArrayList<>();
		final List<Display.ItemDisplay> cannons = new ArrayList<>();
		final List<Shot> shots = new ArrayList<>();
		final Vec3 corner; // the schematic's own (0,0,0), moves once a maneuver is under way
		final Vec3 forward; // snapped to a cardinal direction, established when the cannon fired
		final Vec3 muzzle; // where the cannon fires the blocks from
		final double damage;
		final int[] order; // the order blocks are fired in: bottom layer first
		public Phase phase = Phase.FIRE;
		int timer;
		int nextShot;
		int built;
		public Choice choice;
		double traveled;
		double angle;
		final Map<UUID, Integer> lastHit = new HashMap<>();
		Vec3 moving; // current corner position while a maneuver runs

		private Job(Player player, Schem schem, String name, Vec3 corner, Vec3 forward, Vec3 muzzle) {
			this.player = player;
			this.level = (ServerLevel) player.level();
			this.schem = schem;
			this.name = name;
			this.corner = corner;
			this.moving = corner;
			this.forward = forward;
			this.muzzle = muzzle;
			this.damage = Math.min(Config.MAX_DAMAGE.get(),
				Config.BASE_DAMAGE.get() + Config.DAMAGE_PER_BLOCK.get() * schem.count());
			this.order = bottomUpOrder(schem);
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
		Vec3 cannon = feet.add(forward.scale(1.0)).add(0, 1.4, 0);
		Job job = new Job(player, schem, name, corner, forward, cannon.add(forward.scale(0.9)));
		job.cannons.add(spawnCannon(job.level, cannon, forward));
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
		// the barrel runs along +X in the model; turn it so +X points along the forward direction
		float yaw = (float) Math.atan2(-forward.z, forward.x);
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		CompoundTag item = new CompoundTag();
		item.putString("id", Items.BLUEPRINT_CANNON.getId().toString());
		item.putByte("Count", (byte) 1);
		tag.put("item", item);
		tag.putString("item_display", "fixed");
		tag.put("transformation", Ghost.transformation(new Vector3f(), new Quaternionf().rotationY(yaw), 1.2f));
		entity.load(tag);
		level.addFreshEntity(entity);
		return entity;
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
				case FORWARD -> Sounds.MARCH.get();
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
					spawnHologram(job);
					job.phase = Phase.HOLOGRAM;
					job.timer = 0;
					job.level.playSound(null, job.player.blockPosition(), Sounds.HOLOGRAM.get(), SoundSource.PLAYERS, 1f, 1f);
				}
			}
			case HOLOGRAM -> {
				if (job.timer % 6 == 0 && !job.ghosts.isEmpty()) {
					Ghost ghost = job.ghosts.get(job.player.getRandom().nextInt(job.ghosts.size()));
					Particles.burst(job.level, Particles.BLUEPRINT.get(), ghost.entity().position(), 1, 0.15, 0.01);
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

	/** The cannon fires a few blocks per tick, spread over ASSEMBLE_TICKS; each one flies in and lands on its spot. */
	private static void tickAssembly(Job job) {
		int total = job.order.length;
		int perTick = total == 0 ? 0 : (int) Math.ceil(total / (double) Math.max(1, Config.ASSEMBLE_TICKS.get()));
		for (int k = 0; k < perTick && job.nextShot < total; k++) {
			int index = job.order[job.nextShot++];
			Schem.Cell cell = job.schem.cells().get(index);
			job.shots.add(new Shot(index, job.timer, job.corner.add(cell.x(), cell.y(), cell.z())));
		}
		if (perTick > 0 && job.timer % 4 == 0)
			job.level.playSound(null, job.player.blockPosition(), Sounds.FIRE.get(), SoundSource.PLAYERS, 0.35f,
				1.3f + job.player.getRandom().nextFloat() * 0.2f);
		for (Iterator<Shot> it = job.shots.iterator(); it.hasNext();) {
			Shot shot = it.next();
			double f = (job.timer - shot.startTick()) / (double) FLIGHT_TICKS;
			Vec3 center = shot.target().add(0.5, 0.5, 0.5);
			if (f >= 1) {
				job.ghosts.get(shot.index()).built(2);
				Particles.burst(job.level, Particles.SPARK.get(), center, 4, 0.35, 0.05);
				job.built++;
				it.remove();
			} else {
				// a shallow arc from the muzzle to the target
				Vec3 p = job.muzzle.lerp(center, f).add(0, Math.sin(Math.PI * f) * 1.2, 0);
				Particles.burst(job.level, Particles.SPARK.get(), p, 1, 0.04, 0.0);
			}
		}
	}

	private static void spawnHologram(Job job) {
		for (Schem.Cell cell : job.schem.cells()) {
			Vec3 pos = job.corner.add(cell.x(), cell.y(), cell.z());
			Ghost ghost = Ghost.spawn(job.level, pos, cell.block(), cell.props());
			ghost.hologram(true);
			job.ghosts.add(ghost);
		}
	}

	private static void sendChoicePrompt(Job job) {
		if (job.player instanceof ServerPlayer serverPlayer)
			Network.sendTo(serverPlayer, new StatePacket(job.phase.ordinal(), job.schem.count(), (int) Math.round(job.damage)));
	}

	/** Moves the whole structure for the chosen maneuver; true once it's done and ready to clean up. */
	private static boolean tickActive(Job job) {
		switch (job.choice) {
			case FORWARD -> {
				double speed = Config.FORWARD_SPEED.get();
				job.moving = job.moving.add(job.forward.scale(speed));
				job.traveled += speed;
				damageOverlapping(job, false);
				if (job.timer >= Config.FORWARD_TICKS.get())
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

	private static void moveGhosts(Job job) {
		for (int i = 0; i < job.ghosts.size(); i++) {
			Schem.Cell cell = job.schem.cells().get(i);
			job.ghosts.get(i).entity().setPos(job.moving.add(cell.x(), cell.y(), cell.z()));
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
		job.ghosts.forEach(Ghost::remove);
		job.cannons.forEach(Display.ItemDisplay::discard);
	}

	/** Removes the job's virtual entities and tells every tracking client that this player's sheet is closed. */
	private static void cleanup(Job job) {
		discard(job);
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
	}
}
