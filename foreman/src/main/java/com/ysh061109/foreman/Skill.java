package com.ysh061109.foreman;

/** 스킬 다섯. 손에 든 것이 스킬을 고릅니다. 순서가 네트워크로 보내는 번호입니다. */
public enum Skill {
	GRIP(Tools.GRIP, 8, 3), PRESS(Tools.PRESS, 14, 10), BELT(Tools.BELT, 12, 0), WHEELS(Tools.WHEEL, 20, 4),
	EJECTOR(Tools.EJECTOR, 14, 2);

	/** 손에 들어야 하는 아이템. */
	public final String held;
	public final int defaultCooldown, defaultDamage;

	Skill(String held, int cooldown, int damage) {
		this.held = held;
		this.defaultCooldown = cooldown;
		this.defaultDamage = damage;
	}

	public String key() {
		return "foreman.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
