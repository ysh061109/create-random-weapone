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
			event.registerSpriteSet(Registrations.FOAM.get(), set -> new Provider(set, false));
			event.registerSpriteSet(Registrations.DROP.get(), set -> new Provider(set, true));
		}

		@SubscribeEvent
		public static void overlays(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("gauge", (gui, graphics, partialTick, width, height) -> drawGauge(graphics, width, height));
		}
	}

	private record Provider(SpriteSet sprites, boolean drop) implements ParticleProvider<SimpleParticleType> {
		@Override
		public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type, net.minecraft.client.multiplayer.ClientLevel level,
			double x, double y, double z, double dx, double dy, double dz) {
			return new FoamParticle(level, x, y, z, dx, dy, dz, sprites, drop);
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

	/** 흔들 때 손에 든 병이 같이 떨립니다. */
	@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT)
	public static final class Hand {
		@SubscribeEvent
		public static void render(RenderHandEvent event) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || !(event.getItemStack().getItem() instanceof ColaItem))
				return;
			float g = Mth.clamp(ClientGauge.value, 0, 1);
			if (g <= 0.02f || !mc.player.isUsingItem())
				return;
			float t = (mc.player.tickCount + event.getPartialTick()) * 2.4f;
			event.getPoseStack().translate(Mth.sin(t) * 0.03f * g, Mth.cos(t * 1.3f) * 0.025f * g, 0);
			event.getPoseStack().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.sin(t * 1.7f) * 6f * g));
		}
	}
}
