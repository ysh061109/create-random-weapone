package com.ysh061109.sapper;

import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/sapper-pvp.toml. 기본값은 모드 무기·갑옷끼리 싸우는 랜덤 무기 전쟁에 맞춘 값입니다. */
public final class SapperConfig {
	public static final ForgeConfigSpec SPEC;

	public static final Map<Skill, ForgeConfigSpec.IntValue> CHARGES = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> RECHARGE = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> DAMAGE = new EnumMap<>(Skill.class);
	public static final ForgeConfigSpec.IntValue MAX_MINES, LIFE_SECONDS, THROW_RANGE, BIND_SECONDS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("쌓아 둘 수 있는 개수 / Charges").push("charges");
		for (Skill skill : Skill.values())
			CHARGES.put(skill, b.defineInRange(name(skill), skill.defaultCharges, 1, 16));
		b.pop();
		b.comment("하나가 다시 차는 시간(초) / Recharge seconds").push("recharge");
		for (Skill skill : Skill.values())
			RECHARGE.put(skill, b.defineInRange(name(skill), skill.defaultRecharge, 0, 120));
		b.pop();
		b.comment("피해량(2 = 하트 1칸). 톱날은 한 번 벨 때 / Damage").push("damage");
		for (Skill skill : Skill.values())
			DAMAGE.put(skill, b.defineInRange(name(skill), skill.defaultDamage, 0, 200));
		b.pop();
		b.comment("지뢰밭 / Field").push("field");
		MAX_MINES = b.comment("한 사람이 깔아 둘 수 있는 지뢰 수(넘으면 가장 오래된 것이 사라짐)").defineInRange("maxMines", 8, 1, 32);
		LIFE_SECONDS = b.comment("지뢰가 남아 있는 시간(초)").defineInRange("lifeSeconds", 120, 10, 600);
		THROW_RANGE = b.comment("지뢰를 던질 수 있는 거리(칸)").defineInRange("throwRange", 20, 4, 40);
		BIND_SECONDS = b.comment("속박 시간(초)").defineInRange("bindSeconds", 3, 1, 10);
		b.pop();
		SPEC = b.build();
	}

	private static String name(Skill skill) {
		return skill.name().toLowerCase(java.util.Locale.ROOT);
	}

	private SapperConfig() {}
}
