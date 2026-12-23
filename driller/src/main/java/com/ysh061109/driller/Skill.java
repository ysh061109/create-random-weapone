package com.ysh061109.driller;

/** 메뉴의 스킬들. 순서가 네트워크로 보내는 번호입니다. */
public enum Skill {
	FLATTEN(true, 10), STAB(true, 5), BEARING(false, 8), FELL(false, 9), FLOOR(false, 12);

	/** true면 기계식 드릴, false면 기계식 톱이 있어야 합니다. */
	public final boolean drill;
	public final int defaultCooldown;

	Skill(boolean drill, int cooldown) {
		this.drill = drill;
		this.defaultCooldown = cooldown;
	}

	public String key() {
		return "driller.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
