package com.ysh061109.conductor.rail;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.ysh061109.conductor.Config;
import com.ysh061109.conductor.net.Network;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;

/**
 * 내 기차에 올라타고, 내릴 때 멈춥니다. 기차는 Create의 열차 목록에서 찾습니다.
 * 탑승하면 조종석 옆자리에 앉고, 클라이언트에서 Create의 실제 조종 화면을 띄웁니다. 그다음은 Create의 조종 그대로
 * 앞으로 키(W)를 누르면 달리고 뒤로 키(S)로 서며, 조종기를 우클릭하지 않아도 됩니다.
 */
public final class Boarding {
	/** 기차를 찾을 최대 거리(블록). 이 안에 있는 기차만 탑니다. */
	private static final double RANGE = 64.0;
	/** 앉은 뒤 조종 화면 신호를 보내기까지 기다리는 틱. 클라이언트가 객차 엔티티를 알게 되는 시간을 줍니다. */
	private static final int CONTROLS_DELAY = 6;

	private record PendingControls(ServerPlayer player, int entityId, BlockPos controlsPos, int[] age) {}

	private static final List<PendingControls> PENDING = new ArrayList<>();

	private Boarding() {}

	/**
	 * 한 객차 안의 조종석(Create 조종대) 위치. 앞으로 키(W)가 앞으로 가게 되는 방향의 조종대를 먼저 고르고,
	 * 그런 게 없으면 아무거나 하나를 고릅니다. 조종대가 없으면 null.
	 */
	public static BlockPos findControls(com.simibubi.create.content.contraptions.OrientedContraptionEntity entity) {
		BlockPos fallback = null;
		net.minecraft.core.Direction forward = entity.getInitialOrientation().getCounterClockWise();
		for (Map.Entry<BlockPos, StructureTemplate.StructureBlockInfo> e : entity.getContraption().getBlocks().entrySet()) {
			var state = e.getValue().state();
			if (!state.is(AllBlocks.TRAIN_CONTROLS.get()))
				continue;
			if (state.getValue(com.simibubi.create.content.contraptions.actors.trainControls.ControlsBlock.FACING) == forward)
				return e.getKey();
			if (fallback == null)
				fallback = e.getKey();
		}
		return fallback;
	}

	/** 내 기차가 있으면 조종석이 있는 객차의 조종석 옆자리에 앉히고 조종 화면을 띄웁니다. */
	public static void boardOwnTrain(ServerPlayer player) {
		Train train = ownTrain(player);
		if (train == null) {
			player.displayClientMessage(Component.translatable("conductor.no_train"), true);
			return;
		}
		CarriageContraptionEntity cab = null, any = null;
		BlockPos controls = null;
		for (Carriage c : train.carriages) {
			CarriageContraptionEntity entity = c.anyAvailableEntity();
			if (entity == null || entity.getContraption().getSeats().isEmpty())
				continue;
			if (any == null)
				any = entity;
			BlockPos found = findControls(entity);
			if (found != null) {
				cab = entity;
				controls = found;
				break;
			}
		}
		CarriageContraptionEntity ride = cab != null ? cab : any;
		if (ride == null) {
			player.displayClientMessage(Component.translatable("conductor.no_seat"), true);
			return;
		}
		List<BlockPos> seats = ride.getContraption().getSeats();
		int seat = 0;
		if (controls != null) {
			double best = Double.MAX_VALUE;
			for (int i = 0; i < seats.size(); i++) {
				double d = seats.get(i).distSqr(controls);
				if (d < best) {
					best = d;
					seat = i;
				}
			}
		}
		ride.addSittingPassenger(player, seat);
		RailFeeder.markBoarded(player.getUUID());
		Demolition.arm(player);
		if (Config.AUTO_RUN.get())
			Driver.add(player.getUUID(), train);
		else if (controls != null)
			PENDING.add(new PendingControls(player, ride.getId(), controls, new int[] {0}));
		player.displayClientMessage(Component.translatable(Config.AUTO_RUN.get() || controls == null ? "conductor.boarded" : "conductor.controls"), true);
	}

	/** 앉은 뒤 잠깐 있다가 조종 화면 신호를 보냅니다. */
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || PENDING.isEmpty())
			return;
		for (Iterator<PendingControls> it = PENDING.iterator(); it.hasNext();) {
			PendingControls p = it.next();
			if (!p.player.isAlive() || p.player.isRemoved() || !p.player.isPassenger()) {
				it.remove();
				continue;
			}
			if (++p.age[0] >= CONTROLS_DELAY) {
				Network.startControls(p.player, p.entityId, p.controlsPos);
				it.remove();
			}
		}
	}

	/** 내려서 기차를 세웁니다. */
	public static void getOff(ServerPlayer player) {
		Train train = ownTrain(player);
		Driver.remove(player.getUUID());
		RailFeeder.stop(player.getUUID());
		Demolition.disarm(player.getUUID());
		if (train != null)
			train.targetSpeed = 0.0;
		player.stopRiding();
		player.displayClientMessage(Component.translatable("conductor.stopped"), true);
	}

	public static boolean hasOwnTrain(ServerPlayer player) {
		return ownTrain(player) != null;
	}

	/** 가까이에 있는 내 기차 중 가장 가까운 것. */
	public static Train ownTrain(ServerPlayer player) {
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
