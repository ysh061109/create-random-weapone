package com.ysh061109.wrenchpuzzle.client;

import com.simibubi.create.foundation.gui.AllIcons;
import com.ysh061109.wrenchpuzzle.Ghost;
import com.ysh061109.wrenchpuzzle.net.MenuPacket;
import com.ysh061109.wrenchpuzzle.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 우클릭 선택 창: 저장(퍼즐을 풀어 공격을 저장)과 반출(저장한 공격을 방출) 두 가지.
 * 바탕은 Create의 안산암 케이스(이어진 그림판) 나무 면이고, 맨 바깥 테두리만 황동 케이스의 황동 선입니다.
 */
public final class ChargeMenuScreen extends Screen {
	private static final int PANEL_W = 214, BTN_H = 46, GAP = 8;
	private static final int CREAM = 0xFFF2E6C9, DIM = 0xFFB3A78F;

	private record Option(Component label, AllIcons icon, net.minecraft.world.item.ItemStack item, int action, boolean enabled) {}

	private final int stored, cap;
	/** One row of buttons per entry: the puzzle pair, then the drill and saw skills. */
	private final java.util.List<java.util.List<Option>> rows = new java.util.ArrayList<>();
	private final int panelH;

	private ChargeMenuScreen(int stored, int cap, int flags) {
		super(Component.translatable("wrenchpuzzle.menu.title"));
		this.stored = stored;
		this.cap = cap;
		if ((flags & MenuPacket.HAS_PARTS) != 0)
			rows.add(java.util.List.of(
				new Option(Component.translatable("wrenchpuzzle.menu.store"), AllIcons.I_CONFIG_SAVE, null, MenuPacket.STORE, true),
				new Option(Component.translatable("wrenchpuzzle.menu.release"), AllIcons.I_SEND_ONLY, null, MenuPacket.RELEASE, stored > 0)));
		java.util.List<Option> tools = new java.util.ArrayList<>();
		if ((flags & MenuPacket.HAS_DRILL) != 0) {
			tools.add(new Option(Component.translatable("wrenchpuzzle.menu.drill"), null, Ghost.item("create:mechanical_drill"), MenuPacket.DRILL, true));
			tools.add(new Option(Component.translatable("wrenchpuzzle.menu.bulldoze"), null, Ghost.item("create:mechanical_drill"), MenuPacket.BULLDOZE, true));
		}
		if ((flags & MenuPacket.HAS_SAW) != 0)
			tools.add(new Option(Component.translatable("wrenchpuzzle.menu.saw"), null, Ghost.item("create:mechanical_saw"), MenuPacket.SAW, true));
		if (!tools.isEmpty())
			rows.add(tools);
		this.panelH = 40 + rows.size() * (BTN_H + GAP);
	}

	public static void open(MenuPacket packet) {
		Minecraft.getInstance().setScreen(new ChargeMenuScreen(packet.stored(), packet.cap(), packet.flags()));
	}

	private int left() {
		return width / 2 - PANEL_W / 2;
	}

	private int top() {
		return height / 2 - panelH / 2;
	}

	private int btnW(int row) {
		return rows.get(row).size() >= 3 ? 62 : 90;
	}

	private int buttonX(int row, int i) {
		int w = btnW(row), count = rows.get(row).size();
		int total = count * w + (count - 1) * GAP;
		return left() + (PANEL_W - total) / 2 + i * (w + GAP);
	}

	private int buttonY(int row) {
		return top() + 36 + row * (BTN_H + GAP);
	}

	private static void casing(GuiGraphics g, int x, int y, int w, int h) {
		g.blit(CasingPanel.get(w, h), x, y, 0, 0, w, h, w, h);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int left = left(), top = top();
		int right = left + PANEL_W;
		casing(g, left, top, PANEL_W, panelH);
		g.fill(left + 4, top + 6, right - 4, top + 31, 0x66000000); // 글씨가 잘 읽히게 어둡게 깐 띠

		g.drawCenteredString(font, title, width / 2, top + 10, CREAM);
		String info = Component.translatable("wrenchpuzzle.menu.stored", stored + (cap > 0 ? "/" + cap : "")).getString();
		g.drawCenteredString(font, info, width / 2, top + 21, CREAM);

		for (int r = 0; r < rows.size(); r++)
			for (int i = 0; i < rows.get(r).size(); i++) {
				Option option = rows.get(r).get(i);
				int w = btnW(r), x = buttonX(r, i), y = buttonY(r);
				boolean hovered = option.enabled() && inside(mouseX, mouseY, x, y, w);
				casing(g, x, y, w, BTN_H);
				if (hovered)
					g.fill(x + 3, y + 3, x + w - 3, y + BTN_H - 3, 0x40FFE9B0); // 올려 두면 밝아짐
				if (!option.enabled())
					g.fill(x, y, x + w, y + BTN_H, 0xA0101010); // 누를 수 없으면 어둡게
				if (option.icon() != null)
					option.icon().render(g, x + (w - 16) / 2, y + 7);
				else
					g.renderItem(option.item(), x + (w - 16) / 2, y + 7);
				g.drawCenteredString(font, option.label(), x + w / 2, y + BTN_H - 14, option.enabled() ? CREAM : DIM);
			}
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int w) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + BTN_H;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		for (int r = 0; r < rows.size(); r++)
			for (int i = 0; i < rows.get(r).size(); i++) {
				Option option = rows.get(r).get(i);
				if (option.enabled() && inside(mouseX, mouseY, buttonX(r, i), buttonY(r), btnW(r))) {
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
