package com.ysh061109.foreman;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ForemanMod.ID)
public class ForemanMod {
	public static final String ID = "foreman";

	public ForemanMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ForemanConfig.SPEC, "foreman-pvp.toml");
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(SquashedEffect.class);
		MinecraftForge.EVENT_BUS.register(Tools.class);
		MinecraftForge.EVENT_BUS.register(Skills.class);
		com.ysh061109.foreman.net.Network.register();
		net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
			() -> () -> com.ysh061109.foreman.client.ConfigScreen.register());
	}
}
