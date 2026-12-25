package com.ysh061109.stoker;

/** 스킬 여섯. 손에 든 것과 웅크림이 스킬을 고릅니다. 순서가 네트워크로 보내는 번호입니다. */
public enum Skill {
	VOLLEY(Tools.BURNER, false, 6, 4), BREATH(Tools.BURNER, true, 14, 2), THROW(Tools.ARM, false, 12, 8),
	TURRET(Tools.ARM, true, 30, 3), CAKE(Tools.CAKE, false, 35, 0), LEAP(Tools.CAKE, true, 10, 3);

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
		return "stoker.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
