package com.ysh061109.flare;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import com.ysh061109.flare.effect.Marks;
import com.ysh061109.flare.effect.Zones;

/** 표식과 조명 지대는 서버에서 매 틱 갱신합니다. */
public final class Tick {
	private Tick() {}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase == TickEvent.Phase.END) {
			Marks.tick();
			Zones.tick();
		}
	}
}
