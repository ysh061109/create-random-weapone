package com.ysh061109.launcher;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(LauncherMod.ID)
public class LauncherMod {
	public static final String ID = "launcher";

	public LauncherMod() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		Registrations.register(bus);
		MinecraftForge.EVENT_BUS.register(Kit.class);
		MinecraftForge.EVENT_BUS.register(Lock.class);
		MinecraftForge.EVENT_BUS.register(Blast.class);
	}
}
