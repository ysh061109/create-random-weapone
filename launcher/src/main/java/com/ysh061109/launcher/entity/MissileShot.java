package com.ysh061109.launcher.entity;

import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.ysh061109.launcher.Blast;
import com.ysh061109.launcher.Registrations;

/**
 * 미사일. 발사 직후 느리게 출발해 로켓 모터로 점점 빨라지고(가속), 락온된 적이 있으면 그쪽으로 꺾어 날아갑니다.
 * 부딪히거나 목표 가까이(근접 신관) 가면 터지며, 블록은 부수지 않고 주변 생물에게만 폭발 피해를 줍니다.
 */
public class MissileShot extends ThrowableItemProjectile {
	public static final float RADIUS = 4.5F;
	public static final float MAX_DAMAGE = 22.0F;
	public static final float NUKE_RADIUS = 24.0F;
	public static final float NUKE_DAMAGE = 80.0F;
	private static final int FUSE = 20 * 8;

	private UUID targetId;
	private double speed = 0.55;
	private double maxSpeed = 1.8;
	private double turn = 0.12;
	private int age;
	private Vec3 aim;

	public MissileShot(EntityType<? extends MissileShot> type, Level level) {
		super(type, level);
	}

	public MissileShot(Level level, LivingEntity owner) {
		super(Registrations.MISSILE_SHOT.get(), owner, level);
		setNoGravity(true);
	}

	/** target이 있으면 유도, 없으면 더 빠르게 곧장 날아갑니다. */
	public void setTarget(LivingEntity target) {
		this.targetId = target == null ? null : target.getUUID();
		if (isNuke()) {
			this.maxSpeed = 1.3;
			this.turn = 0.05;
			this.speed = 0.4;
		} else if (target == null) {
			this.maxSpeed = 2.4;
			this.speed = 0.8;
		}
	}

	/** 유도 없이 쏜 미사일이 향하는 지점(시선이 닿은 곳). 표적 표시에 쓰입니다. */
	public void setAim(Vec3 aim) {
		this.aim = aim;
	}

	public boolean isNuke() {
		return getItem().is(Registrations.NUKE.get());
	}

	public boolean isGuided() {
		return targetId != null;
	}

	@Override
	protected float getGravity() {
		return 0.0F;
	}

	@Override
	protected Item getDefaultItem() {
		return Registrations.MISSILE.get();
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel sl) {
			age++;
			if (age > FUSE) {
				detonate();
				return;
			}
			steer(sl);
			if (age % 3 == 0)
				marker(sl);
			if (targetId != null && sl.getEntity(targetId) instanceof LivingEntity t && t.isAlive()
				&& t.position().add(0, t.getBbHeight() * 0.5, 0).distanceTo(position()) < 2.6) {
				detonate();   // 근접 신관: 목표 가까이 오면 터진다
				return;
			}
		}
		super.tick();
		if (level().isClientSide)
			trail();
	}

	private void steer(ServerLevel sl) {
		speed = Math.min(maxSpeed, speed + 0.09);
		Vec3 dir = getDeltaMovement();
		if (dir.lengthSqr() < 1.0E-6)
			return;
		dir = dir.normalize();
		if (targetId != null && sl.getEntity(targetId) instanceof LivingEntity t && t.isAlive()) {
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(position()).normalize();
			dir = dir.scale(1.0 - turn).add(want.scale(turn)).normalize();
		}
		setDeltaMovement(dir.scale(speed));
	}

	/** 목표 위치에 표적 표시: 유도면 목표의 발밑, 아니면 시선이 닿은 곳. 근처 모든 플레이어에게 경고로 보입니다. */
	private void marker(ServerLevel sl) {
		Vec3 at = aim;
		double size = isNuke() ? 2.6 : 1.0;
		if (targetId != null && sl.getEntity(targetId) instanceof LivingEntity t && t.isAlive()) {
			at = t.position().add(0, 0.12, 0);
			size = Math.max(size, t.getBbWidth() + 0.9);
		} else if (aim != null) {
			at = aim.add(0, 0.12, 0);
		}
		if (at == null)
			return;
		Blast.send(sl, Registrations.MARK.get(), at.x, at.y, at.z, 0, 0, size, 0, 1);
		if (isNuke() && age % 6 == 0) {   // 핵미사일은 폭발 반경을 붉은 점 고리로 보여 준다
			for (int i = 0; i < 40; i++) {
				double a = i * Math.PI * 2 / 40;
				Blast.send(sl, Registrations.DOT.get(), at.x + Math.cos(a) * NUKE_RADIUS, at.y, at.z + Math.sin(a) * NUKE_RADIUS, 1, 0, 0, 0, 0);
			}
		}
	}

	/** 불꽃 + 오래 남는 흰 연기 꼬리(클라이언트에서 촘촘하게). */
	private void trail() {
		Vec3 v = getDeltaMovement();
		double big = isNuke() ? 1.6 : 1.0;
		for (int i = 0; i < 3; i++) {
			double f = i / 3.0;
			double x = getX() - v.x * f, y = getY() - v.y * f, z = getZ() - v.z * f;
			level().addParticle(Registrations.FLAME.get(), x, y, z, -v.x * 0.1, -v.y * 0.1, -v.z * 0.1);
			if (random.nextFloat() < 0.8f * big)
				level().addParticle(Registrations.TRAIL.get(), x, y, z, (random.nextDouble() - 0.5) * 0.02, 0.005, (random.nextDouble() - 0.5) * 0.02);
		}
	}

	@Override
	protected void onHit(HitResult result) {
		if (level() instanceof ServerLevel)
			detonate();
	}

	/** 폭발: 블록은 그대로, 반경 안의 생물에게 거리에 따라 줄어드는 피해와 밀어내기. 핵미사일은 반경과 피해가 훨씬 큽니다. */
	public void detonate() {
		if (!(level() instanceof ServerLevel sl) || isRemoved())
			return;
		boolean nuke = isNuke();
		float radius = nuke ? NUKE_RADIUS : RADIUS;
		float maxDamage = nuke ? NUKE_DAMAGE : MAX_DAMAGE;
		float minDamage = nuke ? 20.0F : 4.0F;
		Vec3 c = position();
		Entity owner = getOwner();
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius), x -> x.isAlive())) {
			Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
			double d = mid.distanceTo(c);
			if (d > radius)
				continue;
			float f = (float) (1.0 - d / radius);
			float dmg = minDamage + (maxDamage - minDamage) * f;
			if (e == owner && !nuke)
				dmg *= 0.4F;
			e.hurt(sl.damageSources().explosion(this, owner), dmg);
			if (nuke && d < radius * 0.6)
				e.setSecondsOnFire(8);
			Vec3 away = mid.subtract(c);
			away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : away.normalize();
			double push = nuke ? 2.2 : 0.8;
			e.setDeltaMovement(e.getDeltaMovement().add(away.scale(push * f + 0.2).add(0, (nuke ? 0.9 : 0.35) * f, 0)));
			e.hurtMarked = true;
		}
		if (nuke)
			Blast.nuke(sl, c);
		else
			Blast.explode(sl, c);
		discard();
	}
}
