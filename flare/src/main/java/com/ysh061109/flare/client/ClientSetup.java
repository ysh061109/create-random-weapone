package com.ysh061109.flare.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.ysh061109.flare.FlareMod;
import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.entity.Drone;
import com.ysh061109.flare.entity.FlareShot;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

@Mod.EventBusSubscriber(modid = FlareMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
	private ClientSetup() {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(Registrations.FLARE_SHOT.get(), ctx -> new ThrownItemRenderer<FlareShot>(ctx, 1.0F, true));
		event.registerEntityRenderer(Registrations.DRONE.get(), ctx -> new ThrownItemRenderer<Drone>(ctx, 1.0F, false));
	}
}
