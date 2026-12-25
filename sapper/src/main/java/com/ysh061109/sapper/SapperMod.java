package com.ysh061109.sapper;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** 지뢰병: Create 부품으로 만든 지뢰를 던져 깔고 터뜨리는 직업. */
@Mod(SapperMod.ID)
public class SapperMod {
	public static final String ID = "sapper";

	public SapperMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SapperConfig.SPEC, "sapper-pvp.toml");
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Tools.class);
		MinecraftForge.EVENT_BUS.register(Field.class);
		MinecraftForge.EVENT_BUS.register(BoundEffect.class);
		com.ysh061109.sapper.net.Network.register();
		net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
			() -> () -> com.ysh061109.sapper.client.ConfigScreen.register());
	}
}
