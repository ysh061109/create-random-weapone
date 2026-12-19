package com.ysh061109.flare.entity;

import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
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

import org.joml.Vector3f;

import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.effect.Marks;
import com.ysh061109.flare.effect.Zones;

/**
 * 느리게 날아가는 조명탄. 살상력은 없고, 맞힌 적에게 표식을 남깁니다.
 * 웅크리고 쏘면 떨어진 자리에 조명 지대가 생깁니다.
 */
public class FlareShot extends ThrowableItemProjectile {
	/** 조명탄의 붉은 연기. 날아가며 꼬리를 남기고, 터지면 한 덩이로 퍼진다. */
	public static final DustParticleOptions RED_SMOKE = new DustParticleOptions(new Vector3f(0.9F, 0.12F, 0.07F), 1.4F);

	private boolean zone;

	public FlareShot(EntityType<? extends FlareShot> type, Level level) {
		super(type, level);
	}

	public FlareShot(Level level, LivingEntity owner, boolean zone) {
		super(Registrations.FLARE_SHOT.get(), owner, level);
		this.zone = zone;
		setGlowingTag(true); // 조명탄 자체가 밝게 빛나 보인다
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel sl && !isRemoved())
			sl.sendParticles(RED_SMOKE, getX(), getY(), getZ(), 2, 0.06, 0.06, 0.06, 0.01);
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
			sl.sendParticles(RED_SMOKE, x, y, z, 40, 0.6, 0.5, 0.6, 0.03);
			sl.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 1.2F);
			discard();
		}
	}
}
