package com.ysh061109.turret.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;

/** The turret bolt's model: the whole part tree is drawn as it is. */
final class TurretBoltModel extends Model {
	private final ModelPart root;

	TurretBoltModel(ModelPart root) {
		super(RenderType::entityCutoutNoCull);
		this.root = root;
	}

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer consumer, int light, int overlay, float r, float g, float b, float a) {
		root.render(pose, consumer, light, overlay, r, g, b, a);
	}
}
