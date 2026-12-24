package com.ysh061109.plumber.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

/** YetAnotherConfigLib가 있으면 모드 목록에 "설정" 버튼을 답니다. */
public final class ConfigScreen {
	private ConfigScreen() {}

	private static boolean yaclPresent() {
		try {
			Class.forName("dev.isxander.yacl3.api.YetAnotherConfigLib", false, ConfigScreen.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return ModList.get().isLoaded("yet_another_config_lib_v3") || ModList.get().isLoaded("yacl");
		}
	}

	public static void register() {
		if (yaclPresent())
			ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> YaclScreen.create(parent)));
	}
}
