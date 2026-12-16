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

	/**
	 * 한 틱 달립니다. Create는 속도를 스스로 올려 주지 않으므로, 조종석에서 하는 것처럼 목표 속도를 정하고
	 * 그쪽으로 가속(approachTargetSpeed)시켜야 열차가 움직입니다.
	 */
	public static void drive(Train train) {
		train.targetSpeed = train.maxSpeed();
		train.manualTick = true;
		train.approachTargetSpeed(1);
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
			drive(train);
			return false;
		});
	}
}
