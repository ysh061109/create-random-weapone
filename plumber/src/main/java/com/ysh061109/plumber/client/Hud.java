package com.ysh061109.plumber.client;

import com.ysh061109.plumber.Ghost;
import com.ysh061109.plumber.Skill;
import com.ysh061109.plumber.Tools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 핫바 오른쪽: 지금 손에 든 것으로 쓸 수 있는 스킬과 남은 대기시간. 창이 아니라 조작을 막지 않습니다. */
public final class Hud {
	private static final long[] END = new long[Skill.values().length];

	private Hud() {}

	private static final int[] TOTAL = new int[Skill.values().length], SPRAY = new int[Skill.values().length];

	public static void cooldown(int skill, int ticks, int spray) {
		var level = Minecraft.getInstance().level;
		if (level != null && skill >= 0 && skill < END.length)
		{
			END[skill] = level.getGameTime() + ticks;
			TOTAL[skill] = ticks;
			SPRAY[skill] = spray;
		}
	}

	/** 탱크에 남은 양: 뿜는 동안 줄고, 대기시간 동안 다시 찹니다. */
	private static double amount(int skill, long left) {
		if (left <= 0)
			return 1;
		long gone = TOTAL[skill] - left;
		if (gone < SPRAY[skill])
			return 1 - gone / (double) SPRAY[skill];
		return (gone - SPRAY[skill]) / (double) Math.max(1, TOTAL[skill] - SPRAY[skill]);
	}

	private static void gauge(GuiGraphics g, int x, int y, double amount, int colour) {
		int filled = (int) Math.round(18 * Math.max(0, Math.min(1, amount)));
		g.fill(x, y, x + 5, y + 18, 0x90101014);
		g.fill(x + 1, y + 18 - filled, x + 4, y + 18, colour);
	}

	static void render(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui)
			return;
		int x = width / 2 + 98, y = height - 20;
		for (Skill skill : Skill.values()) {
			if (!Tools.ready(mc.player, skill))
				continue;
			long left = END[skill.ordinal()] - mc.level.getGameTime();
			g.fill(x, y, x + 118, y + 18, 0x90101014);
			g.renderItem(Ghost.item(skill.held), x + 1, y + 1);
			Component name = Component.translatable(skill.sneak ? "plumber.hud.sneak" : "plumber.hud.use",
				Component.translatable(skill.key()));
			g.drawString(mc.font, name, x + 20, y + 1, 0xFFF2E6C9);
			Component state = left > 0 ? Component.translatable("plumber.hud.wait", (left + 19) / 20)
				: Component.translatable("plumber.hud.ready");
			g.drawString(mc.font, state, x + 20, y + 10, left > 0 ? 0xFFFF6B5A : 0xFF7BE07B);
			if (skill == Skill.HOSE || skill == Skill.LAVA)
				gauge(g, x + 119, y, amount(skill.ordinal(), left), skill == Skill.HOSE ? 0xFF4A9BEA : 0xFFF07A1E);
			y -= 20;
		}
	}
}
