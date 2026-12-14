package com.ysh061109.architect;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import com.ysh061109.architect.net.Network;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import com.ysh061109.architect.client.ClientSetup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(Architect.ID)
public class Architect {
	public static final String ID = "architect";

	public Architect() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Network.register();
		Sounds.register(FMLJavaModLoadingContext.get().getModEventBus());
		Particles.register(FMLJavaModLoadingContext.get().getModEventBus());
		Items.register(FMLJavaModLoadingContext.get().getModEventBus());
		Items.registerTab(FMLJavaModLoadingContext.get().getModEventBus());
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::configScreen);
	}
}
