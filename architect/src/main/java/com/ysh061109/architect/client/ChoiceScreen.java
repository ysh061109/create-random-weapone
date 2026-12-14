package com.ysh061109.architect.client;

import com.ysh061109.architect.Architects;
import com.ysh061109.architect.net.ChoicePacket;
import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.StatePacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The build is finished: pick one of the three attacks. Opened by the server's {@link StatePacket}. */
public final class ChoiceScreen extends Screen {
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
		int w = 150, gap = 14, total = w * 3 + gap * 2, left = width / 2 - total / 2, y = height / 2;
		option(left, y, w, Architects.Choice.FORWARD, "forward");
		option(left + w + gap, y, w, Architects.Choice.ORBIT, "orbit");
		option(left + 2 * (w + gap), y, w, Architects.Choice.LAUNCH, "launch");
	}

	private void option(int x, int y, int w, Architects.Choice choice, String key) {
		addRenderableWidget(Button.builder(Component.translatable("architect.choice." + key), b -> pick(choice))
			.bounds(x, y, w, 20)
			.build());
	}

	private void pick(Architects.Choice choice) {
		Network.sendToServer(new ChoicePacket(choice.ordinal()));
		onClose();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		g.drawCenteredString(font, title, width / 2, height / 2 - 50, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.translatable("architect.choice.forward.desc"), width / 2 - 165, height / 2 + 26, 0xFFBBBBBB);
		g.drawCenteredString(font, Component.translatable("architect.choice.orbit.desc"), width / 2, height / 2 + 26, 0xFFBBBBBB);
		g.drawCenteredString(font, Component.translatable("architect.choice.launch.desc"), width / 2 + 165, height / 2 + 26, 0xFFBBBBBB);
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
