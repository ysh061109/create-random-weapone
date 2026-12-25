package com.ysh061109.sapper;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 속박: 걸을 수도 뛸 수도 없습니다. 묶인 동안 다른 지뢰의 피해를 1.5배로 받습니다. */
public class BoundEffect extends MobEffect {
	public BoundEffect() {
		super(MobEffectCategory.HARMFUL, 0x9AA0AA);
		addAttributeModifier(Attributes.MOVEMENT_SPEED, "7d0f2c8e-44a1-4c52-9f0b-1e6a3d9b2c71", -1,
			AttributeModifier.Operation.MULTIPLY_TOTAL);
	}

	/** 뛰기는 당사자의 화면에서 일어나므로 양쪽에서 막습니다. */
	@SubscribeEvent
	public static void onJump(LivingEvent.LivingJumpEvent event) {
		var entity = event.getEntity();
		if (entity.hasEffect(Registrations.BOUND.get()))
			entity.setDeltaMovement(entity.getDeltaMovement().multiply(0, 0, 0));
	}
}
