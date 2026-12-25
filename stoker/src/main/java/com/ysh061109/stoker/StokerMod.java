package com.ysh061109.stoker;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** 화부: 블레이즈 버너와 기계팔이 주인공인 직업. */
@Mod(StokerMod.ID)
public class StokerMod {
	public static final String ID = "stoker";

	public StokerMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, StokerConfig.SPEC, "stoker-pvp.toml");
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Tools.class);
		MinecraftForge.EVENT_BUS.register(Skills.class);
		MinecraftForge.EVENT_BUS.register(Pack.class);
		com.ysh061109.stoker.net.Network.register();
		net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
			() -> () -> com.ysh061109.stoker.client.ConfigScreen.register());
	}
}
