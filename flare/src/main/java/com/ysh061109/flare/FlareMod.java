package com.ysh061109.flare;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(FlareMod.ID)
public class FlareMod {
	public static final String ID = "flare";

	public FlareMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		bus.addListener(Registrations::attributes);
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Tick.class);
	}
}
