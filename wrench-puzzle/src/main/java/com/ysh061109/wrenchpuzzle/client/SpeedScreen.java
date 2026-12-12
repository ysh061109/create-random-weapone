package com.ysh061109.wrenchpuzzle.client;

import org.lwjgl.glfw.GLFW;

import com.ysh061109.wrenchpuzzle.SpeedSession;
import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Modelled on the value panel that Create opens when you hold the wrench on a rotation speed controller: one bar with
 * a milestone every 16, the value follows the mouse (shift snaps to milestones, the wheel nudges by one), and letting
 * go of the use key confirms it. Drawn with plain rectangles, not with Create's textures.
 */
public final class SpeedScreen extends Screen {
	private static final int MAX = SpeedSession.MAX_RPM, INTERVAL = 16, MILESTONE = 4, SCALE = 1, START = 16;
	private final int target;
	private int value = START, ticksOpen, lastSoundTick = -10;
	private int left, top, width, labelWidth;
	private float zoom = 1f;

	public SpeedScreen(int target) {
		super(Component.translatable("wrenchpuzzle.speed.screen"));
		this.target = target;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		labelWidth = font.width(Component.translatable("wrenchpuzzle.speed.label"));
		int bar = (MAX + 1) * SCALE + 1 + (MAX / INTERVAL + 1) * MILESTONE;
		width = labelWidth + 14 + bar + 10;
		zoom = Math.min(1f, (this.width() - 16f) / width);
		left = Math.round((this.width() - width * zoom) / 2f);
		top = Math.round(super.height * 0.55f);
		// start the cursor on the starting value, as Create does
		double x = left + zoom * coordinate(value), y = top + zoom * 5.5;
		double factor = minecraft.getWindow().getGuiScale();
		GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), x * factor, y * factor);
	}

	private int width() {
		return super.width;
	}

	private int coordinate(int v) {
		return labelWidth + 14 + 4 + v * SCALE + (v / INTERVAL) * MILESTONE;
	}

	private int closest(double mouseX, boolean snap) {
		double local = (mouseX - left) / zoom;
		int best = 0;
		double bestDistance = Double.MAX_VALUE;
		for (int v = 0; v <= MAX; v++) {
			if (snap && v % INTERVAL != 0 && v != MAX)
				continue;
			double d = Math.abs(local - coordinate(v));
			if (d < bestDistance) {
				bestDistance = d;
				best = v;
			}
		}
		return best;
	}

	@Override
	public void tick() {
		ticksOpen++;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		float fade = Mth.clamp((ticksOpen + partialTick) / 4f, 0f, 1f);
		g.fill(0, 0, super.width, super.height, (int) (fade * 0x80) << 24 | 0x101010);
		int next = closest(mouseX, hasShiftDown());
		if (ticksOpen >= 1 && next != value && ticksOpen - lastSoundTick >= 1) {
			lastSoundTick = ticksOpen;
			float pitch = Mth.lerp(next / (float) MAX, 1.15f, 1.5f);
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.25f));
		}
		if (ticksOpen >= 1)
			value = next;

		g.pose().pushPose();
		g.pose().translate(left, top, 0);
		g.pose().scale(zoom, zoom, 1f);
		int height = 11, barLeft = labelWidth + 14;
		// brass frame, label, bar
		g.fill(-4, -4, width + 4, height + 4, 0xFF6F5120);
		g.fill(-3, -3, width + 3, height + 3, 0xFFC9A24E);
		g.fill(-1, -1, width + 1, height + 1, 0xFF8A6A2C);
		g.fill(0, 0, barLeft - 2, height, 0xFFE8D3A0);
		g.fill(barLeft, 0, width, height, 0xFF5A4322);
		g.drawString(font, Component.translatable("wrenchpuzzle.speed.label"), 6, 2, 0xFF442000, false);
		int cursorX = coordinate(value);
		g.fill(barLeft + 4, 3, cursorX, 8, 0xFFE0A93A);
		for (int m = 0; m <= MAX; m += INTERVAL)
			g.fill(coordinate(m) - 2, 1, coordinate(m) - 1, 10, m % 64 == 0 ? 0xFFF6E7B8 : 0xFFB89655);
		// the cursor with the number
		Component readout = Component.translatable("wrenchpuzzle.speed.rpm", value);
		int box = (font.width(readout) / 2) * 2 + 3;
		g.fill(cursorX - 2, -2, cursorX + box, height + 2, 0xFF442000);
		g.fill(cursorX - 1, -1, cursorX + box - 1, height + 1, 0xFFEBC66B);
		g.drawString(font, readout, cursorX + 2, 2, 0xFF442000, false);
		g.pose().popPose();

		g.drawCenteredString(font, Component.translatable("wrenchpuzzle.speed.target_title", target), super.width / 2,
			top - 18, 0xFFDDDDDD);
		g.drawCenteredString(font, Component.translatable("wrenchpuzzle.speed.tip"), super.width / 2,
			Math.round(top + 11 * zoom + 14), 0xFFDDDDDD);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
		int step = hasShiftDown() ? INTERVAL : 1;
		value = Mth.clamp(value + (int) Math.signum(delta) * step, 0, MAX);
		double factor = minecraft.getWindow().getGuiScale();
		GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), (left + zoom * coordinate(value)) * factor,
			mouseY * factor);
		return true;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (minecraft.options.keyUse.matchesMouse(button) && ticksOpen >= 1) {
			confirm();
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean keyReleased(int key, int scan, int modifiers) {
		if (minecraft.options.keyUse.matches(key, scan) && ticksOpen >= 1) {
			confirm();
			return true;
		}
		return super.keyReleased(key, scan, modifiers);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (key == GLFW.GLFW_KEY_ESCAPE) { // backing out costs nothing
			Network.sendToServer(new Network.Release(-1));
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	private void confirm() {
		Network.sendToServer(new Network.Release(value));
		onClose();
	}
}
