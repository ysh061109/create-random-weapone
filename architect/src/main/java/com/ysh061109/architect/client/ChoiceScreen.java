package com.ysh061109.architect.client;

import com.ysh061109.architect.Architects;
import com.ysh061109.architect.net.ChoicePacket;
import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.StatePacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The build is finished: pick one of the three attacks. Opened by the server's {@link StatePacket}. */
public final class ChoiceScreen extends Screen {
	private static final int OPTION_W = 150, GAP = 12, PANEL_W = 520, PANEL_H = 132;

	private final StatePacket info;

	private ChoiceScreen(StatePacket info) {
		super(Component.translatable("architect.choice.title"));
		this.info = info;
	}

	public static void open(StatePacket info) {
		Minecraft.getInstance().setScreen(new ChoiceScreen(info));
	}

	@Override
	protected void init() {
		int total = OPTION_W * 3 + GAP * 2, left = width / 2 - total / 2, y = height / 2 - 4;
		option(left, y, Architects.Choice.FORWARD, "forward");
		option(left + OPTION_W + GAP, y, Architects.Choice.ORBIT, "orbit");
		option(left + 2 * (OPTION_W + GAP), y, Architects.Choice.LAUNCH, "launch");
	}

	private void option(int x, int y, Architects.Choice choice, String key) {
		addRenderableWidget(new BlueprintButton(x, y, OPTION_W, 20,
			Component.translatable("architect.choice." + key), () -> pick(choice)));
	}

	private void pick(Architects.Choice choice) {
		Network.sendToServer(new ChoicePacket(choice.ordinal()));
		onClose();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int left = width / 2 - PANEL_W / 2, right = left + PANEL_W;
		int top = height / 2 - 78, bottom = top + PANEL_H;
		g.fillGradient(left, top, right, bottom, 0xF21E5E8E, 0xF20A2A4E);
		BlueprintButton.outline(g, left + 4, top + 4, right - 4, bottom - 4, 0x88EAF6FF);
		BlueprintButton.outline(g, left + 7, top + 7, right - 7, bottom - 7, 0x44A9D2EE);
		g.drawCenteredString(font, title, width / 2, top + 14, 0xFFEAF6FF);
		String[] keys = {"forward", "orbit", "launch"};
		for (int i = 0; i < keys.length; i++) {
			int cx = width / 2 + (i - 1) * (OPTION_W + GAP);
			g.drawCenteredString(font, Component.translatable("architect.choice." + keys[i] + ".desc"), cx, height / 2 + 22,
				0xFFA9D2EE);
		}
		super.render(g, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false; // the server picks for you on a timeout anyway; no need to leave this undecided
	}
}
