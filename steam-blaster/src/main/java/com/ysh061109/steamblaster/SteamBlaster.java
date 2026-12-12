package com.ysh061109.steamblaster;

import com.ysh061109.steamblaster.client.ClientSetup;
import com.ysh061109.steamblaster.net.Network;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(SteamBlaster.ID)
public class SteamBlaster {
	public static final String ID = "steamblaster";

	public SteamBlaster() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Network.register();
		Sounds.register(FMLJavaModLoadingContext.get().getModEventBus());
		Particles.register(FMLJavaModLoadingContext.get().getModEventBus());
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::configScreen);
	}
}
