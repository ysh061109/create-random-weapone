package com.ysh061109.conductor.rail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.ysh061109.conductor.Conductor;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.station.StationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;

/**
 * 열차 구조물(cola_train)을 앞에 세우고, 맨 앞 레일에 정거장을 달아 Create의 조립 기능으로 열차로 만든 뒤,
 * 앞쪽에 레일을 깔고 올라탑니다. 구조물의 z=0 쪽 끝이 열차의 앞이고, 그쪽이 플레이어가 바라보는 방향입니다.
 */
public final class TrainSpawner {
	public static final ResourceLocation STRUCTURE = new ResourceLocation(Conductor.ID, "cola_train");
	/** 구조물 안에서 정거장이 붙을 레일 위치(맨 앞 대차 바로 앞)와 구조물 길이. */
	private static final BlockPos STATION_TRACK = new BlockPos(2, 0, 1);
	private static final int LENGTH = 53;
	private static final int SETTLE_TICKS = 20, RETRY_EVERY = 10, GIVE_UP_AFTER = 120;

	private static final List<Spawn> SPAWNS = new ArrayList<>();
	/** 마지막 조립 시도의 상태. 실패 원인을 찾을 때 씁니다. */
	public static volatile String lastDiagnostic = "no attempt";

	private TrainSpawner() {}

	private static final class Spawn {
		final ServerPlayer player;
		final ServerLevel level;
		final BlockPos track, stationPos;
		final Direction dir;
		final Set<UUID> before = new HashSet<>();
		int age;
		boolean assembled, railsDone;

		Spawn(ServerPlayer player, ServerLevel level, BlockPos track, BlockPos stationPos, Direction dir) {
			this.player = player;
			this.level = level;
			this.track = track;
			this.stationPos = stationPos;
			this.dir = dir;
		}
	}

	private static Rotation rotationFor(Direction dir) {
		return switch (dir) {
			case EAST -> Rotation.CLOCKWISE_90;
			case SOUTH -> Rotation.CLOCKWISE_180;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** 구조물 안 위치 local이 회전 rot을 거친 뒤의 상대 위치. */
	public static BlockPos rotate(BlockPos local, Rotation rot) {
		return switch (rot) {
			case CLOCKWISE_90 -> new BlockPos(-local.getZ(), local.getY(), local.getX());
			case CLOCKWISE_180 -> new BlockPos(-local.getX(), local.getY(), -local.getZ());
			case COUNTERCLOCKWISE_90 -> new BlockPos(local.getZ(), local.getY(), -local.getX());
			default -> local;
		};
	}

	/** 열차를 세우기 시작합니다. 실패하면 false. */
	public static boolean start(ServerPlayer player, Direction dir) {
		ServerLevel level = player.serverLevel();
		StructureTemplate template = level.getStructureManager().get(STRUCTURE).orElse(null);
		if (template == null)
			return false;
		Rotation rot = rotationFor(dir);
		BlockPos track = player.blockPosition().relative(dir, 4);
		BlockPos origin = track.subtract(rotate(STATION_TRACK, rot));
		template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true),
			level.random, 3);
		BlockPos stationPos = track.relative(dir, 2).relative(dir.getClockWise(), 2);
		level.setBlock(stationPos, AllBlocks.TRACK_STATION.get().defaultBlockState(), 3);
		Direction assembly = dir.getOpposite();
		BlockEntity be = level.getBlockEntity(stationPos);
		if (be == null)
			return false;
		CompoundTag tag = be.saveWithFullMetadata();
		tag.putBoolean("TargetDirection", assembly.getAxisDirection() == Direction.AxisDirection.POSITIVE);
		tag.put("TargetTrack", NbtUtils.writeBlockPos(track.subtract(stationPos)));
		be.load(tag);
		be.setChanged();
		Spawn spawn = new Spawn(player, level, track, stationPos, dir);
		spawn.before.addAll(Create.RAILWAYS.trains.keySet());
		SPAWNS.add(spawn);
		player.displayClientMessage(Component.translatable("conductor.building"), true);
		return true;
	}

	public static boolean isBuilding(ServerPlayer player) {
		return SPAWNS.stream().anyMatch(s -> s.player.getUUID().equals(player.getUUID()));
	}

	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || SPAWNS.isEmpty())
			return;
		Iterator<Spawn> it = SPAWNS.iterator();
		while (it.hasNext()) {
			Spawn s = it.next();
			s.age++;
			if (!s.assembled) {
				if (s.age >= SETTLE_TICKS && s.age % RETRY_EVERY == 0)
					tryAssemble(s);
				if (!s.assembled && s.age > GIVE_UP_AFTER) {
					s.player.displayClientMessage(Component.translatable("conductor.assemble_failed"), true);
					it.remove();
				}
				continue;
			}
			if (s.railsDone && ownTrainReady(s)) {
				it.remove();
				Boarding.boardOwnTrain(s.player);
			}
		}
	}

	private static boolean ownTrainReady(Spawn s) {
		for (Train train : Create.RAILWAYS.trains.values())
			if (!s.before.contains(train.id) && s.player.getUUID().equals(train.owner))
				for (Carriage c : train.carriages)
					if (c.anyAvailableEntity() != null)
						return true;
		return false;
	}

	private static void tryAssemble(Spawn s) {
		if (!(s.level.getBlockEntity(s.stationPos) instanceof StationBlockEntity station)) {
			lastDiagnostic = "no station block entity at " + s.stationPos + ": " + s.level.getBlockState(s.stationPos);
			return;
		}
		lastDiagnostic = "valid=" + (station.edgePoint != null && station.edgePoint.hasValidTrack()) + " globalStation="
			+ (station.getStation() != null) + " track=" + s.level.getBlockState(s.track) + " tag="
			+ station.saveWithFullMetadata();
		if (station.edgePoint == null || !station.edgePoint.hasValidTrack() || station.getStation() == null)
			return;
		boolean entered = station.enterAssemblyMode(s.player);
		station.assemble(s.player.getUUID());
		lastDiagnostic = "entered=" + entered + " tag=" + station.saveWithFullMetadata() + " trains=" + Create.RAILWAYS.trains.size();
		station.exitAssemblyMode();
		for (Train train : Create.RAILWAYS.trains.values()) {
			if (s.before.contains(train.id) || !s.player.getUUID().equals(train.owner))
				continue;
			s.assembled = true;
			RailLayer.start(s.player, s.track.relative(s.dir, 2), s.dir, () -> s.railsDone = true);
			return;
		}
	}
}
