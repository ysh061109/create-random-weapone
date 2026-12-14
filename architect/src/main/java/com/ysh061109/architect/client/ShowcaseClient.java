package com.ysh061109.architect.client;

import java.util.HashMap;
import java.util.Map;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.net.ShowcasePacket;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client state for every blueprint currently shown above a player's head, including other players'. */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class ShowcaseClient {
	/** Client ticks for a sheet to roll out, and for a closing sheet to roll back up. */
	static final int UNROLL_TICKS = 14, CLOSE_TICKS = 10;

	static final class Show {
		int phase = ShowcasePacket.PREVIEW;
		String name = "";
		int choice = -1;
		float openedAt;
		float flashAt = -100f;
		float closedAt = -1f;
	}

	private static final Map<Integer, Show> SHOWS = new HashMap<>();
	private static float age;

	private ShowcaseClient() {}

	static Map<Integer, Show> shows() {
		return SHOWS;
	}

	static float age() {
		return age;
	}

	public static void accept(ShowcasePacket packet) {
		Show show = SHOWS.get(packet.entityId());
		if (packet.phase() == ShowcasePacket.CLOSED) {
			if (show != null && show.closedAt < 0)
				show.closedAt = age;
			return;
		}
		if (show == null || show.closedAt >= 0) {
			show = new Show();
			show.openedAt = age;
			SHOWS.put(packet.entityId(), show);
		}
		if (!show.name.equals(packet.name()))
			show.flashAt = age;
		show.phase = packet.phase();
		show.name = packet.name();
		show.choice = packet.choice();
	}

	@SubscribeEvent
	public static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		age++;
		if (Minecraft.getInstance().level == null)
			SHOWS.clear();
		SHOWS.values().removeIf(s -> s.closedAt >= 0 && age - s.closedAt > CLOSE_TICKS);
	}
}
