package com.ysh061109.sapper.client;

import com.ysh061109.sapper.Ghost;
import com.ysh061109.sapper.Skill;
import com.ysh061109.sapper.Tools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 핫바 오른쪽: 지뢰마다 남은 개수와 다음 것이 차는 시간, 깔린 수. 손에 든 것은 밝게 보입니다. */
public final class Hud {
	private static int[] count = new int[Skill.values().length], wait = new int[Skill.values().length];
	private static int placed, max;
	private static long received;

	private Hud() {}

	public static void stock(int[] newCount, int[] newWait, int newPlaced, int newMax) {
		var level = Minecraft.getInstance().level;
		if (level == null || newCount.length != Skill.values().length || newWait.length != Skill.values().length)
			return;
		count = newCount;
		wait = newWait;
		placed = newPlaced;
		max = newMax;
		received = level.getGameTime();
	}

	static void render(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || !Tools.carries(mc.player, Tools.WRENCH))
			return;
		Skill held = Tools.skillFor(mc.player);
		if (held == null)
			return;
		int x = Math.min(width / 2 + 98, width - Skill.values().length * 22 - 2), y = height - 22;
		long passed = mc.level.getGameTime() - received;
		for (Skill skill : Skill.values()) {
			int i = skill.ordinal(), left = x + i * 22;
			g.fill(left, y, left + 20, y + 20, skill == held ? 0xD0402A10 : 0x90101014);
			g.renderItem(Ghost.item(skill.held), left + 2, y + 2);
			String number = String.valueOf(count[i]);
			g.pose().pushPose();
			g.pose().translate(0, 0, 200);
			g.drawString(mc.font, number, left + 20 - mc.font.width(number), y + 12, count[i] > 0 ? 0xFFFFFFFF : 0xFFFF6B5A);
			long ticks = wait[i] - passed;
			if (ticks > 0)
				g.drawString(mc.font, String.valueOf((ticks + 19) / 20), left + 2, y - 9, 0xFFC9C2B2);
			g.pose().popPose();
		}
		Component line = Component.translatable(held == Skill.DETONATE ? "sapper.hud.detonate" : "sapper.hud.throw",
			Component.translatable(held.key()), placed, max);
		g.drawString(mc.font, line, Math.min(x, width - mc.font.width(line) - 2), y - 20, 0xFFF2E6C9);
	}
}
