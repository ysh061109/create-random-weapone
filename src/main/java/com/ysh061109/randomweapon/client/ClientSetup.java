package com.ysh061109.randomweapon.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

public final class ClientSetup {
	private ClientSetup() {}

	/** Looks for the library itself, not for a mod id, which differs between builds of it. */
	private static boolean yaclPresent() {
		try {
			Class.forName("dev.isxander.yacl3.api.YetAnotherConfigLib", false, ClientSetup.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return ModList.get().isLoaded("yet_another_config_lib_v3") || ModList.get().isLoaded("yacl");
		}
	}

	/** Puts a "Config" button in the mod list when YetAnotherConfigLib is installed. */
	public static void configScreen() {
		if (yaclPresent())
			ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> YaclScreen.create(parent)));
	}
}
