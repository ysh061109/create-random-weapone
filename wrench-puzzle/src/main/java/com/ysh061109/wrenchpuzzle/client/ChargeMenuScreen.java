package com.ysh061109.wrenchpuzzle.client;

import com.simibubi.create.foundation.gui.AllIcons;
import com.ysh061109.wrenchpuzzle.net.MenuPacket;
import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 우클릭 선택 창: 저장(퍼즐을 풀어 공격을 저장)과 반출(저장한 공격을 방출) 두 가지.
 * 바탕은 Create의 안산암 케이스 텍스처를 타일처럼 깔고, 외곽선은 황동 선으로 그립니다.
 */
public final class ChargeMenuScreen extends Screen {
	private static final ResourceLocation ANDESITE = new ResourceLocation("create", "textures/block/andesite_casing.png");
	private static final int PANEL_W = 214, PANEL_H = 98, BTN_W = 90, BTN_H = 46, GAP = 8;
	/** Create 황동 블록 텍스처의 밝은 색, 중간 색, 어두운 색. */
	private static final int BRASS_LIGHT = 0xFFE4B763, BRASS = 0xFFC89B59, BRASS_DARK = 0xFF724731;
	private static final int CREAM = 0xFFF2E6C9, DIM = 0xFF9A8E78;

	private record Option(Component label, AllIcons icon, int action, boolean enabled) {}

	private final int stored, cap;
	private final Option[] options;

	private ChargeMenuScreen(int stored, int cap) {
		super(Component.translatable("wrenchpuzzle.menu.title"));
		this.stored = stored;
		this.cap = cap;
		this.options = new Option[] {
			new Option(Component.translatable("wrenchpuzzle.menu.store"), AllIcons.I_CONFIG_SAVE, MenuPacket.STORE, true),
			new Option(Component.translatable("wrenchpuzzle.menu.release"), AllIcons.I_SEND_ONLY, MenuPacket.RELEASE, stored > 0)};
	}

	public static void open(MenuPacket packet) {
		Minecraft.getInstance().setScreen(new ChargeMenuScreen(packet.stored(), packet.cap()));
	}

	private int left() {
		return width / 2 - PANEL_W / 2;
	}

	private int top() {
		return height / 2 - PANEL_H / 2;
	}

	private int buttonX(int i) {
		int row = options.length * BTN_W + (options.length - 1) * GAP;
		return left() + (PANEL_W - row) / 2 + i * (BTN_W + GAP);
	}

	private int buttonY() {
		return top() + 36;
	}

	/** 안산암 케이스 텍스처를 16칸씩 이어 붙여 영역을 채웁니다. */
	private static void tile(GuiGraphics g, int x0, int y0, int x1, int y1) {
		g.enableScissor(x0, y0, x1, y1);
		for (int y = y0; y < y1; y += 16)
			for (int x = x0; x < x1; x += 16)
				g.blit(ANDESITE, x, y, 0, 0, 16, 16, 16, 16);
		g.disableScissor();
	}

	/** 황동 선: 바깥 한 줄은 밝게, 안쪽 한 줄은 어둡게. */
	private static void brassFrame(GuiGraphics g, int x0, int y0, int x1, int y1, boolean on) {
		int outer = on ? BRASS_LIGHT : BRASS_DARK, inner = on ? BRASS : BRASS_DARK;
		g.fill(x0, y0, x1, y0 + 1, outer);
		g.fill(x0, y1 - 1, x1, y1, outer);
		g.fill(x0, y0, x0 + 1, y1, outer);
		g.fill(x1 - 1, y0, x1, y1, outer);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, inner);
		g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, inner);
		g.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, inner);
		g.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, inner);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int left = left(), top = top();
		int right = left + PANEL_W, bottom = top + PANEL_H;
		tile(g, left, top, right, bottom);
		g.fill(left + 4, top + 6, right - 4, top + 31, 0x66000000); // 글씨가 잘 읽히게 어둡게 깐 띠
		brassFrame(g, left, top, right, bottom, true);

		g.drawCenteredString(font, title, width / 2, top + 10, CREAM);
		String info = Component.translatable("wrenchpuzzle.menu.stored", stored + (cap > 0 ? "/" + cap : "")).getString();
		g.drawCenteredString(font, info, width / 2, top + 21, CREAM);

		for (int i = 0; i < options.length; i++) {
			Option option = options[i];
			int x = buttonX(i), y = buttonY();
			boolean hovered = option.enabled() && inside(mouseX, mouseY, x, y);
			tile(g, x, y, x + BTN_W, y + BTN_H);
			if (hovered)
				g.fill(x, y, x + BTN_W, y + BTN_H, 0x40FFE9B0); // 올려 두면 밝아짐
			if (!option.enabled())
				g.fill(x, y, x + BTN_W, y + BTN_H, 0xA0101010); // 누를 수 없으면 어둡게
			brassFrame(g, x, y, x + BTN_W, y + BTN_H, option.enabled());
			option.icon().render(g, x + (BTN_W - 16) / 2, y + 7);
			g.drawCenteredString(font, option.label(), x + BTN_W / 2, y + BTN_H - 14, option.enabled() ? CREAM : DIM);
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
