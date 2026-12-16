package com.ysh061109.conductor;

import net.minecraftforge.common.ForgeConfigSpec;

/** 기관사 규칙. 서버에서는 서버의 설정 파일이 기준입니다. */
public final class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue RAIL_LENGTH, TRACKS_PER_TICK;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		RAIL_LENGTH = builder.comment("조종기 한 번에 깔리는 레일 길이(블록)").defineInRange("railLength", 48, 1, 256);
		TRACKS_PER_TICK = builder.comment("한 틱에 깔리는 레일 블록 수(많을수록 빨리 깔림)").defineInRange("tracksPerTick", 2, 1, 20);
		SPEC = builder.build();
	}

	private Config() {}
}
