package com.ysh061109.wrenchpuzzle.client;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import com.ysh061109.wrenchpuzzle.Config;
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

	/** @param motor whether this is the creative motor of the power puzzle rather than the speed controller */
	public SpeedScreen(int target, int direction, boolean motor) {
		super(BlockPos.ZERO, board(target, direction, motor), new ValueSettings(1, 16), picked -> {}, 0);
	}

	private static ValueSettingsBoard board(int target, int direction, boolean motor) {
		List<Component> rows = List.of(Component.literal("⟳").withStyle(ChatFormatting.BOLD),
			Component.literal("⟲").withStyle(ChatFormatting.BOLD));
		ValueSettingsFormatter formatter = new ValueSettingsFormatter(settings -> Component.literal(
			Math.max(1, Math.abs(settings.value())) + (settings.row() == 0 ? "⟳" : "⟲"))
			.withStyle(ChatFormatting.BOLD));
		return new ValueSettingsBoard(Component.translatable(motor ? "wrenchpuzzle.speed.motor_title" : "wrenchpuzzle.speed.target_title", target,
				Component.translatable(direction == 0 ? "wrenchpuzzle.dir.cw" : "wrenchpuzzle.dir.ccw")),
			SpeedSession.MAX_RPM, 32, rows, formatter);
	}

	/** Without the shift and wheel option the bar follows the mouse one RPM at a time and nothing snaps. */
	@Override
	public ValueSettings getClosestCoordinate(int mouseX, int mouseY) {
		if (Config.SNAP_AND_WHEEL.get())
			return super.getClosestCoordinate(mouseX, mouseY);
		int row = 0;
		double bestDiff = Double.MAX_VALUE;
		for (int r = 0; r < 2; r++) {
			double diff = Math.abs(getCoordinateOfValue(r, 0).y - mouseY);
			if (diff < bestDiff) {
				bestDiff = diff;
				row = r;
			}
		}
		int column = 0;
		bestDiff = Double.MAX_VALUE;
		for (int c = 0; c <= SpeedSession.MAX_RPM; c++) {
			double diff = Math.abs(getCoordinateOfValue(row, c).x - mouseX);
			if (diff < bestDiff) {
				bestDiff = diff;
				column = c;
			}
		}
		return new ValueSettings(row, column);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
		return Config.SNAP_AND_WHEEL.get() && super.mouseScrolled(mouseX, mouseY, delta);
	}

	@Override
	protected void saveAndClose(double mouseX, double mouseY) {
		sent = true;
		ValueSettings picked = getClosestCoordinate((int) mouseX, (int) mouseY);
		Network.sendToServer(new Network.Release(Math.max(1, picked.value()), picked.row()));
		onClose();
	}

	@Override
	public void onClose() {
		if (!sent) { // backing out costs nothing
			sent = true;
			Network.sendToServer(new Network.Release(-1, 0));
		}
		super.onClose();
	}
}
