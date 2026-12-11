package com.ysh061109.wrenchpuzzle.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

public final class ClientSetup {
	private ClientSetup() {}

	/** Puts a "Config" button in the mod list when YetAnotherConfigLib is installed. */
	public static void configScreen() {
		if (ModList.get().isLoaded("yet_another_config_lib_v3"))
			ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> YaclScreen.create(parent)));
	}
}
