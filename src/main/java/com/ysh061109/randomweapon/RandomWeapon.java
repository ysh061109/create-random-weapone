package com.ysh061109.randomweapon;

import com.ysh061109.randomweapon.net.Network;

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
		Network.register();
	}
}
