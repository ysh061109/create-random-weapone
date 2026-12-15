package com.ysh061109.turret.entity;

import java.util.List;

import com.ysh061109.turret.Config;
import com.ysh061109.turret.Registrations;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** MLRS가 쏘는 로켓. 아무것에나 닿으면 터지고, 날아가는 동안 연기 꼬리를 남깁니다. */
public class RocketEntity extends ThrowableProjectile {
	public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData() {
		// 로켓은 동기화할 데이터가 없습니다
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server && tickCount > 0) {
			server.sendParticles(Registrations.SMOKE.get(), getX(), getY(), getZ(), 2, 0.08, 0.08, 0.08, 0.01);
			server.sendParticles(Registrations.SPARK.get(), getX(), getY(), getZ(), 1, 0.04, 0.04, 0.04, 0.0);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server)
			explode(server, hit.getLocation());
		discard();
	}

	/** 폭발: 불꽃 덩어리, 연기, 파편 불꽃, 그리고 반경 안의 몹에게 피해. 블록은 부수지 않습니다. */
	private void explode(ServerLevel server, Vec3 center) {
		double radius = Config.ROCKET_RADIUS.get();
		server.sendParticles(Registrations.BURST.get(), center.x, center.y, center.z, 36, radius * 0.35, radius * 0.35, radius * 0.35, 0.06);
		server.sendParticles(Registrations.SMOKE.get(), center.x, center.y, center.z, 60, radius * 0.5, radius * 0.4, radius * 0.5, 0.04);
		server.sendParticles(Registrations.SPARK.get(), center.x, center.y, center.z, 90, radius * 0.9, radius * 0.9, radius * 0.9, 0.35);
		server.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.0F, 0.9F);
		List<LivingEntity> hurt = server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), e -> e.isAlive());
		for (LivingEntity victim : hurt) {
			double distance = victim.position().distanceTo(center);
			if (distance > radius)
				continue;
			float strength = (float) (Config.ROCKET_DAMAGE.get() * (1.0 - distance / radius));
			victim.hurt(server.damageSources().explosion(this, null), strength);
		}
	}
}
