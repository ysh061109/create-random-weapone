package com.ysh061109.driller;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(DrillerMod.ID)
public class DrillerMod {
	public static final String ID = "driller";

	public DrillerMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DrillerConfig.SPEC, "driller-common.toml");
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Tools.class);
		MinecraftForge.EVENT_BUS.register(Skills.class);
		com.ysh061109.driller.net.Network.register();
	}
}
