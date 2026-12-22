package com.ysh061109.driller;

import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 파일 config/driller-common.toml. 기본값은 랜덤 무기 전쟁(PvP)에 맞춘 값입니다. */
public final class DrillerConfig {
	public static final ForgeConfigSpec SPEC;

	public static final ForgeConfigSpec.IntValue STAB_COOLDOWN, BULLDOZE_COOLDOWN, SAW_COOLDOWN;
	public static final ForgeConfigSpec.IntValue STAB_DAMAGE, BULLDOZE_DAMAGE, SAW_DAMAGE, BULLDOZE_LENGTH, BULLDOZE_HARDNESS;
	public static final ForgeConfigSpec.BooleanValue BULLDOZE_BLOCKS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("재사용 대기시간(초) / Cooldowns in seconds").push("cooldown");
		STAB_COOLDOWN = b.comment("드릴 찌르기 대기시간(초) / Drill stab cooldown").defineInRange("stabSeconds", 5, 0, 120);
		BULLDOZE_COOLDOWN = b.comment("드릴 불도저 대기시간(초) / Bulldozer cooldown").defineInRange("bulldozeSeconds", 10, 0, 120);
		SAW_COOLDOWN = b.comment("회전 톱날 대기시간(초) / Saw spin cooldown").defineInRange("sawSeconds", 8, 0, 120);
		b.pop();
		b.comment("피해량 / Damage (1 = 반 칸 heart half)").push("damage");
		STAB_DAMAGE = b.comment("드릴 찌르기: 전체 피해 / total damage of the stab").defineInRange("stab", 14, 0, 200);
		BULLDOZE_DAMAGE = b.comment("드릴 불도저: 길에 있던 대상이 한 번 입는 피해 / damage to each target in the way").defineInRange("bulldoze", 8, 0, 200);
		SAW_DAMAGE = b.comment("회전 톱날: 한 번 벨 때 피해 / damage per cut").defineInRange("saw", 3, 0, 200);
		b.pop();
		b.comment("불도저 / Bulldozer").push("bulldozer");
		BULLDOZE_LENGTH = b.comment("밀고 가는 거리(칸) / distance in blocks").defineInRange("length", 12, 1, 48);
		BULLDOZE_BLOCKS = b.comment("블록을 부술지 / whether it breaks blocks").define("breakBlocks", true);
		BULLDOZE_HARDNESS = b.comment("이 경도를 넘는 블록은 부수지 않음 / blocks harder than this stay").defineInRange("maxHardness", 5, 0, 100);
		b.pop();
		SPEC = b.build();
	}

	private DrillerConfig() {}
}
