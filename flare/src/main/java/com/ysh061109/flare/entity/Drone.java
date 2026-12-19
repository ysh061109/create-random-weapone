package com.ysh061109.flare.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.effect.Marks;

/**
 * 자폭 드론. 주인이 남긴 표식을 쫓아가 부딪히면 터지고, 표식이 없으면 주인 앞에 떠서 방패가 됩니다.
 * 날아오는 투사체를 몸으로 막아 내지만 맞을 때마다 내구도가 줄고, 누가 부수면 그 자리에서 터집니다.
 */
public class Drone extends Mob {
	public static final float HEALTH = 6.0F;
	private static final int LIFE = 25 * 20;
	private static final double BLAST = 2.5;
	private static final float BLAST_DAMAGE = 8.0F;
	private static final float SHIELD_DAMAGE = 1.0F;
	private static final Map<UUID, Drone> ACTIVE = new HashMap<>();
	/** 위험 표시용 밝은 빨간 입자. */
	private static final DustParticleOptions WARN = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.05F), 1.1F);

	private UUID ownerId;
	private int age;

	public Drone(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
	}

	/** 주인의 드론을 주인 앞에 띄웁니다. 이미 떠 있으면 false. */
	public static boolean summon(ServerPlayer player) {
		Drone old = ACTIVE.get(player.getUUID());
		if (old != null && old.isAlive())
			return false;
		Drone drone = Registrations.DRONE.get().create(player.level());
		if (drone == null)
			return false;
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(1.5));
		drone.setPos(at.x, at.y, at.z);
		drone.setOwnerId(player.getUUID());
		player.level().addFreshEntity(drone);
		return true;
	}

	private void setOwnerId(UUID id) {
		ownerId = id;
		ACTIVE.put(id, this);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide)
			return;
		age++;
		Player owner = ownerId == null ? null : level().getPlayerByUUID(ownerId);
		if (owner == null || !owner.isAlive() || age > LIFE) {
			vanish();
			return;
		}
		if (age % 10 == 0)
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.3F, 1.8F);

		// 방패: 주인이 아닌 쪽에서 날아온 투사체를 몸으로 막습니다.
		for (Projectile p : level().getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(0.7), q -> q.isAlive() && q.getOwner() != owner)) {
			p.discard();
			hurt(level().damageSources().generic(), SHIELD_DAMAGE);
			if (!isAlive())
				return;
		}

		LivingEntity target = Marks.nearest(ownerId, position(), 48.0);
		Vec3 goal;
		if (target != null) {
			goal = target.position().add(0, target.getBbHeight() * 0.5, 0);
			if (level() instanceof ServerLevel sl && age % 3 == 0 && position().distanceTo(goal) < 7.0)
				warn(sl, target);
			if (position().distanceTo(goal) < 1.5) {
				boom();
				return;
			}
		} else {
			goal = owner.getEyePosition().add(owner.getLookAngle().scale(2.2)).add(0, -0.5, 0);
		}

		Vec3 delta = goal.subtract(position());
		double dist = delta.length();
		if (dist > 0.05) {
			double speed = target != null ? 0.6 : Math.min(0.5, dist * 0.35);
			setDeltaMovement(delta.normalize().scale(Math.min(speed, dist)));
			move(MoverType.SELF, getDeltaMovement());
		} else {
			setDeltaMovement(Vec3.ZERO);
		}
	}

	/** 누가 부수면 그 자리에서 터집니다. */
	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide)
			boom();
	}

	private void boom() {
		if (!(level() instanceof ServerLevel sl))
			return;
		Vec3 c = position();
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.5, 0.4, 0.5, 0);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 24, 0.9, 0.6, 0.9, 0.04);
		sl.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 36, 1.2, 0.8, 1.2, 0.5);
		sl.sendParticles(ParticleTypes.FIREWORK, c.x, c.y, c.z, 20, 0.8, 0.6, 0.8, 0.2);
		sl.sendParticles(WARN, c.x, c.y, c.z, 30, BLAST * 0.5, 0.3, BLAST * 0.5, 0.02);
		sl.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 30, 0.8, 0.5, 0.8, 0.06);
		sl.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 30, 0.8, 0.5, 0.8, 0.05);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0F, 1.2F);
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST),
				x -> x != this && x.isAlive() && x.position().distanceToSqr(c) <= BLAST * BLAST && (ownerId == null || !x.getUUID().equals(ownerId))))
			e.hurt(sl.damageSources().generic(), BLAST_DAMAGE);
		retire();
	}

	/** 접근 중인 목표 위에 빨간 느낌표를 띄우고, 폭발 반경을 바닥에 붉은 링으로 보여 줍니다. */
	private void warn(ServerLevel sl, LivingEntity target) {
		Vec3 top = target.position().add(0, target.getBbHeight() + 0.5, 0);
		for (int i = 0; i < 3; i++)
			sl.sendParticles(WARN, top.x, top.y + i * 0.22, top.z, 1, 0, 0, 0, 0);
		sl.sendParticles(WARN, top.x, top.y - 0.55, top.z, 1, 0, 0, 0, 0);
		Vec3 base = target.position();
		for (int i = 0; i < 20; i++) {
			double a = i * Math.PI * 2 / 20;
			sl.sendParticles(WARN, base.x + Math.cos(a) * BLAST, base.y + 0.05, base.z + Math.sin(a) * BLAST, 1, 0, 0, 0, 0);
		}
	}

	private void vanish() {
		if (level() instanceof ServerLevel sl)
			sl.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
		retire();
	}

	private void retire() {
		if (ownerId != null)
			ACTIVE.remove(ownerId, this);
		discard();
	}
}
