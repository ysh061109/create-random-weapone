package com.ysh061109.randomweapon;

import java.util.List;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue INTERVAL_SECONDS;
	public static final ForgeConfigSpec.DoubleValue WRENCH_CHANCE;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED_AMMO;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED_ENCHANTS;
	public static final ForgeConfigSpec.BooleanValue FREE_SHOTS_PLACE_BLOCKS;
	public static final ForgeConfigSpec.IntValue SHOTS_PER_ROLL;
	public static final ForgeConfigSpec.IntValue MAGNET_RANGE;
	public static final ForgeConfigSpec.IntValue MAX_RESPINS;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		INTERVAL_SECONDS = builder.comment("Seconds from a prize to the next spin (stands still while spinning) / 다음 룰렛까지 시간(초, 도는 동안은 멈춤)")
			.defineInRange("rollIntervalSeconds", 30, 4, 3600);
		WRENCH_CHANCE = builder.comment("Chance of the Sharpness V wrench / 렌치가 나올 확률 (0~1)")
			.defineInRange("wrenchChance", 0.1, 0.0, 1.0);
		DISABLED_AMMO = builder.comment("Ammo that never comes up. Everything else the potato cannon can fire does.",
				"룰렛에서 뺄 탄 (예: \"minecraft:cake\")")
			.defineListAllowEmpty(List.of("disabledAmmo"), List::of, o -> o instanceof String);
		DISABLED_ENCHANTS = builder.comment("Enchantments the enchant chip never rolls / 인챈트 룰렛에서 뺄 인챈트")
			.defineListAllowEmpty(List.of("disabledEnchants"), List::of, o -> o instanceof String);
		FREE_SHOTS_PLACE_BLOCKS = builder.comment("Let free melon / pumpkin shots place blocks (infinite blocks!)",
				"룰렛으로 받은 수박·호박 블록 탄이 블록을 설치하게 할지 (켜면 블록이 무한 복제됨)")
			.define("freeShotsPlaceBlocks", false);
		SHOTS_PER_ROLL = builder.comment("Shots a roll loads into the cannon / 룰렛 한 번에 장전되는 탄 수")
			.defineInRange("shotsPerRoll", 30, 1, 999);
		MAGNET_RANGE = builder.comment("How far the ammo magnet reaches, in blocks / 탄약 회수 자석 범위(블록)")
			.defineInRange("magnetRange", 48, 4, 128);
		MAX_RESPINS = builder.comment("Most spins in a row that may miss before the three reels match (0: always match at once)",
				"세 칸이 안 맞아서 다시 돌리는 최대 횟수 (0이면 항상 바로 일치)")
			.defineInRange("maxRespins", 4, 0, 20);
		SPEC = builder.build();
	}
}
