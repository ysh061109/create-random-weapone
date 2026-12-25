package com.ysh061109.stoker;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** 그을림: 0.5초마다 1의 화상 피해. 바닐라 불 대신 모드의 불씨가 피어오릅니다. 물에 들어가면 꺼집니다. */
public class ScorchedEffect extends MobEffect {
	public ScorchedEffect() {
		super(MobEffectCategory.HARMFUL, 0xFF7A1A);
	}

	@Override
	public boolean isDurationEffectTick(int duration, int amplifier) {
		return duration % 2 == 0;
	}

	@Override
	public void applyEffectTick(LivingEntity entity, int amplifier) {
		if (!(entity.level() instanceof ServerLevel level))
			return;
		if (entity.isInWaterOrRain()) {
			entity.removeEffect(this);
			return;
		}
		if (level.getGameTime() % 10 < 2 && !entity.fireImmune())
			entity.hurt(level.damageSources().onFire(), 1);
		Fx.burst(level, Registrations.FLAME.get(), entity.position().add(0, entity.getBbHeight() * 0.55, 0), 1,
			entity.getBbWidth() * 0.35, 0.01);
	}
}
