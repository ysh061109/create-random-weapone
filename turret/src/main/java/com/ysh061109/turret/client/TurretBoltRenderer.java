package com.ysh061109.turret.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import com.ysh061109.turret.Turret;
import com.ysh061109.turret.entity.TurretBoltEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws a bolt pointing along its flight: yaw and pitch from the entity, model units are 1/16 of a block. */
final class TurretBoltRenderer extends EntityRenderer<TurretBoltEntity> {
	private static final ResourceLocation TEXTURE = new ResourceLocation(Turret.ID, "textures/entity/turret_bolt.png");

	private final TurretBoltModel model;

	TurretBoltRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new TurretBoltModel(context.bakeLayer(TurretBoltGeometry.LAYER));
	}

	@Override
	public void render(TurretBoltEntity bolt, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, bolt.yRotO, bolt.getYRot()) - 90.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, bolt.xRotO, bolt.getXRot())));
		pose.scale(0.0625F, 0.0625F, 0.0625F);
		model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
			OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
		pose.popPose();
		super.render(bolt, yaw, partialTicks, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(TurretBoltEntity bolt) {
		return TEXTURE;
	}
}
