package com.ysh061109.wrenchpuzzle.client;

import com.simibubi.create.foundation.gui.AllIcons;
import com.ysh061109.wrenchpuzzle.net.MenuPacket;
import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Create-style choice when right-click has something to choose: store a solved attack, launch one now, or start a
 * new puzzle. A dark wood panel with brass edges, and brass-framed buttons with Create's own icons.
 */
public final class ChargeMenuScreen extends Screen {
	private static final int PANEL_W = 214, PANEL_H = 98, BTN_W = 62, BTN_H = 46, GAP = 8;
	private static final int WOOD = 0xF02B2016, WOOD_LIGHT = 0xFF4A3822, WOOD_HOVER = 0xFF6B5330, WOOD_OFF = 0xFF1F1812;
	private static final int BRASS = 0xFFC9A04A, BRASS_DARK = 0xFF6B5322, BRASS_OFF = 0xFF4A3C22;
	private static final int CREAM = 0xFFF2E6C9, DIM = 0xFF8C7A5E;

	private record Option(Component label, AllIcons icon, int action, boolean enabled) {}

	private final boolean ready;
	private final int stored, cap;
	private final Option[] options;

	private ChargeMenuScreen(boolean ready, int stored, int cap) {
		super(Component.translatable("wrenchpuzzle.menu.title"));
		this.ready = ready;
		this.stored = stored;
		this.cap = cap;
		this.options = new Option[] {
			new Option(Component.translatable("wrenchpuzzle.menu.store"), AllIcons.I_CONFIG_SAVE, MenuPacket.STORE, ready),
			new Option(Component.translatable("wrenchpuzzle.menu.release"), AllIcons.I_SEND_ONLY, MenuPacket.RELEASE,
				ready || stored > 0),
			new Option(Component.translatable("wrenchpuzzle.menu.start"), AllIcons.I_PLAY, MenuPacket.START, true)};
	}

	public static void open(MenuPacket packet) {
		Minecraft.getInstance().setScreen(new ChargeMenuScreen(packet.ready(), packet.stored(), packet.cap()));
	}

	private int left() {
		return width / 2 - PANEL_W / 2;
	}

	private int top() {
		return height / 2 - PANEL_H / 2;
	}

	private int buttonX(int i) {
		int row = 3 * BTN_W + 2 * GAP;
		return left() + (PANEL_W - row) / 2 + i * (BTN_W + GAP);
	}

	private int buttonY() {
		return top() + 36;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int left = left(), top = top();
		int right = left + PANEL_W, bottom = top + PANEL_H;
		g.fill(left, top, right, bottom, WOOD);
		g.fill(left, top, right, top + 2, BRASS);
		g.fill(left, bottom - 2, right, bottom, BRASS);
		g.fill(left, top, left + 2, bottom, BRASS);
		g.fill(right - 2, top, right, bottom, BRASS);
		g.fill(left + 4, top + 4, right - 4, top + 5, BRASS_DARK);
		g.fill(left + 4, bottom - 5, right - 4, bottom - 4, BRASS_DARK);

		g.drawCenteredString(font, title, width / 2, top + 10, CREAM);
		String info = Component.translatable(ready ? "wrenchpuzzle.menu.info_ready" : "wrenchpuzzle.menu.info_none").getString()
			+ "  ·  " + Component.translatable("wrenchpuzzle.menu.stored", stored + (cap > 0 ? "/" + cap : "")).getString();
		g.drawCenteredString(font, info, width / 2, top + 22, DIM);

		for (int i = 0; i < options.length; i++) {
			Option option = options[i];
			int x = buttonX(i), y = buttonY();
			boolean hovered = option.enabled() && inside(mouseX, mouseY, x, y);
			int fill = !option.enabled() ? WOOD_OFF : hovered ? WOOD_HOVER : WOOD_LIGHT;
			int edge = option.enabled() ? BRASS : BRASS_OFF;
			g.fill(x, y, x + BTN_W, y + BTN_H, fill);
			g.fill(x, y, x + BTN_W, y + 1, edge);
			g.fill(x, y + BTN_H - 1, x + BTN_W, y + BTN_H, edge);
			g.fill(x, y, x + 1, y + BTN_H, edge);
			g.fill(x + BTN_W - 1, y, x + BTN_W, y + BTN_H, edge);
			option.icon().render(g, x + (BTN_W - 16) / 2, y + 5);
			if (!option.enabled())
				g.fill(x + (BTN_W - 16) / 2, y + 5, x + (BTN_W + 16) / 2, y + 21, 0xAA1F1812); // dim the icon when it can't be picked
			g.drawCenteredString(font, option.label(), x + BTN_W / 2, y + BTN_H - 11,
				option.enabled() ? CREAM : DIM);
		}
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y) {
		return mouseX >= x && mouseX < x + BTN_W && mouseY >= y && mouseY < y + BTN_H;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		for (int i = 0; i < options.length; i++) {
			Option option = options[i];
			if (option.enabled() && inside(mouseX, mouseY, buttonX(i), buttonY())) {
				Network.sendToServer(new Network.MenuAction(option.action()));
				onClose();
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
