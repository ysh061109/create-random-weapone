package com.ysh061109.flare.entity;

import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.effect.Marks;
import com.ysh061109.flare.effect.Zones;

/**
 * 느리게 날아가는 조명탄. 살상력은 없고, 맞힌 적에게 표식을 남깁니다.
 * 웅크리고 쏘면 떨어진 자리에 조명 지대가 생깁니다.
 */
public class FlareShot extends ThrowableItemProjectile {
	private boolean zone;

	public FlareShot(EntityType<? extends FlareShot> type, Level level) {
		super(type, level);
	}

	public FlareShot(Level level, LivingEntity owner, boolean zone) {
		super(Registrations.FLARE_SHOT.get(), owner, level);
		this.zone = zone;
	}

	@Override
	protected Item getDefaultItem() {
		return Registrations.FLARE_SHELL.get();
	}

	@Override
	protected void onHit(HitResult result) {
		if (level() instanceof ServerLevel sl) {
			Entity owner = getOwner();
			UUID ownerId = owner == null ? null : owner.getUUID();
			if (ownerId != null && result instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living)
				Marks.mark(living, ownerId, sl);
			if (zone && ownerId != null)
				Zones.add(sl, result.getLocation(), ownerId);
			double x = getX(), y = getY(), z = getZ();
			sl.sendParticles(ParticleTypes.FIREWORK, x, y, z, 30, 0.3, 0.3, 0.3, 0.15);
			sl.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
			discard();
		}
	}
}
