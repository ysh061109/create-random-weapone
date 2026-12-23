package com.ysh061109.driller.client;

import java.util.ArrayList;
import java.util.List;

import com.ysh061109.driller.Ghost;
import com.ysh061109.driller.Skill;
import com.ysh061109.driller.Tools;
import com.ysh061109.driller.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 우클릭 스킬 창. 첫 줄은 드릴, 둘째 줄은 톱 스킬입니다. 바탕은 Create의 케이스 그림입니다. */
public final class SkillScreen extends Screen {
	private static final int PANEL_W = 236, BTN_W = 70, BTN_H = 46, GAP = 6;
	private static final int CREAM = 0xFFF2E6C9;

	private final List<List<Skill>> rows = new ArrayList<>();

	private SkillScreen(int flags) {
		super(Component.translatable("driller.menu.title"));
		if ((flags & Tools.HAS_DRILL) != 0)
			rows.add(List.of(Skill.FLATTEN, Skill.STAB));
		if ((flags & Tools.HAS_SAW) != 0)
			rows.add(List.of(Skill.BEARING, Skill.FELL, Skill.FLOOR));
	}

	public static void open(int flags) {
		Minecraft.getInstance().setScreen(new SkillScreen(flags));
	}

	private int panelH() {
		return 26 + rows.size() * (BTN_H + GAP) + 4;
	}

	private int buttonX(int row, int i) {
		int count = rows.get(row).size();
		return width / 2 - (count * BTN_W + (count - 1) * GAP) / 2 + i * (BTN_W + GAP);
	}

	private int buttonY(int row) {
		return height / 2 - panelH() / 2 + 24 + row * (BTN_H + GAP);
	}

	private static void casing(GuiGraphics g, int x, int y, int w, int h) {
		g.blit(CasingPanel.get(w, h), x, y, 0, 0, w, h, w, h);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int left = width / 2 - PANEL_W / 2, top = height / 2 - panelH() / 2;
		casing(g, left, top, PANEL_W, panelH());
		g.fill(left + 4, top + 5, left + PANEL_W - 4, top + 20, 0x66000000);
		g.drawCenteredString(font, title, width / 2, top + 9, CREAM);
		for (int r = 0; r < rows.size(); r++)
			for (int i = 0; i < rows.get(r).size(); i++) {
				Skill skill = rows.get(r).get(i);
				int x = buttonX(r, i), y = buttonY(r);
				casing(g, x, y, BTN_W, BTN_H);
				if (inside(mouseX, mouseY, x, y))
					g.fill(x + 3, y + 3, x + BTN_W - 3, y + BTN_H - 3, 0x40FFE9B0);
				g.renderItem(Ghost.item(skill.drill ? Tools.DRILL : Tools.SAW), x + (BTN_W - 16) / 2, y + 7);
				g.drawCenteredString(font, Component.translatable(skill.key()), x + BTN_W / 2, y + BTN_H - 14, CREAM);
			}
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y) {
		return mouseX >= x && mouseX < x + BTN_W && mouseY >= y && mouseY < y + BTN_H;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		for (int r = 0; r < rows.size(); r++)
			for (int i = 0; i < rows.get(r).size(); i++)
				if (inside(mouseX, mouseY, buttonX(r, i), buttonY(r))) {
					Network.pick(rows.get(r).get(i));
					onClose();
					return true;
				}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
