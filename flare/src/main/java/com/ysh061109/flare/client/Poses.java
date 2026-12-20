package com.ysh061109.flare.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 3인칭(다른 플레이어가 볼 때)에서 팔 자세. 플레어건은 팔을 앞으로 곧게 뻗어 조준하고,
 * 호출기는 가슴 앞에서 화면을 보듯 팔꿈치를 모아 든다. 머리 방향을 따라 위아래로 움직인다.
 */
public final class Poses {
	private Poses() {}

	public static final HumanoidModel.ArmPose GUN = HumanoidModel.ArmPose.create("FLARE_GUN", false, (model, entity, arm) -> {
		net.minecraft.client.model.geom.ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
		float side = arm == HumanoidArm.RIGHT ? -1.0F : 1.0F;
		part.xRot = model.head.xRot - 1.5F;
		part.yRot = model.head.yRot + side * 0.1F;
		part.zRot = 0.0F;
	});

	public static final HumanoidModel.ArmPose CALLER = HumanoidModel.ArmPose.create("DRONE_CALLER", false, (model, entity, arm) -> {
		net.minecraft.client.model.geom.ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
		float side = arm == HumanoidArm.RIGHT ? -1.0F : 1.0F;
		part.xRot = model.head.xRot * 0.5F - 1.1F;
		part.yRot = side * -0.35F * -1.0F + model.head.yRot * 0.5F;
		part.zRot = 0.0F;
	});
}
