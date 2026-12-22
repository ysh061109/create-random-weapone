package com.ysh061109.driller.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;

/** 3인칭 자세: 공구를 앞으로 겨누듯 팔을 들어 올리고 머리 방향을 따릅니다. */
public final class Poses {
	private Poses() {}

	public static final HumanoidModel.ArmPose TOOL = HumanoidModel.ArmPose.create("DRILLER_TOOL", false, (model, entity, arm) -> {
		net.minecraft.client.model.geom.ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
		float side = arm == HumanoidArm.RIGHT ? -1.0F : 1.0F;
		part.xRot = model.head.xRot - 1.45F;
		part.yRot = model.head.yRot + side * 0.12F;
		part.zRot = 0.0F;
	});
}
