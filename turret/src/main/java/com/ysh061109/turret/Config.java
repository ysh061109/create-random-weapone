package com.ysh061109.turret;

import net.minecraftforge.common.ForgeConfigSpec;

/** Turret rules. On a server, the server's file is the one that counts. */
public final class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.DoubleValue RANGE, ARROW_DAMAGE, FROST_DAMAGE;
	public static final ForgeConfigSpec.IntValue ARROW_COOLDOWN_TICKS, FROST_COOLDOWN_TICKS, MAX_TURRETS;
	public static final ForgeConfigSpec.IntValue AMMO_PER_LOAD, MAX_AMMO, FROST_SLOW_TICKS;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		RANGE = builder.comment("How far a turret can see and shoot, blocks / 포탑 사거리(블록)")
			.defineInRange("range", 12.0, 2, 64);
		ARROW_DAMAGE = builder.comment("Damage of one arrow / 화살 한 발의 피해")
			.defineInRange("arrowDamage", 3.0, 0, 100);
		FROST_DAMAGE = builder.comment("Damage of one frost shot / 서리 한 발의 피해")
			.defineInRange("frostDamage", 1.0, 0, 100);
		ARROW_COOLDOWN_TICKS = builder.comment("Ticks between arrow shots / 화살 포탑 발사 간격(틱)")
			.defineInRange("arrowCooldownTicks", 20, 1, 400);
		FROST_COOLDOWN_TICKS = builder.comment("Ticks between frost shots / 서리 포탑 발사 간격(틱)")
			.defineInRange("frostCooldownTicks", 30, 1, 400);
		FROST_SLOW_TICKS = builder.comment("How long a frost shot slows the target, ticks / 서리 둔화 지속 시간(틱)")
			.defineInRange("frostSlowTicks", 60, 1, 1200);
		MAX_TURRETS = builder.comment("Turrets one player can have standing; the oldest is removed when a new one goes up / 플레이어당 최대 포탑 수(넘으면 가장 오래된 것부터 철거)")
			.defineInRange("maxTurrets", 6, 1, 64);
		AMMO_PER_LOAD = builder.comment("Ammo taken from the inventory per load / 한 번 장전할 때 인벤토리에서 가져가는 탄 수")
			.defineInRange("ammoPerLoad", 32, 1, 64);
		MAX_AMMO = builder.comment("Most ammo a turret holds / 포탑이 담을 수 있는 최대 탄 수")
			.defineInRange("maxAmmo", 64, 1, 512);
		SPEC = builder.build();
	}

	private Config() {}
}
