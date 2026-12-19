package com.ysh061109.flare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.entity.Drone;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;

/** 자폭 드론은 드론 모델(상자로 만든 쿼드콥터)을 제자리에서 돌리며 그립니다. */
public class DroneRenderer extends EntityRenderer<Drone> {
	private final ItemRenderer itemRenderer;

	public DroneRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemRenderer = context.getItemRenderer();
	}

	@Override
	public void render(Drone drone, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffer, int light) {
		pose.pushPose();
		pose.translate(0.0, 0.2, 0.0);
		pose.mulPose(Axis.YP.rotationDegrees(-drone.getYRot()));
		pose.mulPose(Axis.YP.rotationDegrees((drone.tickCount + partialTicks) * 24.0F));
		itemRenderer.renderStatic(new ItemStack(Registrations.DRONE_CORE.get()), ItemTransforms.TransformType.GROUND, light,
			OverlayTexture.NO_OVERLAY, pose, buffer, drone.getId());
		pose.popPose();
	}

	@Override
	public net.minecraft.resources.ResourceLocation getTextureLocation(Drone drone) {
		return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
	}
}
