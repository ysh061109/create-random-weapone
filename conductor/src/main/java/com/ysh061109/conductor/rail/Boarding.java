package com.ysh061109.conductor.rail;

import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** 내 기차에 올라타고, 내릴 때 멈춥니다. 기차는 Create의 열차 목록에서 찾습니다. */
public final class Boarding {
	/** 기차를 찾을 최대 거리(블록). 이 안에 있는 기차만 탑니다. */
	private static final double RANGE = 64.0;

	private Boarding() {}

	/** 내 기차가 있으면 가장 가까운 객차의 첫 좌석에 앉히고 전진(throttle 1)시킵니다. */
	public static void boardOwnTrain(ServerPlayer player) {
		Train train = nearestOwnTrain(player);
		if (train == null) {
			player.displayClientMessage(Component.translatable("conductor.no_train"), true);
			return;
		}
		CarriageContraptionEntity carriage = null;
		for (Carriage c : train.carriages) {
			CarriageContraptionEntity entity = c.anyAvailableEntity();
			if (entity != null) {
				carriage = entity;
				break;
			}
		}
		if (carriage == null || carriage.getContraption().getSeats().isEmpty()) {
			player.displayClientMessage(Component.translatable("conductor.no_seat"), true);
			return;
		}
		carriage.addSittingPassenger(player, 0);
		Driver.add(player.getUUID(), train);
		player.displayClientMessage(Component.translatable("conductor.boarded"), true);
	}

	/** 내려서 기차를 세웁니다. */
	public static void getOff(ServerPlayer player) {
		Train train = nearestOwnTrain(player);
		Driver.remove(player.getUUID());
		if (train != null)
			train.targetSpeed = 0.0;
		player.stopRiding();
		player.displayClientMessage(Component.translatable("conductor.stopped"), true);
	}

	public static boolean hasOwnTrain(ServerPlayer player) {
		return nearestOwnTrain(player) != null;
	}

	private static Train nearestOwnTrain(ServerPlayer player) {
		Train best = null;
		double bestDistance = RANGE * RANGE;
		for (Train train : Create.RAILWAYS.trains.values()) {
			if (train.owner == null || !train.owner.equals(player.getUUID()))
				continue;
			for (Carriage c : train.carriages) {
				AbstractContraptionEntity entity = c.anyAvailableEntity();
				if (entity == null)
					continue;
				double distance = entity.distanceToSqr(player);
				if (distance < bestDistance) {
					bestDistance = distance;
					best = train;
				}
			}
		}
		return best;
	}
}
