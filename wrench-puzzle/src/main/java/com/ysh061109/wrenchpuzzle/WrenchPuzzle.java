package com.ysh061109.wrenchpuzzle;

import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(WrenchPuzzle.ID)
public class WrenchPuzzle {
	public static final String ID = "wrenchpuzzle";

	public WrenchPuzzle() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Network.register();
	}
}
