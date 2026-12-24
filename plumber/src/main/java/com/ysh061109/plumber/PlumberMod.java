package com.ysh061109.plumber;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(PlumberMod.ID)
public class PlumberMod {
	public static final String ID = "plumber";

	public PlumberMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PlumberConfig.SPEC, "plumber-pvp.toml");
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Tools.class);
		MinecraftForge.EVENT_BUS.register(Skills.class);
		com.ysh061109.plumber.net.Network.register();
		net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
			() -> () -> com.ysh061109.plumber.client.ConfigScreen.register());
	}
}
