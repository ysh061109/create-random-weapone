package com.ysh061109.stoker.client;

import com.ysh061109.stoker.Ghost;
import com.ysh061109.stoker.Skill;
import com.ysh061109.stoker.StokerConfig;
import com.ysh061109.stoker.Tools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * 핫바 오른쪽: 손에 든 것의 스킬(웅크리면 바뀜)과 대기시간, 초가열 남은 시간. 창이 아니라 조작을 막지 않습니다.
 */
public final class Hud {
	private static final long[] END = new long[Skill.values().length + 2];

	private Hud() {}

	public static void timer(int index, int ticks) {
		var level = Minecraft.getInstance().level;
		if (level != null && index >= 0 && index < END.length)
			END[index] = level.getGameTime() + ticks;
	}

	static void render(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || !Tools.isStoker(mc.player))
			return;
		long now = mc.level.getGameTime();
		int x = width / 2 + 98, y = height - 20;
		long seethe = END[Skill.values().length] - now;
		for (Skill skill : Skill.values()) {
			if (!Tools.ready(mc.player, skill))
				continue;
			boolean selected = skill.sneak == mc.player.isShiftKeyDown();
			long left = END[skill.ordinal()] - now;
			g.fill(x, y, x + 128, y + 18, selected ? 0xB0241410 : 0x70101014);
			g.renderItem(Ghost.item(skill.held), x + 1, y + 1);
			Component name = skill.sneak ? Component.translatable("stoker.hud.sneak", Component.translatable(skill.key()))
				: Component.translatable("stoker.hud.use", Component.translatable(skill.key()));
			g.drawString(mc.font, name, x + 20, y + 1, selected ? 0xFFF2E6C9 : 0xFF9A948A);
			Component state = left > 0 ? Component.translatable("stoker.hud.wait", (left + 19) / 20)
				: Component.translatable("stoker.hud.ready");
			g.drawString(mc.font, state, x + 20, y + 10, left > 0 ? 0xFFFF6B5A : 0xFF7BE07B);
			y -= 20;
		}
		// 요격: 왼팔이 다음 화살을 막을 수 있는지
		long catching = END[Skill.values().length + 1] - now;
		g.fill(x, y + 6, x + 128, y + 18, 0x90101014);
		g.drawString(mc.font, catching > 0 ? Component.translatable("stoker.hud.catch_wait", (catching + 19) / 20)
			: Component.translatable("stoker.hud.catch_ready"), x + 4, y + 8, catching > 0 ? 0xFF9A948A : 0xFF7BE07B);
		y -= 14;
		if (seethe > 0) {
			int full = Math.max(1, StokerConfig.SEETHE_SECONDS.get() * 20);
			g.fill(x, y + 6, x + 128, y + 18, 0xB0101828);
			g.fill(x, y + 6, x + (int) (128 * Math.min(1, seethe / (double) full)), y + 18, 0xD01E62E0);
			g.drawString(mc.font, Component.translatable("stoker.hud.seething", (seethe + 19) / 20), x + 4, y + 8, 0xFFE8F8FF);
		}
	}
}
