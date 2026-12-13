package com.ysh061109.wrenchpuzzle;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS, FAIL_COOLDOWN_SECONDS, HITS_TO_DISTURB;
	public static final ForgeConfigSpec.BooleanValue DIFFICULTY_RAMP, SNAP_AND_WHEEL;
	public static final ForgeConfigSpec.IntValue TOLERANCE_SMALL, TOLERANCE_MEDIUM, TOLERANCE_LARGE;
	public static final ForgeConfigSpec.IntValue PUZZLE_MODE, WEIGHT_PIPES, WEIGHT_DEMOLISH, WEIGHT_SPEED, FLIGHT_SCALE_PERCENT;
	public static final ForgeConfigSpec.IntValue CHARGE_CAP, RELEASE_DELAY_TICKS;

	/** Which puzzle the skill brings up. */
	public enum Mode {
		RANDOM, PIPES, DEMOLISH, SPEED
	}

	public static Mode mode() {
		return Mode.values()[Math.max(0, Math.min(Mode.values().length - 1, PUZZLE_MODE.get()))];
	}

	public static void setMode(Mode mode) {
		PUZZLE_MODE.set(mode.ordinal());
	}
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
			.define("difficultyRamp", false);
		PUZZLE_MODE = builder.comment("0 = random, or always the same puzzle: 1 = pipes, 2 = demolish, 3 = speed / 0 랜덤, 1 파이프, 2 해체, 3 속도 고정")
			.defineInRange("puzzleMode", 0, 0, 3);
		WEIGHT_PIPES = builder.comment("Chance weights in RANDOM mode (0 = never) / 랜덤일 때 확률 가중치(0이면 안 나옴)")
			.defineInRange("weightPipes", 1, 0, 100);
		WEIGHT_DEMOLISH = builder.defineInRange("weightDemolish", 1, 0, 100);
		WEIGHT_SPEED = builder.defineInRange("weightSpeed", 1, 0, 100);
		FLIGHT_SCALE_PERCENT = builder.comment("Size of the flying contraption in percent / 날아가는 부품 크기(%)")
			.defineInRange("flightScalePercent", 100, 20, 300);
		SNAP_AND_WHEEL = builder.comment("Shift snaps to every 32 RPM and the wheel nudges by one on the speed panel / 속도 화면에서 Shift 단위 이동과 휠 조절 사용")
			.define("snapAndWheel", false);
		TOLERANCE_SMALL = builder.comment("How far off the RPM may be, by size (0 = exact) / 크기별 RPM 허용 오차(0이면 정확히)")
			.defineInRange("toleranceSmall", 0, 0, 64);
		TOLERANCE_MEDIUM = builder.defineInRange("toleranceMedium", 0, 0, 64);
		TOLERANCE_LARGE = builder.defineInRange("toleranceLarge", 0, 0, 64);
		CHARGE_CAP = builder.comment("How many solved puzzles can be banked at once (0 = unlimited) / 저장할 수 있는 최대 개수 (0이면 무제한)")
			.defineInRange("chargeCap", 0, 0, 999);
		RELEASE_DELAY_TICKS = builder.comment("Delay before a banked attack launches, in ticks (20 = 1 second), so it can be seen and dodged / 저장한 걸 방출할 때 터지기까지 지연(틱, 20틱 = 1초), 보고 피할 수 있게")
			.defineInRange("releaseDelayTicks", 15, 0, 200);
		SPEC = builder.build();
	}
}
