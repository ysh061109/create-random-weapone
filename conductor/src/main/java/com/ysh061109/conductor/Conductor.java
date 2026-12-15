package com.ysh061109.conductor;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import com.ysh061109.conductor.rail.RailLayer;

@Mod(Conductor.ID)
public class Conductor {
	public static final String ID = "conductor";
	public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

	public Conductor() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Registrations.register(FMLJavaModLoadingContext.get().getModEventBus());
		MinecraftForge.EVENT_BUS.addListener(RailLayer::tick);
		MinecraftForge.EVENT_BUS.addListener(com.ysh061109.conductor.rail.TrainSpawner::tick);
		MinecraftForge.EVENT_BUS.addListener(com.ysh061109.conductor.rail.Driver::tick);
	}
}
