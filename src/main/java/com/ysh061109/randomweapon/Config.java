package com.ysh061109.randomweapon;

import java.util.List;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue INTERVAL_SECONDS;
	public static final ForgeConfigSpec.DoubleValue WRENCH_CHANCE;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AMMO;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		INTERVAL_SECONDS = builder.comment("Seconds between rolls / 룰렛 간격(초)")
			.defineInRange("intervalSeconds", 15, 4, 3600);
		WRENCH_CHANCE = builder.comment("Chance of the Sharpness V wrench / 렌치가 나올 확률 (0~1)")
			.defineInRange("wrenchChance", 0.1, 0.0, 1.0);
		AMMO = builder.comment("Ammo pool / 룰렛에 나오는 탄. Items of mods that are not installed are skipped.")
			.defineListAllowEmpty(List.of("ammo"), () -> List.of(
				"minecraft:potato", "minecraft:baked_potato", "minecraft:poisonous_potato",
				"minecraft:carrot", "minecraft:golden_carrot",
				"minecraft:apple", "minecraft:golden_apple", "minecraft:enchanted_golden_apple",
				"create:honeyed_apple", "create:chocolate_glazed_berries",
				"minecraft:sweet_berries", "minecraft:glow_berries", "minecraft:chorus_fruit",
				"minecraft:beetroot", "minecraft:melon_slice", "minecraft:glistering_melon_slice",
				"minecraft:pumpkin_pie", "minecraft:cake", "create:blaze_cake",
				"minecraft:cod", "minecraft:pufferfish",
				"farmersdelight:cabbage", "farmersdelight:tomato"
			), o -> o instanceof String);
		SPEC = builder.build();
	}
}
