package com.ysh061109.foreman;

import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/foreman-pvp.toml. 기본값은 랜덤 무기 전쟁(PvP)에 맞춘 값입니다. */
public final class ForemanConfig {
	public static final ForgeConfigSpec SPEC;

	public static final Map<Skill, ForgeConfigSpec.IntValue> COOLDOWN = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> DAMAGE = new EnumMap<>(Skill.class);
	public static final ForgeConfigSpec.IntValue GRIP_RANGE, PRESS_STUN, BELT_LENGTH, BELT_SECONDS, BELT_RPM, WHEEL_SECONDS,
		SQUASH_BONUS, EJECTOR_SECONDS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("재사용 대기시간(초) / Cooldowns in seconds").push("cooldown");
		for (Skill skill : Skill.values())
			COOLDOWN.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultCooldown, 0, 120));
		b.pop();
		b.comment("피해량(2 = 하트 1칸). 분쇄 휠은 한 번 갈 때 피해 / Damage").push("damage");
		for (Skill skill : Skill.values())
			DAMAGE.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultDamage, 0, 200));
		b.pop();
		b.comment("PvP").push("pvp");
		PRESS_STUN = b.comment("압착기에 맞은 적이 납작해지는 시간(초) / squash seconds").defineInRange("squashSeconds", 2, 0, 10);
		SQUASH_BONUS = b.comment("납작한 적을 분쇄 휠이 갈 때 추가 피해 / wheel bonus on squashed targets").defineInRange("squashBonus", 2, 0, 20);
		b.pop();
		b.comment("거리와 시간 / Ranges").push("range");
		GRIP_RANGE = b.defineInRange("gripRange", 13, 4, 13);
		BELT_LENGTH = b.defineInRange("beltLength", 10, 3, 20);
		BELT_SECONDS = b.defineInRange("beltSeconds", 6, 2, 20);
		BELT_RPM = b.comment("벨트 회전 속도(RPM). Create처럼 1틱에 RPM/480칸 / belt speed").defineInRange("beltRpm", 160, 16, 256);
		WHEEL_SECONDS = b.defineInRange("wheelSeconds", 3, 1, 10);
		EJECTOR_SECONDS = b.defineInRange("ejectorSeconds", 8, 2, 30);
		b.pop();
		SPEC = b.build();
	}

	private ForemanConfig() {}
}
