package com.ysh061109.stoker;

import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/stoker-pvp.toml. 기본값은 랜덤 무기 전쟁(PvP)에 맞춘 값입니다. */
public final class StokerConfig {
	public static final ForgeConfigSpec SPEC;

	public static final Map<Skill, ForgeConfigSpec.IntValue> COOLDOWN = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> DAMAGE = new EnumMap<>(Skill.class);
	public static final ForgeConfigSpec.IntValue BREATH_RANGE, THROW_RANGE, TURRET_SECONDS, TURRET_RANGE, SEETHE_SECONDS,
		SCORCH_SECONDS, CATCH_SECONDS, TURRET_HEALTH;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("재사용 대기시간(초) / Cooldowns in seconds").push("cooldown");
		for (Skill skill : Skill.values())
			COOLDOWN.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultCooldown, 0, 120));
		b.pop();
		b.comment("피해량(2 = 하트 1칸). 화염 방사는 0.25초마다, 화염구와 포탑은 한 발당 / Damage").push("damage");
		for (Skill skill : Skill.values())
			DAMAGE.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultDamage, 0, 200));
		b.pop();
		b.comment("거리와 시간 / Ranges").push("range");
		BREATH_RANGE = b.comment("화염 방사 거리(칸)").defineInRange("breathRange", 7, 3, 14);
		THROW_RANGE = b.comment("기계팔이 집을 수 있는 거리(칸)").defineInRange("throwRange", 14, 4, 24);
		TURRET_SECONDS = b.comment("버너 포탑 유지 시간(초)").defineInRange("turretSeconds", 10, 3, 30);
		TURRET_RANGE = b.comment("버너 포탑 사거리(칸)").defineInRange("turretRange", 14, 5, 24);
		SEETHE_SECONDS = b.comment("초가열 시간(초)").defineInRange("seetheSeconds", 10, 3, 30);
		SCORCH_SECONDS = b.comment("그을림(지속 화상) 시간(초)").defineInRange("scorchSeconds", 3, 0, 10);
		CATCH_SECONDS = b.comment("자동 요격 재충전(초), 0이면 끔. 초가열이면 1/3").defineInRange("catchSeconds", 6, 0, 30);
		TURRET_HEALTH = b.comment("버너 포탑의 체력").defineInRange("turretHealth", 16, 1, 100);
		b.pop();
		SPEC = b.build();
	}

	private StokerConfig() {}
}
