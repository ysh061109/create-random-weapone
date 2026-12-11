package com.ysh061109.wrenchpuzzle;

import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import com.ysh061109.wrenchpuzzle.client.ClientSetup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(WrenchPuzzle.ID)
public class WrenchPuzzle {
	public static final String ID = "wrenchpuzzle";

	public WrenchPuzzle() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
		Network.register();
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::configScreen);
	}
}
