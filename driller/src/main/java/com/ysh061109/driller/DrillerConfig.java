package com.ysh061109.driller;

import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/driller-common.toml. 기본값은 랜덤 무기 전쟁(PvP)에 맞춘 값입니다. */
public final class DrillerConfig {
	public static final ForgeConfigSpec SPEC;

	public static final Map<Skill, ForgeConfigSpec.IntValue> COOLDOWN = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> DAMAGE = new EnumMap<>(Skill.class);
	public static final ForgeConfigSpec.IntValue FLATTEN_LENGTH, FELL_LENGTH, MAX_HARDNESS;
	public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("재사용 대기시간(초) / Cooldowns in seconds").push("cooldown");
		for (Skill skill : Skill.values())
			COOLDOWN.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultCooldown, 0, 120));
		b.pop();
		b.comment("피해량(2 = 하트 1칸). 찌르기는 전체 피해, 톱은 한 번 벨 때 피해 / Damage").push("damage");
		int[] damage = {8, 14, 3, 8, 3};
		for (Skill skill : Skill.values())
			DAMAGE.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), damage[skill.ordinal()], 0, 200));
		b.pop();
		b.comment("블록 / Blocks").push("blocks");
		FLATTEN_LENGTH = b.comment("피스톤이 뻗는 길이(칸) / piston travel").defineInRange("flattenLength", 12, 1, 32);
		FELL_LENGTH = b.comment("벌목 톱이 나아가는 거리(칸) / felling distance").defineInRange("fellLength", 10, 1, 32);
		BREAK_BLOCKS = b.comment("블록을 부술지(드롭 없음) / whether skills break blocks, without drops").define("breakBlocks", true);
		MAX_HARDNESS = b.comment("이 경도를 넘는 블록은 부수지 않음(돌 1.5, 흑요석 50) / blocks harder than this stay").defineInRange("maxHardness", 5, 0, 100);
		b.pop();
		SPEC = b.build();
	}

	private DrillerConfig() {}
}
