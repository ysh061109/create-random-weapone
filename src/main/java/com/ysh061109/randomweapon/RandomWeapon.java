package com.ysh061109.randomweapon;

import com.ysh061109.randomweapon.net.Network;

import com.ysh061109.randomweapon.client.ClientSetup;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(RandomWeapon.ID)
public class RandomWeapon {
	public static final String ID = "randomweapon";

	public RandomWeapon() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
		Sounds.register(FMLJavaModLoadingContext.get().getModEventBus());
		Items.register(FMLJavaModLoadingContext.get().getModEventBus());
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::configScreen);
		Network.register();
	}
}
