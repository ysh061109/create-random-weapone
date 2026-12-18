package com.ysh061109.architect.client;

import java.util.HashMap;
import java.util.Map;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.net.ShowcasePacket;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client state for every blueprint currently shown above a player's head, including other players'. */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class ShowcaseClient {
	/** Client ticks for a sheet to roll out, and for a closing sheet to roll back up. */
	static final int UNROLL_TICKS = 14, CLOSE_TICKS = 10;
	/**
	 * The sheet's sway is a damped pendulum: a spring toward rest (OMEGA2 per tick squared, about a 1.5 second swing),
	 * friction (DAMPING), a push from the player's sideways acceleration (GAIN), and a little kick when it lands.
	 */
	static final double OMEGA2 = 0.044, DAMPING = 0.08, GAIN = 0.3, SWAY_LIMIT = 0.3, LANDING_KICK = 0.04;

	static final class Show {
		int phase = ShowcasePacket.PREVIEW;
		String name = "";
		int choice = -1;
		float openedAt;
		float flashAt = -100f;
		float closedAt = -1f;
		/** How far the hem has swung sideways, in blocks, and how fast it is moving, in blocks per tick. */
		double sway, swayVel;
		Vec3 lastVel; // the player's velocity last tick, so the acceleration can be worked out
		boolean landed;

		/** One tick of the pendulum, driven by the player's acceleration to their right. */
		void step(LivingEntity living, float now) {
			Vec3 vel = living.getDeltaMovement();
			Vec3 prev = lastVel;
			lastVel = vel;
			if (prev == null)
				return;
			double yaw = Math.toRadians(living.getYRot());
			Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)); // the player's right-hand side, flat
			double lateral = vel.subtract(prev).dot(right);
			swayVel += -OMEGA2 * sway - DAMPING * swayVel - GAIN * lateral;
			sway = Math.max(-SWAY_LIMIT, Math.min(SWAY_LIMIT, sway + swayVel));
			if (!landed && now - openedAt >= UNROLL_TICKS) {
				landed = true; // the sheet has dropped onto its rod: the hem bounces once
				swayVel += LANDING_KICK;
			}
		}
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
		var level = Minecraft.getInstance().level;
		if (level == null)
			SHOWS.clear();
		else
			for (var entry : SHOWS.entrySet()) {
				Show show = entry.getValue();
				var entity = level.getEntity(entry.getKey());
				if (entity instanceof LivingEntity living)
					show.step(living, age);
				if (show.closedAt >= 0)
					continue;
				// 주인이 죽었거나, 사라졌거나, 다른 곳으로 가버렸는데 닫힘 신호를 못 받았을 때도 청사진을 접습니다
				boolean gone = entity == null ? age - show.openedAt > 20 : entity.isRemoved() || !entity.isAlive();
				var mc = Minecraft.getInstance();
				boolean pickerClosed = mc.player != null && entry.getKey() == mc.player.getId() && show.phase == ShowcasePacket.PREVIEW
					&& !(mc.screen instanceof BlueprintScreen) && age - show.openedAt > 10;
				if (gone || pickerClosed)
					show.closedAt = age;
			}
		SHOWS.values().removeIf(s -> s.closedAt >= 0 && age - s.closedAt > CLOSE_TICKS);
	}
}
