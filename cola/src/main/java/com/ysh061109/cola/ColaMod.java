package com.ysh061109.cola;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import com.ysh061109.cola.net.Network;

@Mod(ColaMod.ID)
public class ColaMod {
	public static final String ID = "cola";
	public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

	public ColaMod() {
		Registrations.register(FMLJavaModLoadingContext.get().getModEventBus());
		Network.register();
		MinecraftForge.EVENT_BUS.addListener(Spray::onPlayerTick);
		MinecraftForge.EVENT_BUS.addListener(Spray::onLogout);
		MinecraftForge.EVENT_BUS.addListener(Fx::onServerTick);
		MinecraftForge.EVENT_BUS.addListener(Geyser::onServerTick);
	}
}
