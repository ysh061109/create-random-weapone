package com.ysh061109.turret;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Turret.ID)
public class Turret {
	public static final String ID = "turret";

	public Turret() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Registrations.register(FMLJavaModLoadingContext.get().getModEventBus());
	}
}
