package com.ysh061109.conductor.rail;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.simibubi.create.content.trains.entity.Train;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;

/** 기차에 앉아 있는 동안 계속 전속력으로 전진시킵니다. 내리거나 접속이 끊기면 멈춥니다. */
public final class Driver {
	private static final Map<UUID, Train> DRIVING = new HashMap<>();

	private Driver() {}

	public static void add(UUID player, Train train) {
		DRIVING.put(player, train);
	}

	public static void remove(UUID player) {
		DRIVING.remove(player);
	}

	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || DRIVING.isEmpty())
			return;
		MinecraftServer server = event.getServer();
		DRIVING.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Train train = entry.getValue();
			if (player == null || !player.isPassenger()) {
				train.targetSpeed = 0.0;
				return true;
			}
			train.targetSpeed = train.maxSpeed();
			train.manualTick = true;
			return false;
		});
	}
}
