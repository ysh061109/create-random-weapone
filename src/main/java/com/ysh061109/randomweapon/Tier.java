package com.ysh061109.randomweapon;

import java.util.Set;

import net.minecraft.resources.ResourceLocation;

/** How loud the slot machine celebrates a result. Does not change the odds. */
public enum Tier {
	COMMON(0xFFE8E8E8), RARE(0xFF55C8FF), EPIC(0xFFD070FF), LEGENDARY(0xFFFFC83D);

	public final int color;

	Tier(int color) {
		this.color = color;
	}

	/** Ammo that is bad to get: it helps whoever it hits, or hardly hurts them. */
	private static final Set<String> DUDS = Set.of("minecraft:golden_apple", "minecraft:enchanted_golden_apple",
		"minecraft:sugar", "minecraft:rabbit_foot", "minecraft:honeycomb", "minecraft:ghast_tear",
		"minecraft:magma_cream", "minecraft:cookie", "minecraft:bread", "minecraft:dried_kelp");

	/** The machine congratulates these as loudly as it can. */
	public static boolean isDud(ResourceLocation id) {
		return DUDS.contains(id.toString());
	}

	public static Tier of(ResourceLocation id) {
		if (isDud(id))
			return LEGENDARY;
		return switch (id.getPath()) {
			// the strongest: 8 damage or more, and the pufferfish's poison
			case "wrench", "blaze_cake", "golden_carrot", "pufferfish", "cake", "melon" -> LEGENDARY;
			case "pumpkin_pie", "cabbage", "honeyed_apple", "apple_pie", "chocolate_pie", "sweet_berry_cheesecake" -> EPIC;
			case "pumpkin", "chocolate_glazed_berries", "chorus_fruit", "suspicious_stew", "poisonous_potato" -> RARE;
			default -> COMMON;
		};
	}
}
