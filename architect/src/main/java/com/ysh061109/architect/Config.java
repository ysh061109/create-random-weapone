package com.ysh061109.architect;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public final class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue MAX_BLOCKS, COOLDOWN_SECONDS, CHOICE_TIMEOUT_SECONDS;
	public static final ForgeConfigSpec.IntValue HOLOGRAM_TICKS, ASSEMBLE_TICKS;
	public static final ForgeConfigSpec.DoubleValue BASE_DAMAGE, DAMAGE_PER_BLOCK, MAX_DAMAGE;
	public static final ForgeConfigSpec.DoubleValue SLAM_HEIGHT, ORBIT_RADIUS, ORBIT_SPEED, LAUNCH_SPEED;
	public static final ForgeConfigSpec.IntValue SLAM_RISE_TICKS, SLAM_HOLD_TICKS, SLAM_FALL_TICKS;
	public static final ForgeConfigSpec.IntValue ORBIT_TICKS, LAUNCH_RANGE, HIT_INTERVAL_TICKS;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		MAX_BLOCKS = builder.comment("A schematic bigger than this is trimmed before it is built / 설계도가 이보다 크면 잘라서 지음")
			.defineInRange("maxBlocks", 600, 16, 4000);
		COOLDOWN_SECONDS = builder.comment("Cooldown after a build finishes, seconds / 완성 후 쿨타임(초)")
			.defineInRange("cooldownSeconds", 25, 0, 3600);
		CHOICE_TIMEOUT_SECONDS = builder.comment("Picks launch for you if you wait this long to choose / 선택을 이만큼 미루면 자동으로 발사를 고름(초)")
			.defineInRange("choiceTimeoutSeconds", 8, 1, 120);
		HOLOGRAM_TICKS = builder.comment("How long the hologram hovers before it builds, in ticks / 짓기 전 홀로그램이 떠 있는 시간(틱)")
			.defineInRange("hologramTicks", 30, 0, 200);
		ASSEMBLE_TICKS = builder.comment("How long the rapid build takes, in ticks / 빠른 조립에 걸리는 시간(틱)")
			.defineInRange("assembleTicks", 40, 5, 400);
		BASE_DAMAGE = builder.comment("Damage by build size: base + per block, capped / 피해량: 기본값 + 블록당 추가, 최댓값으로 제한")
			.defineInRange("baseDamage", 4.0, 0, 100);
		DAMAGE_PER_BLOCK = builder.defineInRange("damagePerBlock", 0.05, 0, 10);
		MAX_DAMAGE = builder.defineInRange("maxDamage", 40.0, 1, 500);
		SLAM_HEIGHT = builder.comment("How high the structure rises before it slams down, blocks / 내려찍기 전 올라가는 높이(블록)")
			.defineInRange("slamHeight", 10.0, 2, 40);
		SLAM_RISE_TICKS = builder.comment("Ticks spent lifting up / 들어 올리는 시간(틱)")
			.defineInRange("slamRiseTicks", 24, 5, 200);
		SLAM_HOLD_TICKS = builder.comment("Ticks it hangs high before the drop / 떠 있다가 내려오기 전 시간(틱)")
			.defineInRange("slamHoldTicks", 8, 0, 100);
		SLAM_FALL_TICKS = builder.comment("Ticks the drop takes, accelerating / 떨어지는 시간(틱)")
			.defineInRange("slamFallTicks", 8, 3, 60);
		ORBIT_RADIUS = builder.comment("How far from you it circles, blocks / 주위를 도는 반지름(블록)")
			.defineInRange("orbitRadius", 5.0, 1, 30);
		ORBIT_SPEED = builder.comment("Orbit speed, radians per tick / 공전 속도(틱당 라디안)")
			.defineInRange("orbitSpeed", 0.12, 0.01, 1);
		ORBIT_TICKS = builder.defineInRange("orbitTicks", 100, 5, 1200);
		LAUNCH_SPEED = builder.comment("Launch speed, blocks per tick / 발사 속도(틱당 블록)")
			.defineInRange("launchSpeed", 1.0, 0.1, 4);
		LAUNCH_RANGE = builder.defineInRange("launchRange", 40, 2, 200);
		HIT_INTERVAL_TICKS = builder.comment("Minimum gap between hits on the same target while marching or circling, ticks / 전진·공전 중 같은 대상 재타격 최소 간격(틱)")
			.defineInRange("hitIntervalTicks", 10, 1, 200);
		SPEC = builder.build();
	}

	private Config() {}
}
