package com.ysh061109.launcher.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.launcher.Registrations;
import com.ysh061109.launcher.entity.MissileShot;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** 미사일 모델(코가 +z인 상자 모델)을 날아가는 방향으로 돌려 그립니다. 비행 중 살짝 회전(롤)합니다. */
public class MissileRenderer extends EntityRenderer<MissileShot> {
	private final ItemRenderer itemRenderer;

	public MissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemRenderer = context.getItemRenderer();
	}

	@Override
	public void render(MissileShot missile, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffer, int light) {
		float yRot = Mth.lerp(partialTicks, missile.yRotO, missile.getYRot());
		float xRot = Mth.lerp(partialTicks, missile.xRotO, missile.getXRot());
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-yRot));
		pose.mulPose(Axis.XP.rotationDegrees(xRot));
		pose.mulPose(Axis.ZP.rotationDegrees((missile.tickCount + partialTicks) * (missile.isNuke() ? 6.0F : 18.0F)));
		float k = missile.isNuke() ? 2.3F : 1.5F;
		pose.scale(k, k, k);
		itemRenderer.renderStatic(missile.getItem(), ItemDisplayContext.GROUND, 0xF000F0,
			OverlayTexture.NO_OVERLAY, pose, buffer, missile.level(), missile.getId());
		pose.popPose();
	}

	@Override
	public net.minecraft.resources.ResourceLocation getTextureLocation(MissileShot missile) {
		return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
	}
}
