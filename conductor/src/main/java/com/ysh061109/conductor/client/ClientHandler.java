package com.ysh061109.conductor.client;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsHandler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** 클라이언트에서 Create의 실제 조종 화면(키 안내와 조종 입력)을 시작합니다. */
public final class ClientHandler {
	private ClientHandler() {}

	public static void startControls(int entityId, BlockPos controlsPos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null && mc.level.getEntity(entityId) instanceof AbstractContraptionEntity entity)
			ControlsHandler.startControlling(entity, controlsPos);
	}
}
