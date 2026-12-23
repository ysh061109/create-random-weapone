package com.ysh061109.plumber;

/** 스킬 다섯. 손에 든 것과 웅크림이 스킬을 고릅니다. 순서가 네트워크로 보내는 번호입니다. */
public enum Skill {
	HOSE(Tools.PUMP, false, 7, 2), LEAP(Tools.PUMP, true, 8, 0), LAVA(Tools.PIPE, false, 10, 3),
	TURRET(Tools.BURNER, false, 22, 3), TANK(Tools.TANK, false, 12, 9);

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
		return "plumber.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
