package com.ysh061109.wrenchpuzzle.client;

import com.ysh061109.wrenchpuzzle.VirtualSolids;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Your own game keeps you out of the virtual boxes, in step with the server. */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT)
public final class SolidsClient {
	private SolidsClient() {}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (event.phase == TickEvent.Phase.END && mc.player != null && !mc.isPaused())
			VirtualSolids.resolve(mc.player);
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		VirtualSolids.clear();
	}
}
