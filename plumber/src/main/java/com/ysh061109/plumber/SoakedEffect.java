package com.ysh061109.plumber;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 젖음: 15% 느려지고 몸에서 작은 물방울이 떨어집니다. 불 공격을 맞으면 증기 폭발이 납니다. */
public class SoakedEffect extends MobEffect {
	public SoakedEffect() {
		super(MobEffectCategory.HARMFUL, 0x3D8BE0);
		addAttributeModifier(Attributes.MOVEMENT_SPEED, "7c1f3b2a-9d54-4f0e-8a1b-5e2c6d9f4a31", -0.15,
			AttributeModifier.Operation.MULTIPLY_TOTAL);
	}

	@Override
	public boolean isDurationEffectTick(int duration, int amplifier) {
		return duration % 2 == 0;
	}

	@Override
	public void applyEffectTick(LivingEntity entity, int amplifier) {
		if (!(entity.level() instanceof ServerLevel level))
			return;
		// 눈높이 아래에서만 떨어뜨려 젖은 사람의 시야를 가리지 않습니다
		double wide = entity.getBbWidth() * 0.55, tall = entity.getBbHeight();
		level.sendParticles(Registrations.DRIP.get(), entity.getX(), entity.getY() + tall * 0.4, entity.getZ(), 4,
			wide, tall * 0.12, wide, 0);
	}
}
