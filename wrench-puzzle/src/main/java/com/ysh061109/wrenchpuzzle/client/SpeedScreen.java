package com.ysh061109.wrenchpuzzle.client;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import com.ysh061109.wrenchpuzzle.SpeedSession;
import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Create's own rotation speed controller panel, the one that opens when the wrench is held on a controller: the same
 * class, textures, sounds and behaviour, with the same two rows and a milestone every 32. Only what happens on
 * release is different: the picked speed goes to the puzzle instead of to a block.
 */
public final class SpeedScreen extends ValueSettingsScreen {
	private boolean sent;

	public SpeedScreen(int target) {
		super(BlockPos.ZERO, board(target), new ValueSettings(1, 16), picked -> {}, 0);
	}

	private static ValueSettingsBoard board(int target) {
		List<Component> rows = List.of(Component.literal("⟳").withStyle(ChatFormatting.BOLD),
			Component.literal("⟲").withStyle(ChatFormatting.BOLD));
		ValueSettingsFormatter formatter = new ValueSettingsFormatter(settings -> Component.literal(
			Math.max(1, Math.abs(settings.value())) + (settings.row() == 0 ? "⟳" : "⟲"))
			.withStyle(ChatFormatting.BOLD));
		return new ValueSettingsBoard(Component.translatable("wrenchpuzzle.speed.target_title", target),
			SpeedSession.MAX_RPM, 32, rows, formatter);
	}

	@Override
	protected void saveAndClose(double mouseX, double mouseY) {
		sent = true;
		Network.sendToServer(new Network.Release(Math.max(1, getClosestCoordinate((int) mouseX, (int) mouseY).value())));
		onClose();
	}

	@Override
	public void onClose() {
		if (!sent) { // backing out costs nothing
			sent = true;
			Network.sendToServer(new Network.Release(-1));
		}
		super.onClose();
	}
}
