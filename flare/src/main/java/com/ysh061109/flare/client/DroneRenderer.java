package com.ysh061109.flare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.entity.Drone;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 쿼드콥터 렌더러: 몸체는 진행 방향으로 기울이고 위아래로 살짝 흔들리며(호버링),
 * 프로펠러 네 개는 모터 위치에서 대각선끼리 반대 방향으로 빠르게 돈다.
 */
public class DroneRenderer extends EntityRenderer<Drone> {
	private static final float MOTOR = 5.4F / 16.0F;
	private final ItemRenderer itemRenderer;

	public DroneRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemRenderer = context.getItemRenderer();
		this.shadowRadius = 0.3F;
	}

	@Override
	public void render(Drone drone, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffer, int light) {
		float t = drone.tickCount + partialTicks;
		Vec3 v = drone.getDeltaMovement();
		double speed = Math.min(1.0, Math.hypot(v.x, v.z) * 2.5);
		// 진행 방향(수평 속도)을 기준으로 몸체 방향과 앞뒤 기울기를 정한다.
		float heading = speed > 0.02 ? (float) Math.toDegrees(Math.atan2(-v.x, v.z)) : -drone.getYRot();
		float lean = (float) (speed * 22.0);
		pose.pushPose();
		pose.translate(0.0, 0.2 + Mth.sin(t * 0.25F) * 0.03, 0.0);
		pose.mulPose(Axis.YP.rotationDegrees(180.0F - heading));
		pose.mulPose(Axis.XP.rotationDegrees(lean));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.17F) * 1.5F));
		itemRenderer.renderStatic(new ItemStack(Registrations.DRONE_BODY.get()), ItemDisplayContext.GROUND, light,
			OverlayTexture.NO_OVERLAY, pose, buffer, drone.level(), drone.getId());
		for (int i = 0; i < 4; i++) {
			float sx = (i & 1) == 0 ? -1.0F : 1.0F;
			float sz = (i & 2) == 0 ? -1.0F : 1.0F;
			float dir = (sx == sz) ? 1.0F : -1.0F;
			pose.pushPose();
			pose.translate(sx * MOTOR, 0.0, sz * MOTOR);
			pose.mulPose(Axis.YP.rotationDegrees(dir * t * 100.0F * 9.0F % 360.0F));
			itemRenderer.renderStatic(new ItemStack(Registrations.DRONE_PROP.get()), ItemDisplayContext.GROUND, light,
				OverlayTexture.NO_OVERLAY, pose, buffer, drone.level(), drone.getId() + i + 1);
			pose.popPose();
		}
		pose.popPose();
	}

	@Override
	public net.minecraft.resources.ResourceLocation getTextureLocation(Drone drone) {
		return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
	}
}
