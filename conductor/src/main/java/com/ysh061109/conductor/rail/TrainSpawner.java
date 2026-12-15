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
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.station.StationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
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
	private static final BlockPos STATION_TRACK_CAB_AHEAD = new BlockPos(2, 0, 50), STATION_TRACK_CAB_BEHIND = new BlockPos(2, 0, 1);
	private static final int LENGTH = 53;
	private static final int SETTLE_TICKS = 20, RETRY_EVERY = 10, GIVE_UP_AFTER = 120;

	private static final List<Spawn> SPAWNS = new ArrayList<>();
	/** 마지막 조립 시도의 상태. 실패 원인을 찾을 때 씁니다. */
	public static final java.util.Map<UUID, String> DIAG = new java.util.concurrent.ConcurrentHashMap<>();
	public static volatile String lastDiagnostic = "no attempt";

	private TrainSpawner() {}

	private static final class Spawn {
		final ServerPlayer player;
		final ServerLevel level;
		final BlockPos track, stationPos;
		final Direction dir;
		final int ahead;
		final Set<UUID> before = new HashSet<>();
		int age;
		boolean assembled, railsDone;

		Spawn(ServerPlayer player, ServerLevel level, BlockPos track, BlockPos stationPos, Direction dir, int ahead) {
			this.ahead = ahead;
			this.player = player;
			this.level = level;
			this.track = track;
			this.stationPos = stationPos;
			this.dir = dir;
		}
	}

	/**
	 * 보내온 구조물에는 슈퍼글루가 없어 Create가 객차를 한 덩어리로 묶지 못합니다. 대차 두 개씩을 한 객차로 보고,
	 * 객차마다 글루 상자를 하나씩 붙입니다. 레일(y=0)은 제외합니다.
	 */
	private static void glue(ServerLevel level, BlockPos origin, Rotation rot) {
		int[][] carriages = {{0, 11}, {12, 24}, {25, 38}, {39, 52}};
		for (int[] range : carriages) {
			BlockPos a = origin.offset(rotate(new BlockPos(0, 1, range[0]), rot));
			BlockPos b = origin.offset(rotate(new BlockPos(4, 5, range[1]), rot));
			level.addFreshEntity(new SuperGlueEntity(level, SuperGlueEntity.span(a, b)));
		}
	}

	/** cabAhead: 구조물의 +z 끝(조종석 쪽)을 앞으로 세웁니다. 아니면 z=0 쪽 끝이 앞입니다. */
	private static Rotation rotationFor(Direction dir, boolean cabAhead) {
		Direction target = cabAhead ? dir : dir.getOpposite(); // 구조물의 +z가 향할 방향
		return switch (target) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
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
		return start(player, dir, CAB_AHEAD);
	}

	public static final boolean CAB_AHEAD = true;

	public static boolean start(ServerPlayer player, Direction dir, boolean cabAhead) {
		ServerLevel level = player.serverLevel();
		StructureTemplate template = load(level);
		if (template == null)
			return false;
		Rotation rot = rotationFor(dir, cabAhead);
		BlockPos stationTrack = cabAhead ? STATION_TRACK_CAB_AHEAD : STATION_TRACK_CAB_BEHIND;
		int ahead = cabAhead ? 3 : 2;
		BlockPos track = player.blockPosition().relative(dir, 4);
		BlockPos origin = track.subtract(rotate(stationTrack, rot));
		template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true),
			level.random, 2);
		glue(level, origin, rot);
		int solid = 0;
		BlockPos size = rotate(new BlockPos(5, 6, 53), rot);
		for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(size.getX() - Integer.signum(size.getX()), 5, size.getZ() - Integer.signum(size.getZ()))))
			if (!level.getBlockState(p).isAir())
				solid++;
		DIAG.merge(player.getUUID(), " placedBlocks=" + solid, String::concat);
		BlockPos stationPos = track.relative(dir, ahead).relative(dir.getClockWise(), 2);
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
		Spawn spawn = new Spawn(player, level, track, stationPos, dir, ahead);
		for (BlockPos controls : new BlockPos[] {new BlockPos(1, 3, 49), new BlockPos(3, 3, 49)})
			DIAG.merge(player.getUUID(), " controls@" + level.getBlockState(origin.offset(rotate(controls, rot))), String::concat);
		spawn.before.addAll(Create.RAILWAYS.trains.keySet());
		SPAWNS.add(spawn);
		player.displayClientMessage(Component.translatable("conductor.building"), true);
		return true;
	}

	/**
	 * 열차 구조물을 읽습니다. 이 서버에 없는 모드의 블록(Copycats, Create Deco 등)은 그대로 두면 공기가 되어
	 * 열차 몸체가 끊어지므로, 비슷한 바닐라 블록으로 바꿔서 한 덩어리로 이어지게 합니다.
	 * 해당 모드가 설치되어 있으면 원래 블록 그대로 놓입니다.
	 */
	private static StructureTemplate load(ServerLevel level) {
		try {
			var resource = level.getServer().getResourceManager()
				.getResource(new ResourceLocation(STRUCTURE.getNamespace(), "structures/" + STRUCTURE.getPath() + ".nbt"));
			if (resource.isEmpty())
				return null;
			CompoundTag tag;
			try (var in = resource.get().open()) {
				tag = NbtIo.readCompressed(in);
			}
			ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
			for (int i = 0; i < palette.size(); i++) {
				CompoundTag entry = palette.getCompound(i);
				ResourceLocation id = ResourceLocation.tryParse(entry.getString("Name"));
				if (id == null || BuiltInRegistries.BLOCK.containsKey(id))
					continue;
				String path = id.getPath();
				boolean thin = path.contains("railing") || path.contains("steps") || path.contains("button");
				entry.putString("Name", thin ? "minecraft:air" : "minecraft:polished_deepslate");
				entry.remove("Properties");
			}
			StructureTemplate template = new StructureTemplate();
			template.load(level.holderLookup(Registries.BLOCK), tag);
			return template;
		} catch (Exception e) {
			Conductor.LOGGER.error("could not read the train structure", e);
			return null;
		}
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
		lastDiagnostic = " valid=" + (station.edgePoint != null && station.edgePoint.hasValidTrack()) + " globalStation="
			+ (station.getStation() != null) + " track=" + s.level.getBlockState(s.track) + " tag="
			+ station.saveWithFullMetadata();
		if (station.edgePoint == null || !station.edgePoint.hasValidTrack() || station.getStation() == null)
			return;
		boolean entered = station.enterAssemblyMode(s.player);
		station.assemble(s.player.getUUID());
		lastDiagnostic = "entered=" + entered + " exception=" + station.saveWithFullMetadata().get("LastException") + " trains=" + Create.RAILWAYS.trains.size();
		DIAG.merge(s.player.getUUID(), " | " + lastDiagnostic, String::concat);
		station.exitAssemblyMode();
		for (Train train : Create.RAILWAYS.trains.values()) {
			if (s.before.contains(train.id) || !s.player.getUUID().equals(train.owner))
				continue;
			s.assembled = true;
			RailLayer.start(s.player, s.track.relative(s.dir, s.ahead), s.dir, () -> s.railsDone = true);
			return;
		}
	}
}
