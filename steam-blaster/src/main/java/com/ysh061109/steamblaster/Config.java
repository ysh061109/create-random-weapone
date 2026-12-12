package com.ysh061109.steamblaster;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue TIME_SECONDS, COOLDOWN_SECONDS, FAIL_COOLDOWN_SECONDS, HITS_TO_DISTURB;
	public static final ForgeConfigSpec.DoubleValue BASE_DAMAGE, DAMAGE_PER_LEVEL, BASE_RADIUS, RADIUS_PER_LEVEL,
		MAX_RADIUS;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		TIME_SECONDS = builder.comment("Seconds to build the engines / 엔진 건축 제한 시간(초)")
			.defineInRange("timeSeconds", 20, 4, 120);
		COOLDOWN_SECONDS = builder.comment("Cooldown after a blast, seconds / 폭파 후 쿨타임(초)")
			.defineInRange("cooldownSeconds", 25, 0, 3600);
		FAIL_COOLDOWN_SECONDS = builder.comment("Cooldown after a dud or cancel, seconds / 불발·취소 후 쿨타임(초)")
			.defineInRange("failCooldownSeconds", 8, 0, 3600);
		HITS_TO_DISTURB = builder.comment("Hits by other players that knock one engine off / 엔진이 떨어져 나가는 피격 횟수")
			.defineInRange("hitsToDisturb", 3, 1, 100);
		BASE_DAMAGE = builder.comment("Damage = base + perLevel x engine level (2 = one heart) / 피해 = 기본 + 레벨당 x 엔진 레벨")
			.defineInRange("baseDamage", 4.0, 0, 1000);
		DAMAGE_PER_LEVEL = builder.defineInRange("damagePerLevel", 1.5, 0, 1000);
		BASE_RADIUS = builder.comment("Blast radius in blocks = base + perLevel x level, up to the maximum / 폭파 범위(칸)")
			.defineInRange("baseRadius", 2.5, 0, 64);
		RADIUS_PER_LEVEL = builder.defineInRange("radiusPerLevel", 0.5, 0, 64);
		MAX_RADIUS = builder.defineInRange("maxRadius", 10.0, 1, 64);
		SPEC = builder.build();
	}
}
