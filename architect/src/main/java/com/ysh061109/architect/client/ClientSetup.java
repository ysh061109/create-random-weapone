package com.ysh061109.architect.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

public final class ClientSetup {
	private ClientSetup() {}

	private static boolean yaclPresent() {
		try {
			Class.forName("dev.isxander.yacl3.api.YetAnotherConfigLib", false, ClientSetup.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return ModList.get().isLoaded("yet_another_config_lib_v3") || ModList.get().isLoaded("yacl");
		}
	}

	public static void configScreen() {
		if (yaclPresent())
			ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> YaclScreen.create(parent)));
	}

	/** Called from the item's right-click: opens the blueprint picker over whatever screen (usually none) is up. */
	public static void openPicker() {
		Minecraft.getInstance().setScreen(new BlueprintScreen());
	}
}
