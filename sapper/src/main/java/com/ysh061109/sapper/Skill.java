package com.ysh061109.sapper;

/** 지뢰 네 종류와 기폭. 손에 든 것이 고릅니다. 순서가 네트워크 번호입니다. */
public enum Skill {
	BETTY("create:mechanical_piston", 3, 9, 22), SAW("create:mechanical_saw", 2, 12, 5),
	SHRAPNEL("create:cogwheel", 3, 9, 18), BIND("create:encased_chain_drive", 2, 14, 8), DETONATE("create:analog_lever", 1, 3, 0);

	/** 손에 들어야 하는 아이템. */
	public final String held;
	/** 쌓아 둘 수 있는 개수, 하나가 다시 차는 시간(초), 기본 피해. */
	public final int defaultCharges, defaultRecharge, defaultDamage;

	Skill(String held, int charges, int recharge, int damage) {
		this.held = held;
		this.defaultCharges = charges;
		this.defaultRecharge = recharge;
		this.defaultDamage = damage;
	}

	public boolean isMine() {
		return this != DETONATE;
	}

	public String key() {
		return "sapper.skill." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
