package com.ysh061109.turret.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 발사체를 3D 아이템 모델로 그립니다. 모델은 +x 방향으로 길게 만들어져 있고, 날아가는 방향을 따라 돌아갑니다.
 * 탄환과 로켓 모두 같은 방식이며, 크기만 다릅니다.
 */
final class ProjectileRenderer<T extends Entity> extends EntityRenderer<T> {
	private final Item item;
	private final float scale;

	ProjectileRenderer(EntityRendererProvider.Context context, Item item, float scale) {
		super(context);
		this.item = item;
		this.scale = scale;
	}

	@Override
	public void render(T entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
		pose.scale(scale, scale, scale);
		Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(item), ItemDisplayContext.FIXED, light,
			OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
		pose.popPose();
		super.render(entity, yaw, partialTicks, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
