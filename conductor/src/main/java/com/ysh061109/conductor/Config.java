package com.ysh061109.conductor;

import net.minecraftforge.common.ForgeConfigSpec;

/** 기관사 규칙. 서버에서는 서버의 설정 파일이 기준입니다. */
public final class Config {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue RAIL_LENGTH, TRACKS_PER_TICK, LOOKAHEAD, LIFETIME_SECONDS;
	public static final ForgeConfigSpec.EnumValue<RailMode> RAIL_MODE;
	public static final ForgeConfigSpec.BooleanValue AUTO_RUN, CHASE;

	/** 레일을 까는 방식. */
	public enum RailMode {
		/** 달리는 동안 열차 앞으로 레일이 계속 쫘라락 깔립니다. */
		AHEAD,
		/** 먼저 앞쪽 레일을 다 깔고(깔리는 모습이 보입니다) 그다음에 달립니다. */
		PRELAID
	}

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		RAIL_MODE = builder.comment("레일 까는 방식. AHEAD: 달리면서 앞에 계속 깔림 / PRELAID: 미리 다 깔고 달림")
			.defineEnum("railMode", RailMode.AHEAD);
		RAIL_LENGTH = builder.comment("PRELAID일 때 한 번에 깔리는 레일 길이(블록)").defineInRange("railLength", 48, 1, 256);
		LOOKAHEAD = builder.comment("AHEAD일 때 열차 앞으로 항상 깔아 두는 레일 길이(블록)").defineInRange("lookahead", 40, 16, 128);
		TRACKS_PER_TICK = builder.comment("한 틱에 깔리는 레일 블록 수(많을수록 빨리 깔림)").defineInRange("tracksPerTick", 6, 1, 20);
		LIFETIME_SECONDS = builder.comment("탑승한 뒤 이 시간(초)이 지나면 기차가 폭발하며 사라집니다. 0이면 사라지지 않습니다.")
			.defineInRange("lifetimeSeconds", 40, 0, 3600);
		AUTO_RUN = builder.comment("true면 탑승하자마자 자동으로 달립니다. false면 Create 조종 화면에서 앞으로 키(W)를 눌러 달립니다.")
			.define("autoRun", false);
		CHASE = builder.comment("true면 가까운 다른 플레이어나 주민을 향해 레일이 깔립니다. 그 사람이 있는 곳까지 쫘라락 깔리며 기차가 쫓아갑니다.")
			.define("chase", true);
		SPEC = builder.build();
	}

	private Config() {}
}
