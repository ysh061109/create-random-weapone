package com.ysh061109.foreman;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 납작: 70% 느려지고 뛸 수 없습니다. 머리 위에 별이 돕니다. */
public class SquashedEffect extends MobEffect {
	public SquashedEffect() {
		super(MobEffectCategory.HARMFUL, 0xE0B040);
		addAttributeModifier(Attributes.MOVEMENT_SPEED, "b3a9d7c4-2f61-4d8e-9c55-7a0e1b8f2d16", -0.7,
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
		double a = level.getGameTime() * 0.35;
		for (int i = 0; i < 3; i++) {
			double b = a + i * Math.PI * 2 / 3;
			level.sendParticles(Registrations.STAR.get(), entity.getX() + Math.cos(b) * 0.45, entity.getY() + entity.getBbHeight() + 0.25,
				entity.getZ() + Math.sin(b) * 0.45, 1, 0, 0, 0, 0);
		}
	}

	/** 뛰기는 당사자의 화면에서 일어나므로 양쪽에서 막습니다. */
	@SubscribeEvent
	public static void onJump(LivingEvent.LivingJumpEvent event) {
		LivingEntity entity = event.getEntity();
		if (entity.hasEffect(Registrations.SQUASHED.get()))
			entity.setDeltaMovement(entity.getDeltaMovement().multiply(1, 0, 1));
	}
}
