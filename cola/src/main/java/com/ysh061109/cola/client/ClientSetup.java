package com.ysh061109.cola.client;

import com.ysh061109.cola.ColaMod;
import com.ysh061109.cola.Registrations;
import com.ysh061109.cola.item.ColaItem;
import com.ysh061109.cola.net.ClientGauge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ClientSetup {
	private ClientSetup() {}

	@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class ModBus {
		@SubscribeEvent
		public static void setup(FMLClientSetupEvent event) {
			event.enqueueWork(() -> ItemProperties.register(Registrations.COLA.get(), new ResourceLocation(ColaMod.ID, "open"),
				(stack, level, entity, seed) -> stack.hasTag() && stack.getTag().getBoolean("Open") ? 1f : 0f));
		}

		@SubscribeEvent
		public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
			event.registerEntityRenderer(Registrations.THROWN_COLA.get(), ThrownItemRenderer::new);
		}

		@SubscribeEvent
		public static void particles(RegisterParticleProvidersEvent event) {
			event.registerSpriteSet(Registrations.FOAM.get(), set -> new Provider(set, FoamParticle.Kind.FOAM));
			event.registerSpriteSet(Registrations.DROP.get(), set -> new Provider(set, FoamParticle.Kind.DROP));
			event.registerSpriteSet(Registrations.MIST.get(), set -> new Provider(set, FoamParticle.Kind.MIST));
			event.registerSpriteSet(Registrations.STREAM.get(), set -> new Provider(set, FoamParticle.Kind.STREAM));
		}

		@SubscribeEvent
		public static void overlays(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("gauge", (gui, graphics, partialTick, width, height) -> drawGauge(graphics, width, height));
		}
	}

	private record Provider(SpriteSet sprites, FoamParticle.Kind kind) implements ParticleProvider<SimpleParticleType> {
		@Override
		public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type, net.minecraft.client.multiplayer.ClientLevel level,
			double x, double y, double z, double dx, double dy, double dz) {
			return new FoamParticle(level, x, y, z, dx, dy, dz, sprites, kind);
		}
	}

	private static void drawGauge(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui)
			return;
		float v = ClientGauge.value;
		boolean holding = mc.player.getMainHandItem().getItem() instanceof ColaItem || mc.player.getOffhandItem().getItem() instanceof ColaItem;
		if (v <= 0.001f && !holding)
			return;
		int w = 120, h = 8, x = (width - w) / 2, y = height - 62;
		g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xCC1A0D08);
		g.fill(x, y, x + w, y + h, 0xFF3A2216);
		int filled = Math.round(w * Mth.clamp(v, 0, 1));
		int red = 0xFF000000 | (Mth.clamp((int) (170 + 85 * v), 0, 255) << 16) | (Mth.clamp((int) (60 - 40 * v), 0, 255) << 8) | 0x30;
		g.fill(x, y, x + filled, y + h, red);
		Component text = Component.translatable("cola.gauge", Math.round(v * 100));
		g.drawCenteredString(mc.font, text, width / 2, y - 12, 0xFFFFFF);
	}

	/**
	 * 손 연출: 콜라를 흔들 때 병이 화면 가운데로 올라와 세차게 흔들리고, 놓으면 병 입구가 앞으로 기울며 반동으로 떨립니다.
	 * 사탕을 넣을 때는 사탕 롤이 반대 손의 병 위로 기울어지고 병은 그쪽으로 올라옵니다.
	 */
	@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT)
	public static final class Hand {
		private static int logCounter;

		private static float ease(float t) {
			t = Mth.clamp(t, 0, 1);
			return t * t * (3 - 2 * t);
		}

		@SubscribeEvent
		public static void render(RenderHandEvent event) {
			Minecraft mc = Minecraft.getInstance();
			var player = mc.player;
			if (player == null)
				return;
			var stack = event.getItemStack();
			var pose = event.getPoseStack();
			float time = player.tickCount + event.getPartialTick();
			boolean right = (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) == (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
			float side = right ? 1f : -1f;
			float g = Mth.clamp(ClientGauge.value, 0, 1);
			boolean open = stack.hasTag() && stack.getTag().getBoolean("Open");
			if (stack.getItem() instanceof ColaItem || stack.getItem() instanceof com.ysh061109.cola.item.MintItem)
				if (++logCounter % 30 == 0)
					ColaMod.LOGGER.info("HAND {} item={} using={} usedHand={} gauge={} open={}", event.getHand(), stack.getItem(), player.isUsingItem(), player.getUsedItemHand(), g, open);

			if (stack.getItem() instanceof ColaItem) {
				boolean pouring = player.isUsingItem() && player.getUseItem().getItem() instanceof com.ysh061109.cola.item.MintItem;
				if (pouring) {
					// 사탕을 넣는 동안 병을 가운데로 들어 올려 입구를 위로 세운다
					float p = ease(player.getTicksUsingItem() / 6f);
					pose.translate(-0.3f * side * p, 0.06f * p, -0.05f * p);
					pose.translate(Mth.sin(time * 3f) * 0.004f, 0, 0);
				} else if (open && g > 0.01f) {
					// 분사 중: 입구가 앞으로 기울고, 압력에 병이 계속 떨린다
					float shake = 0.012f + 0.02f * g;
					pose.translate(-0.12f * side, 0.1f, -0.06f);
					pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-62f));
					pose.translate(Mth.sin(time * 9f) * shake, Mth.cos(time * 11f) * shake, Mth.sin(time * 13f) * shake);
				} else if (player.isUsingItem() && player.getUsedItemHand() == event.getHand()) {
					// 흔들기: 병을 가운데로 올려 위아래로 세차게 흔든다. 게이지가 찰수록 더 크고 빠르게
					float p = ease(player.getTicksUsingItem() / 5f);
					float rate = 2.6f + 3.2f * g, amp = 0.025f + 0.05f * g;
					float s = Mth.sin(time * rate * 2.4f);
					pose.translate(-0.2f * side * p, 0.02f * p + s * amp * p, 0.0f);
					pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(s * (14f + 24f * g) * p));
					pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.cos(time * rate * 1.7f) * (8f + 16f * g) * p));
				}
			} else if (stack.getItem() instanceof com.ysh061109.cola.item.MintItem && player.isUsingItem() && player.getUsedItemHand() == event.getHand()) {
				// 롤이 병 위로 기울어지며 사탕을 쏟아 넣는다
				float p = ease(player.getTicksUsingItem() / 8f);
				pose.translate(-0.3f * side * p, 0.12f * p, -0.1f * p);
				pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 95f * p));
				pose.translate(Mth.sin(time * 2.5f) * 0.01f, 0, 0);
			}
		}
	}
}
