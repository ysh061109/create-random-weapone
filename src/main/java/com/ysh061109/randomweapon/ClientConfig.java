package com.ysh061109.randomweapon;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue FLASH;
	public static final ForgeConfigSpec.DoubleValue VOLUME;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		FLASH = builder.comment("Screen flash and shake on results / 당첨 때 화면 번쩍임과 흔들림")
			.define("screenFlash", true);
		VOLUME = builder.comment("Slot machine volume / 슬롯머신 효과음 크기 (0~1)")
			.defineInRange("slotVolume", 0.8, 0.0, 1.0);
		SPEC = builder.build();
	}
}
