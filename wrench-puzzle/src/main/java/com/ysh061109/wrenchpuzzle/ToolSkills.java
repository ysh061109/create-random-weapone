package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Attack skills made from Create's own machines, for a player who carries the wrench plus a drill and/or a saw.
 * They turn what people already do with those machines into moves: a drill grinds whatever it touches and shoves it
 * back, a row of drills on a moving contraption levels the ground in front of it, and a saw blade cuts everything it
 * spins through.
 */
public final class ToolSkills {
	public static final String DRILL_ITEM = "create:mechanical_drill", SAW_ITEM = "create:mechanical_saw";

	private static final List<Skill> ACTIVE = new ArrayList<>();
	private static final Map<UUID, Long> READY = new HashMap<>();

	private ToolSkills() {}

	public static boolean hasDrill(Player player) {
		return carries(player, DRILL_ITEM);
	}

	public static boolean hasSaw(Player player) {
		return carries(player, SAW_ITEM);
	}

	private static boolean carries(Player player, String id) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id))
				return true;
		}
		return false;
	}

	public static int active() {
		return ACTIVE.size();
	}

	/** Starts a skill (see the constants in {@link com.ysh061109.wrenchpuzzle.net.MenuPacket}); false if it cannot. */
	public static boolean use(Player player, int action) {
		if (!(player.level() instanceof ServerLevel level) || !Puzzles.isWrench(player.getMainHandItem()))
			return false;
		boolean drill = action == com.ysh061109.wrenchpuzzle.net.MenuPacket.DRILL
			|| action == com.ysh061109.wrenchpuzzle.net.MenuPacket.BULLDOZE;
		boolean saw = action == com.ysh061109.wrenchpuzzle.net.MenuPacket.SAW;
		if (!(drill && hasDrill(player)) && !(saw && hasSaw(player)))
			return false;
		long now = level.getGameTime();
		long ready = READY.getOrDefault(player.getUUID(), 0L);
		if (ready > now) {
			player.displayClientMessage(Component.translatable("wrenchpuzzle.tool.cooldown", (ready - now + 19) / 20)
				.withStyle(ChatFormatting.RED), true);
			return false;
		}
		READY.put(player.getUUID(), now + Config.TOOL_COOLDOWN_SECONDS.get() * 20L);
		switch (action) {
			case com.ysh061109.wrenchpuzzle.net.MenuPacket.DRILL -> ACTIVE.add(new DrillStab(player, level));
			case com.ysh061109.wrenchpuzzle.net.MenuPacket.BULLDOZE -> ACTIVE.add(new Bulldoze(player, level));
			default -> ACTIVE.add(new SawSpin(player, level));
		}
		return true;
	}

	static void tickAll() {
		for (Iterator<Skill> it = ACTIVE.iterator(); it.hasNext();) {
			Skill skill = it.next();
			if (!skill.step()) {
				skill.ghosts.forEach(Ghost::remove);
				it.remove();
			}
		}
	}

	static void clear() {
		ACTIVE.forEach(s -> s.ghosts.forEach(Ghost::remove));
		ACTIVE.clear();
		READY.clear();
	}

	public static void resetCooldown(Player player) {
		READY.remove(player.getUUID());
	}

	private abstract static class Skill {
		final Player owner;
		final ServerLevel level;
		final List<Ghost> ghosts = new ArrayList<>();
		final Vec3 spawn;
		int age;

		Skill(Player owner, ServerLevel level) {
			this.owner = owner;
			this.level = level;
			this.spawn = owner.getEyePosition();
		}

		abstract boolean step();

		Ghost add(String item, float scale) {
			Ghost ghost = Ghost.spawn(level, spawn, item, new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale));
			ghosts.add(ghost);
			return ghost;
		}

		void place(Ghost ghost, Vec3 at, Quaternionf rotation, float scale) {
			ghost.move(at.subtract(spawn).toVector3f(), rotation, new Vector3f(scale, scale, scale), 2);
		}

		List<LivingEntity> near(Vec3 centre, double radius) {
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius),
				e -> e != owner && e.isAlive() && !e.isSpectator() && e.getBoundingBox().inflate(0.3).distanceToSqr(centre) <= radius * radius);
		}

		void hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0; // the blades keep cutting: every pass counts
			target.hurt(level.damageSources().playerAttack(owner), (float) amount);
		}
	}

	/** A drill held out in front: it grinds everything it touches and shoves it back, like one on a contraption. */
	private static final class DrillStab extends Skill {
		private static final int TICKS = 24, EVERY = 3;
		private final Ghost drill = add(DRILL_ITEM, 1.1f);

		DrillStab(Player owner, ServerLevel level) {
			super(owner, level);
			level.playSound(null, owner.blockPosition(), Sounds.START.get(), SoundSource.PLAYERS, 1f, 0.6f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			Vec3 look = owner.getLookAngle();
			Vec3 tip = owner.getEyePosition().add(look.scale(2.0));
			Quaternionf rotation = new Quaternionf().rotateAxis(age * 1.3f, look.toVector3f());
			place(drill, tip, rotation, 1.1f);
			Particles.burst(level, Particles.SPARK.get(), tip.add(look.scale(0.5)), 3, 0.25, 0.12);
			if (age % EVERY == 0) {
				double each = Config.DRILL_DAMAGE.get() / (double) (TICKS / EVERY);
				for (LivingEntity target : near(tip.add(look.scale(0.4)), 1.7)) {
					hurt(target, each);
					target.setDeltaMovement(target.getDeltaMovement().add(look.x * 0.28, 0.05, look.z * 0.28));
					target.hurtMarked = true;
					Particles.burst(level, Particles.SMOKE.get(), target.getBoundingBox().getCenter(), 3, 0.3, 0.03);
				}
				level.playSound(null, tip.x, tip.y, tip.z, Sounds.SMASH.get(), SoundSource.PLAYERS, 0.5f, 1.6f + (age % 6) * 0.05f);
			}
			return true;
		}
	}

	/** Three drills in a row roll forward and level a strip of ground; whatever stands in the way is hurt and pushed. */
	private static final class Bulldoze extends Skill {
		private static final int PER_STEP = 2;
		private final Vec3 start, forward, side;
		private final int length;
		private final Ghost[] heads = new Ghost[3];
		private final Set<UUID> hit = new HashSet<>();
		private final double floor;

		Bulldoze(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 look = owner.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0, look.z);
			this.forward = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.start = owner.position();
			this.floor = Math.floor(owner.getY() + 0.01);
			this.length = Config.BULLDOZE_LENGTH.get();
			for (int i = 0; i < heads.length; i++)
				heads[i] = add(DRILL_ITEM, 1.0f);
			level.playSound(null, owner.blockPosition(), Sounds.LAUNCH.get(), SoundSource.PLAYERS, 1f, 0.5f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || age >= length * PER_STEP)
				return false;
			age++;
			double dist = 1.8 + age / (double) PER_STEP;
			Vec3 front = start.add(forward.scale(dist));
			Quaternionf rotation = new Quaternionf().rotateAxis(age * 1.4f, forward.toVector3f());
			for (int i = 0; i < heads.length; i++) {
				Vec3 at = new Vec3(front.x, floor + 1.0, front.z).add(side.scale(i - 1));
				place(heads[i], at, rotation, 1.0f);
			}
			Particles.burst(level, Particles.SMOKE.get(), new Vec3(front.x, floor + 0.6, front.z), 4, 1.0, 0.04);
			Particles.burst(level, Particles.SPARK.get(), new Vec3(front.x, floor + 1.0, front.z), 3, 1.0, 0.12);
			if (age % PER_STEP == 0) {
				if (Config.BULLDOZE_BLOCKS.get())
					level_(front);
				for (LivingEntity target : near(new Vec3(front.x, floor + 1.0, front.z), 2.4)) {
					if (hit.add(target.getUUID()))
						hurt(target, Config.BULLDOZE_DAMAGE.get());
					target.setDeltaMovement(target.getDeltaMovement().add(forward.x * 0.7, 0.12, forward.z * 0.7));
					target.hurtMarked = true;
				}
				level.playSound(null, front.x, floor, front.z, Sounds.SMASH.get(), SoundSource.PLAYERS, 0.8f, 0.7f);
			}
			return true;
		}

		/** Breaks the 3-wide, 3-high column at this distance, leaving the floor: unbreakable blocks and containers stay. */
		private void level_(Vec3 front) {
			double maxHardness = Config.BULLDOZE_HARDNESS.get();
			for (int s = -1; s <= 1; s++)
				for (int up = 0; up < 3; up++) {
					Vec3 at = front.add(side.scale(s));
					BlockPos pos = BlockPos.containing(at.x, floor + up, at.z);
					BlockState state = level.getBlockState(pos);
					if (state.isAir() || level.getBlockEntity(pos) != null)
						continue;
					float hardness = state.getDestroySpeed(level, pos);
					if (hardness < 0 || hardness > maxHardness)
						continue;
					level.destroyBlock(pos, false, owner);
				}
		}
	}

	/** Two saw blades circle the player and cut everything they sweep through. */
	private static final class SawSpin extends Skill {
		private static final int TICKS = 40, EVERY = 4;
		private final Ghost[] blades = new Ghost[2];

		SawSpin(Player owner, ServerLevel level) {
			super(owner, level);
			for (int i = 0; i < blades.length; i++)
				blades[i] = add(SAW_ITEM, 0.9f);
			level.playSound(null, owner.blockPosition(), Sounds.START.get(), SoundSource.PLAYERS, 1f, 1.5f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			double turn = age * 0.55;
			for (int i = 0; i < blades.length; i++) {
				double a = turn + i * Math.PI;
				Vec3 at = owner.position().add(Math.cos(a) * 2.2, 1.0, Math.sin(a) * 2.2);
				place(blades[i], at, new Quaternionf().rotateY((float) -a).rotateX(age * 1.5f), 0.9f);
				Particles.burst(level, Particles.SPARK.get(), at, 2, 0.2, 0.1);
				if (age % EVERY == 0)
					for (LivingEntity target : near(at, 1.3)) {
						hurt(target, Config.SAW_DAMAGE.get());
						Vec3 away = target.position().subtract(owner.position()).multiply(1, 0, 1);
						if (away.lengthSqr() > 1.0E-4) {
							away = away.normalize();
							target.setDeltaMovement(target.getDeltaMovement().add(away.x * 0.25, 0.08, away.z * 0.25));
							target.hurtMarked = true;
						}
					}
			}
			if (age % 6 == 0)
				level.playSound(null, owner.blockPosition(), Sounds.SMASH.get(), SoundSource.PLAYERS, 0.4f, 2.0f);
			return true;
		}
	}
}
