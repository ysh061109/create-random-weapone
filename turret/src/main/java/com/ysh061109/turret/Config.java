package com.ysh061109.turret;

import net.minecraftforge.common.ForgeConfigSpec;

/** 포탑 규칙. 서버에서는 서버의 설정 파일이 기준입니다. */
public final class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.DoubleValue RANGE, GATLING_DAMAGE, ROCKET_DAMAGE, ROCKET_RADIUS;
	public static final ForgeConfigSpec.IntValue GATLING_COOLDOWN_TICKS, MLRS_COOLDOWN_TICKS, MAX_TURRETS;
	public static final ForgeConfigSpec.IntValue AMMO_PER_LOAD, MAX_AMMO;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		RANGE = builder.comment("포탑 사거리(블록)").defineInRange("range", 14.0, 2, 64);
		GATLING_DAMAGE = builder.comment("기관포 탄 한 발의 피해").defineInRange("gatlingDamage", 4.0, 0, 100);
		GATLING_COOLDOWN_TICKS = builder.comment("기관포 발사 간격(틱)").defineInRange("gatlingCooldownTicks", 4, 1, 400);
		ROCKET_DAMAGE = builder.comment("로켓탄 폭발의 최대 피해").defineInRange("rocketDamage", 12.0, 0, 200);
		ROCKET_RADIUS = builder.comment("로켓탄 폭발 반경(블록)").defineInRange("rocketRadius", 2.5, 0.5, 8);
		MLRS_COOLDOWN_TICKS = builder.comment("MLRS 발사 간격(틱)").defineInRange("mlrsCooldownTicks", 40, 1, 400);
		MAX_TURRETS = builder.comment("플레이어당 설치할 수 있는 최대 포탑 수(넘으면 가장 오래된 포탑부터 철거)")
			.defineInRange("maxTurrets", 6, 1, 64);
		AMMO_PER_LOAD = builder.comment("한 번 장전할 때 인벤토리에서 가져가는 탄 수").defineInRange("ammoPerLoad", 32, 1, 64);
		MAX_AMMO = builder.comment("포탑이 담을 수 있는 최대 탄 수").defineInRange("maxAmmo", 64, 1, 512);
		SPEC = builder.build();
	}

	private Config() {}
}
