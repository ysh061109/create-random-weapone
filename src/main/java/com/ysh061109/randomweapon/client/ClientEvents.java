package com.ysh061109.randomweapon.client;

import com.ysh061109.randomweapon.Magazine;
import com.ysh061109.randomweapon.RandomWeapon;
import com.ysh061109.randomweapon.Roulette;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class ClientEvents {

	@Mod.EventBusSubscriber(modid = RandomWeapon.ID, value = Dist.CLIENT)
	public static class Game {
		@SubscribeEvent
		public static void onClientTick(TickEvent.ClientTickEvent event) {
			if (event.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused())
				RouletteHud.clientTick();
		}

		@SubscribeEvent
		public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
			RouletteHud.reset();
		}
	}

	@Mod.EventBusSubscriber(modid = RandomWeapon.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static class Setup {
		@SubscribeEvent
		public static void registerOverlays(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("slot_machine", (gui, graphics, partialTick, width, height) -> {
				Minecraft mc = Minecraft.getInstance();
				if (mc.options.hideGui || mc.player == null)
					return;
				if (Roulette.isRouletteItem(mc.player.getMainHandItem())
					|| Roulette.isRouletteItem(mc.player.getOffhandItem()))
					RouletteHud.renderTimer(graphics, width, height, Magazine.shown(mc.player));
				RouletteHud.render(graphics, partialTick, width, height);
			});
		}
	}
}
