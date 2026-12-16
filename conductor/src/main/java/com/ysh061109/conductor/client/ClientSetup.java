package com.ysh061109.conductor.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

public final class ClientSetup {
	private ClientSetup() {}

	/** 모드 아이디가 아니라 라이브러리 클래스 자체를 찾습니다(빌드마다 모드 아이디가 다릅니다). */
	private static boolean yaclPresent() {
		try {
			Class.forName("dev.isxander.yacl3.api.YetAnotherConfigLib", false, ClientSetup.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return ModList.get().isLoaded("yet_another_config_lib_v3") || ModList.get().isLoaded("yacl");
		}
	}

	/** YetAnotherConfigLib가 있으면 모드 목록에 설정 버튼을 답니다. 없어도 모드는 작동합니다. */
	public static void configScreen() {
		if (yaclPresent())
			ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> YaclScreen.create(parent)));
	}
}
