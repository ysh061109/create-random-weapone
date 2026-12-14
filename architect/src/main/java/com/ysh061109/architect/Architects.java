package com.ysh061109.architect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ysh061109.architect.net.ChoicePacket;
import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.StatePacket;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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
	public enum Choice { FORWARD, ORBIT, LAUNCH }

	private static final Map<UUID, Job> JOBS = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

	private Architects() {}

	public static final class Job {
		final Player player;
		final ServerLevel level;
		final Schem schem;
		final List<Ghost> ghosts = new ArrayList<>();
		final Vec3 corner; // the schematic's own (0,0,0), moves once a maneuver is under way
		final Vec3 forward; // snapped to a cardinal direction, established when the cannon fired
		final double damage;
		final int[] order;
		public Phase phase = Phase.FIRE;
		int timer;
		int built;
		public Choice choice;
		double traveled;
		double angle;
		final Map<UUID, Integer> lastHit = new HashMap<>();
		Vec3 moving; // current corner position while a maneuver runs

		private Job(Player player, Schem schem, Vec3 corner, Vec3 forward) {
			this.player = player;
			this.level = (ServerLevel) player.level();
			this.schem = schem;
			this.corner = corner;
			this.moving = corner;
			this.forward = forward;
			this.damage = Math.min(Config.MAX_DAMAGE.get(),
				Config.BASE_DAMAGE.get() + Config.DAMAGE_PER_BLOCK.get() * schem.count());
			this.order = shuffledOrder(schem.count());
		}

		public AABB box() {
			return new AABB(moving, moving.add(schem.sizeX(), schem.sizeY(), schem.sizeZ()));
		}
	}

	private static int[] shuffledOrder(int count) {
		int[] order = new int[count];
		for (int i = 0; i < count; i++)
			order[i] = i;
		var random = net.minecraft.util.RandomSource.create();
		for (int i = count - 1; i > 0; i--) {
			int j = random.nextInt(i + 1);
			int t = order[i];
			order[i] = order[j];
			order[j] = t;
		}
		return order;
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
		if (JOBS.containsKey(player.getUUID()) || cooldownTicks(player) > 0)
			return;
		double yaw = Math.round(player.getYRot() / 90.0) * 90.0;
		double rad = Math.toRadians(yaw);
		Vec3 forward = new Vec3(-Math.sin(rad), 0, Math.cos(rad)).normalize();
		Vec3 feet = player.position();
		Vec3 target = feet.add(forward.scale(4));
		Vec3 corner = new Vec3(target.x - schem.sizeX() / 2.0, feet.y, target.z - schem.sizeZ() / 2.0);
		Job job = new Job(player, schem, corner, forward);
		JOBS.put(player.getUUID(), job);
		player.level().playSound(null, player.blockPosition(), Sounds.FIRE.get(), SoundSource.PLAYERS, 1f, 1f);
		Particles.burst((ServerLevel) player.level(), Particles.FLASH.get(), target, 20, 0.4, 0.3);
		if (schem.count() < schem.originalCount())
			player.displayClientMessage(Component.translatable("architect.too_big", schem.originalCount(), schem.count()), false);
		if (schem.fallbackCount() > 0)
			player.displayClientMessage(Component.translatable("architect.fallback", schem.fallbackCount()), false);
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
				int total = job.order.length;
				int target = total == 0 ? 0
					: Math.min(total, (int) Math.ceil(total * (double) job.timer / Config.ASSEMBLE_TICKS.get()));
				while (job.built < target) {
					Ghost ghost = job.ghosts.get(job.order[job.built]);
					ghost.built(2);
					job.built++;
				}
				if (job.timer % 4 == 0)
					Particles.burst(job.level, Particles.SPARK.get(), job.corner.add(job.schem.sizeX() / 2.0, job.schem.sizeY() / 2.0,
						job.schem.sizeZ() / 2.0), 2, job.schem.sizeX() * 0.4, 0.02);
				if (job.built >= total && job.timer >= Config.ASSEMBLE_TICKS.get()) {
					job.phase = Phase.CHOOSE;
					job.timer = 0;
					sendChoicePrompt(job);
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

	private static void cleanup(Job job) {
		job.ghosts.forEach(Ghost::remove);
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
		JOBS.values().forEach(Architects::cleanup);
		JOBS.clear();
		COOLDOWN_UNTIL.clear();
	}
}
