package com.ysh061109.randomweapon;

import net.minecraft.resources.ResourceLocation;

/** How loud the slot machine celebrates a result. Does not change the odds. */
public enum Tier {
	COMMON(0xFFE8E8E8), RARE(0xFF55C8FF), EPIC(0xFFD070FF), LEGENDARY(0xFFFFC83D);

	public final int color;

	Tier(int color) {
		this.color = color;
	}

	public static Tier of(ResourceLocation id) {
		return switch (id.getPath()) {
			case "wrench", "enchanted_golden_apple" -> LEGENDARY;
			case "blaze_cake", "golden_apple", "golden_carrot" -> EPIC;
			case "pumpkin_pie", "cake", "chocolate_glazed_berries", "pufferfish", "chorus_fruit" -> RARE;
			default -> COMMON;
		};
	}
}
