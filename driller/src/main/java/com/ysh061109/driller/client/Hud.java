package com.ysh061109.driller.client;

import com.ysh061109.driller.Ghost;
import com.ysh061109.driller.Skill;
import com.ysh061109.driller.Tools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 핫바 오른쪽: 지금 손에 든 것으로 쓸 수 있는 스킬과 남은 대기시간. 창이 아니라 조작을 막지 않습니다. */
public final class Hud {
	private static final long[] END = new long[Skill.values().length];

	private Hud() {}

	public static void cooldown(int skill, int ticks) {
		var level = Minecraft.getInstance().level;
		if (level != null && skill >= 0 && skill < END.length)
			END[skill] = level.getGameTime() + ticks;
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
			Component name = Component.translatable(skill == Skill.FARM ? "driller.hud.tree" : skill.sneak ? "driller.hud.sneak" : "driller.hud.use",
				Component.translatable(skill.key()));
			g.drawString(mc.font, name, x + 20, y + 1, 0xFFF2E6C9);
			Component state = left > 0 ? Component.translatable("driller.hud.wait", (left + 19) / 20)
				: Component.translatable("driller.hud.ready");
			g.drawString(mc.font, state, x + 20, y + 10, left > 0 ? 0xFFFF6B5A : 0xFF7BE07B);
			y -= 20;
		}
	}
}
