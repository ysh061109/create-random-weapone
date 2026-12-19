package com.ysh061109.smith;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(SmithMod.ID)
public class SmithMod {
	public static final String ID = "smith";
	public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

	public SmithMod() {
		Registrations.register(FMLJavaModLoadingContext.get().getModEventBus());
		com.ysh061109.smith.net.Net.register();
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Skills.class);
	}
}
