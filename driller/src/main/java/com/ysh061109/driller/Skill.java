package com.ysh061109.driller;

/** 스킬 여섯. 손에 든 것과 웅크림이 스킬을 고릅니다. 순서가 네트워크로 보내는 번호입니다. */
public enum Skill {
	FLATTEN(Tools.DRILL, true, 14, 14), DASH(Tools.DRILL, false, 6, 10), WAVE(Tools.SAW, false, 7, 10),
	SPIN(Tools.SAW, true, 14, 3), FLOOR(Tools.WRENCH, false, 16, 3),
	/** 톱을 들고 원목·묘목을 우클릭. */
	FARM(Tools.SAW, false, 30, 4);

	/** 손에 들어야 하는 아이템. */
	public final String held;
	public final boolean sneak;
	public final int defaultCooldown, defaultDamage;

	Skill(String held, boolean sneak, int cooldown, int damage) {
		this.held = held;
		this.sneak = sneak;
		this.defaultCooldown = cooldown;
		this.defaultDamage = damage;
	}

	public String key() {
		return "driller.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
