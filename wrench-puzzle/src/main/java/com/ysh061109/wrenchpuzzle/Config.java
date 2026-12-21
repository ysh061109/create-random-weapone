package com.ysh061109.wrenchpuzzle;

import net.minecraftforge.common.ForgeConfigSpec;

/** Game rules. On a server, the server's file is the one that counts. */
public class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS, FAIL_COOLDOWN_SECONDS, HITS_TO_DISTURB;
	public static final ForgeConfigSpec.BooleanValue DIFFICULTY_RAMP, SNAP_AND_WHEEL;
	public static final ForgeConfigSpec.IntValue TOLERANCE_SMALL, TOLERANCE_MEDIUM, TOLERANCE_LARGE;
	public static final ForgeConfigSpec.IntValue PUZZLE_MODE, WEIGHT_PIPES, WEIGHT_DEMOLISH, WEIGHT_SPEED, FLIGHT_SCALE_PERCENT;
	public static final ForgeConfigSpec.IntValue CHARGE_CAP;
	public static final ForgeConfigSpec.IntValue TOOL_COOLDOWN_SECONDS, DRILL_DAMAGE, SAW_DAMAGE, BULLDOZE_DAMAGE, BULLDOZE_LENGTH,
		BULLDOZE_HARDNESS;
	public static final ForgeConfigSpec.BooleanValue BULLDOZE_BLOCKS;
	public static final ForgeConfigSpec.IntValue STUN_TICKS, ARMOR_BREAK, ARMOR_SECONDS, ARMOR_KNOCKBACK, SPEED_MAX_PERCENT,
		SPEED_SECONDS, STREAK_BONUS_PERCENT, STREAK_BONUS_MAX, HOMING_PERCENT;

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
			.defineInRange("cooldownSeconds", 0, 0, 3600);
		FAIL_COOLDOWN_SECONDS = builder.comment("Cooldown after a failed puzzle, seconds / 실패 후 쿨타임(초)")
			.defineInRange("failCooldownSeconds", 0, 0, 3600);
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
		STUN_TICKS = builder.comment("Stun time of the power puzzle, ticks (20 = 1 s) / 동력 잇기 기절 시간(틱)")
			.defineInRange("stunTicks", 30, 0, 200);
		ARMOR_BREAK = builder.comment("Armor points removed by the demolition hit / 기계 해체 적중 시 깎는 방어력")
			.defineInRange("armorBreak", 12, 0, 30);
		ARMOR_SECONDS = builder.comment("How long the armor stays broken, seconds / 방어력 감소 지속(초)")
			.defineInRange("armorSeconds", 8, 0, 60);
		ARMOR_KNOCKBACK = builder.comment("Extra knockback of the demolition hit, in tenths / 기계 해체 추가 넉백(1/10 단위)")
			.defineInRange("armorKnockback", 16, 0, 60);
		SPEED_MAX_PERCENT = builder.comment("Speed change at 256 RPM, percent; lower RPM scales down / 256 RPM일 때 이동 속도 변화(%)")
			.defineInRange("speedMaxPercent", 60, 0, 95);
		SPEED_SECONDS = builder.comment("How long the speed change lasts, seconds / 속도 변화 지속(초)")
			.defineInRange("speedSeconds", 8, 0, 60);
		STREAK_BONUS_PERCENT = builder.comment("Damage bonus per win in a row, percent / 연속 성공 1회당 피해 보너스(%)")
			.defineInRange("streakBonusPercent", 4, 0, 50);
		STREAK_BONUS_MAX = builder.comment("Highest streak damage bonus, percent / 연속 성공 피해 보너스 최대(%)")
			.defineInRange("streakBonusMax", 20, 0, 200);
		HOMING_PERCENT = builder.comment("How hard the flying contraption turns toward a target each tick, percent (0 = off) / 날아가는 장치의 유도 세기(%, 0이면 끔)")
			.defineInRange("homingPercent", 9, 0, 30);
		TOOL_COOLDOWN_SECONDS = builder.comment("Cooldown of the drill and saw skills, seconds / 드릴·톱 스킬 쿨타임(초)")
			.defineInRange("toolCooldownSeconds", 6, 0, 600);
		DRILL_DAMAGE = builder.comment("Total damage of the drill thrust if everything lands (2 = one heart) / 드릴 찌르기 총 피해")
			.defineInRange("drillDamage", 14, 0, 200);
		SAW_DAMAGE = builder.comment("Damage of every saw hit (2 = one heart) / 톱날 한 번당 피해")
			.defineInRange("sawDamage", 3, 0, 100);
		BULLDOZE_DAMAGE = builder.comment("Damage of the drill bulldozer to each thing it runs over / 드릴 불도저 피해")
			.defineInRange("bulldozeDamage", 8, 0, 200);
		BULLDOZE_LENGTH = builder.comment("How many blocks the drill bulldozer rolls forward / 드릴 불도저가 나아가는 칸 수")
			.defineInRange("bulldozeLength", 12, 1, 48);
		BULLDOZE_BLOCKS = builder.comment("Whether the drill bulldozer breaks blocks (no drops) / 드릴 불도저가 블록을 부술지 여부(드롭 없음)")
			.define("bulldozeBlocks", true);
		BULLDOZE_HARDNESS = builder.comment("Hardest block the bulldozer breaks: stone is 1.5, obsidian 50 / 불도저가 부수는 블록의 최대 경도(돌 1.5, 흑요석 50)")
			.defineInRange("bulldozeHardness", 5, 0, 100);
		SPEC = builder.build();
	}
}
