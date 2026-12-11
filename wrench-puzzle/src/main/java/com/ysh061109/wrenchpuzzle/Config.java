package com.ysh061109.wrenchpuzzle;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS, FAIL_COOLDOWN_SECONDS, HITS_TO_DISTURB;
	public static final ForgeConfigSpec.BooleanValue DIFFICULTY_RAMP;
	public static final ForgeConfigSpec.DoubleValue DAMAGE_SMALL, DAMAGE_MEDIUM, DAMAGE_LARGE;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		COOLDOWN_SECONDS = builder.comment("Cooldown after an attack, seconds / 공격 후 쿨타임(초)")
			.defineInRange("cooldownSeconds", 20, 0, 3600);
		FAIL_COOLDOWN_SECONDS = builder.comment("Cooldown after a failed puzzle, seconds / 실패 후 쿨타임(초)")
			.defineInRange("failCooldownSeconds", 8, 0, 3600);
		HITS_TO_DISTURB = builder.comment("Hits by other players that mess up the puzzle / 퍼즐이 흐트러지는 피격 횟수")
			.defineInRange("hitsToDisturb", 3, 1, 100);
		DAMAGE_SMALL = builder.comment("Damage by puzzle size (2 = one heart) / 크기별 피해량")
			.defineInRange("damageSmall", 8.0, 0, 1000);
		DAMAGE_MEDIUM = builder.defineInRange("damageMedium", 14.0, 0, 1000);
		DAMAGE_LARGE = builder.defineInRange("damageLarge", 20.0, 0, 1000);
		DIFFICULTY_RAMP = builder.comment("Each two wins in a row raise the next puzzle by one size / 연속 2번 성공마다 다음 퍼즐 크기 한 단계 상승")
			.define("difficultyRamp", true);
		SPEC = builder.build();
	}
}
