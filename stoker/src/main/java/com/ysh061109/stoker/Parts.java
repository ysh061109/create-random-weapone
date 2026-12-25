package com.ysh061109.stoker;

/** 가상 장치에 쓰는 아이템 모델 이름. 모델은 Create의 부품 모델을 그대로 가리킵니다(models/make_assets.py). */
public final class Parts {
	public static final String[] ALL = {"arm_stand", "arm_cog", "arm_base", "arm_lower", "arm_upper", "arm_claw", "arm_grip_upper",
		"arm_grip_lower", "burner_cage", "head_idle", "head_active", "head_super", "goggles", "rods_small", "rods_large",
		"super_rods_small", "super_rods_large", "fireball", "blue_fireball"};

	private Parts() {}

	public static String id(String name) {
		return StokerMod.ID + ":" + name;
	}
}
