package com.ysh061109.driller;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 드릴과 톱으로 하는 공격 스킬 셋. 공사 현장에서 늘 보는 일을 기술로 바꾼 것입니다:
 * 드릴은 닿는 것을 갈아 뒤로 밀고, 드릴 줄은 굴러가며 땅을 평평하게 밀고, 톱날은 스치는 것을 벱니다.
 */
public final class Skills {
	private static final List<Skill> ACTIVE = new ArrayList<>();

	private Skills() {}

	public static int active() {
		return ACTIVE.size();
	}

	public static void stab(Player player) {
		if (player.level() instanceof ServerLevel level)
			ACTIVE.add(new DrillStab(player, level));
	}

	public static void bulldoze(Player player) {
		if (player.level() instanceof ServerLevel level)
			ACTIVE.add(new Bulldoze(player, level));
	}

	public static void sawSpin(Player player) {
		if (player.level() instanceof ServerLevel level)
			ACTIVE.add(new SawSpin(player, level));
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Skill> it = ACTIVE.iterator(); it.hasNext();) {
			Skill skill = it.next();
			if (!skill.step()) {
				skill.ghosts.forEach(Ghost::remove);
				it.remove();
			}
		}
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		ACTIVE.forEach(s -> s.ghosts.forEach(Ghost::remove));
		ACTIVE.clear();
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent event, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
	}

	/**
	 * 모델은 비트 끝이 북쪽(-z)이고, 아이템 디스플레이가 모델을 180도 돌려 그리므로 회전이 없을 때 끝은 +z를 봅니다.
	 * 그래서 +z를 보는 모델을 원하는 방향으로 돌린 뒤, 그 방향 축으로 spin만큼 더 돌립니다.
	 */
	static Quaternionf aim(Vec3 direction, float spin) {
		Vector3f d = direction.normalize().toVector3f();
		Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), d);
		return new Quaternionf().rotateAxis(spin, d).mul(q);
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

		Ghost add(ItemStack stack, float scale) {
			Ghost ghost = Ghost.spawn(level, spawn, stack, new Quaternionf(), scale);
			ghosts.add(ghost);
			return ghost;
		}

		void place(Ghost ghost, Vec3 at, Quaternionf rotation, float scale) {
			ghost.move(at.subtract(spawn).toVector3f(), rotation, scale, 2);
		}

		List<LivingEntity> near(Vec3 centre, double radius) {
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius),
				e -> e != owner && e.isAlive() && !e.isSpectator() && e.getBoundingBox().inflate(0.3).distanceToSqr(centre) <= radius * radius);
		}

		void hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0; // 날이 계속 갈고 있습니다: 매번 맞습니다
			target.hurt(level.damageSources().playerAttack(owner), (float) amount);
		}
	}

	/** 앞으로 내민 드릴이 닿는 것을 연달아 갈아 뒤로 밉니다. */
	private static final class DrillStab extends Skill {
		private static final int TICKS = 24, EVERY = 3;
		private final Ghost drill = add(new ItemStack(Registrations.DRILL.get()), 1.5f);

		DrillStab(Player owner, ServerLevel level) {
			super(owner, level);
			sound(level, owner.position(), SoundEvents.PISTON_EXTEND, 1f, 1.7f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			Vec3 look = owner.getLookAngle();
			Vec3 tip = owner.getEyePosition().add(look.scale(1.9)).add(0, -0.25, 0);
			place(drill, tip, aim(look, age * 1.3f), 1.5f);
			Vec3 bit = tip.add(look.scale(0.8));
			Fx.burst(level, Registrations.SPARK.get(), bit, 3, 0.2, 0.14);
			if (age % EVERY == 0) {
				double each = DrillerConfig.STAB_DAMAGE.get() / (double) (TICKS / EVERY);
				for (LivingEntity target : near(bit.add(look.scale(0.3)), 1.7)) {
					hurt(target, each);
					target.setDeltaMovement(target.getDeltaMovement().add(look.x * 0.28, 0.05, look.z * 0.28));
					target.hurtMarked = true;
					Fx.burst(level, Registrations.DUST.get(), target.getBoundingBox().getCenter(), 4, 0.3, 0.08);
				}
				sound(level, tip, SoundEvents.GRINDSTONE_USE, 0.6f, 1.5f + (age % 6) * 0.05f);
			}
			return true;
		}
	}

	/** 드릴 세 개가 나란히 앞으로 굴러가며 땅을 평평하게 밉니다. 길에 서 있던 대상은 다치고 밀려납니다. */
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
			this.length = DrillerConfig.BULLDOZE_LENGTH.get();
			for (int i = 0; i < heads.length; i++)
				heads[i] = add(new ItemStack(Registrations.DRILL.get()), 1.4f);
			sound(level, owner.position(), SoundEvents.PISTON_CONTRACT, 1f, 0.6f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || age >= length * PER_STEP)
				return false;
			age++;
			double dist = 1.8 + age / (double) PER_STEP;
			Vec3 front = start.add(forward.scale(dist));
			for (int i = 0; i < heads.length; i++) {
				Vec3 at = new Vec3(front.x, floor + 1.0, front.z).add(side.scale((i - 1) * 1.1));
				place(heads[i], at, aim(forward, age * 1.4f + i), 1.4f);
			}
			Fx.burst(level, Registrations.SMOKE.get(), new Vec3(front.x, floor + 0.6, front.z), 3, 1.0, 0.04);
			Fx.burst(level, Registrations.SPARK.get(), new Vec3(front.x, floor + 1.0, front.z), 3, 1.0, 0.12);
			if (age % PER_STEP == 0) {
				if (DrillerConfig.BULLDOZE_BLOCKS.get())
					flatten(front);
				for (LivingEntity target : near(new Vec3(front.x, floor + 1.0, front.z), 2.4)) {
					if (hit.add(target.getUUID()))
						hurt(target, DrillerConfig.BULLDOZE_DAMAGE.get());
					target.setDeltaMovement(target.getDeltaMovement().add(forward.x * 0.7, 0.12, forward.z * 0.7));
					target.hurtMarked = true;
					Fx.burst(level, Registrations.DUST.get(), target.getBoundingBox().getCenter(), 3, 0.3, 0.1);
				}
				sound(level, front, SoundEvents.GRINDSTONE_USE, 0.8f, 0.7f);
			}
			return true;
		}

		/** 이 거리의 폭 3칸, 높이 3칸을 바닥만 남기고 부숩니다. 부술 수 없는 블록과 상자 같은 블록은 남습니다. */
		private void flatten(Vec3 front) {
			double maxHardness = DrillerConfig.BULLDOZE_HARDNESS.get();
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

	/** 톱날 둘이 2초 동안 몸 둘레를 돌며 닿는 것을 벱니다. */
	private static final class SawSpin extends Skill {
		private static final int TICKS = 40, EVERY = 4;
		private final Ghost[] blades = new Ghost[2];

		SawSpin(Player owner, ServerLevel level) {
			super(owner, level);
			for (int i = 0; i < blades.length; i++)
				blades[i] = add(new ItemStack(Registrations.BLADE.get()), 1.5f);
			sound(level, owner.position(), SoundEvents.PISTON_EXTEND, 1f, 2.0f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			double turn = age * 0.55;
			for (int i = 0; i < blades.length; i++) {
				double a = turn + i * Math.PI;
				Vec3 at = owner.position().add(Math.cos(a) * 2.2, 1.0, Math.sin(a) * 2.2);
				Vec3 tangent = new Vec3(-Math.sin(a), 0, Math.cos(a));
				// 원판의 법선이 +z이므로, 법선을 접선에 맞춰 세우고 그 축으로 돌립니다(날이 제 몸을 따라 도는 모습)
				place(blades[i], at, aim(tangent, age * 1.6f), 1.5f);
				Fx.burst(level, Registrations.SPARK.get(), at, 2, 0.25, 0.1);
				if (age % EVERY == 0)
					for (LivingEntity target : near(at, 1.3)) {
						hurt(target, DrillerConfig.SAW_DAMAGE.get());
						Vec3 away = target.position().subtract(owner.position()).multiply(1, 0, 1);
						if (away.lengthSqr() > 1.0E-4) {
							away = away.normalize();
							target.setDeltaMovement(target.getDeltaMovement().add(away.x * 0.25, 0.08, away.z * 0.25));
							target.hurtMarked = true;
						}
						Fx.burst(level, Registrations.DUST.get(), target.getBoundingBox().getCenter(), 3, 0.3, 0.08);
					}
			}
			if (age % 6 == 0)
				sound(level, owner.position(), SoundEvents.GRINDSTONE_USE, 0.5f, 2.0f);
			return true;
		}
	}
}
