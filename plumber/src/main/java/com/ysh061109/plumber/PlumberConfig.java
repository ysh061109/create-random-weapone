package com.ysh061109.plumber;

import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/plumber-pvp.toml. 기본값은 랜덤 무기 전쟁(PvP)에 맞춘 값입니다. */
public final class PlumberConfig {
	public static final ForgeConfigSpec SPEC;

	public static final Map<Skill, ForgeConfigSpec.IntValue> COOLDOWN = new EnumMap<>(Skill.class);
	public static final Map<Skill, ForgeConfigSpec.IntValue> DAMAGE = new EnumMap<>(Skill.class);
	public static final ForgeConfigSpec.IntValue STEAM_BONUS, BURN_SECONDS, HOSE_RANGE, LAVA_RANGE, TURRET_SECONDS, HOSE_TICKS, LAVA_TICKS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("재사용 대기시간(초) / Cooldowns in seconds").push("cooldown");
		for (Skill skill : Skill.values())
			COOLDOWN.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultCooldown, 0, 120));
		b.pop();
		b.comment("피해량(2 = 하트 1칸). 물대포·용암·포탑은 한 번 맞을 때 피해 / Damage").push("damage");
		for (Skill skill : Skill.values())
			DAMAGE.put(skill, b.defineInRange(skill.name().toLowerCase(java.util.Locale.ROOT), skill.defaultDamage, 0, 200));
		b.pop();
		b.comment("PvP").push("pvp");
		STEAM_BONUS = b.comment("물에 젖은 적에게 불이 닿으면 증기 폭발 추가 피해 / bonus when fire hits a soaked target").defineInRange("steamBonus", 6, 0, 40);
		BURN_SECONDS = b.comment("화상 지속(초, 1초마다 피해 1) / burn duration").defineInRange("burnSeconds", 3, 0, 10);
		b.pop();
		b.comment("거리와 시간 / Ranges").push("range");
		HOSE_RANGE = b.defineInRange("hoseRange", 14, 4, 24);
		LAVA_RANGE = b.defineInRange("lavaRange", 8, 3, 16);
		TURRET_SECONDS = b.defineInRange("turretSeconds", 8, 2, 20);
		HOSE_TICKS = b.comment("분사 시간(틱, 20 = 1초) / spray time in ticks").defineInRange("hoseTicks", 30, 10, 100);
		LAVA_TICKS = b.defineInRange("lavaTicks", 40, 10, 100);
		b.pop();
		SPEC = b.build();
	}

	private PlumberConfig() {}
}
