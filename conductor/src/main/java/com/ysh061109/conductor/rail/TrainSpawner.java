package com.ysh061109.conductor.rail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.ysh061109.conductor.Conductor;
import com.ysh061109.conductor.Config;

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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;

/**
 * 고른 열차 구조물을 앞에 세우고, 맨 앞 레일에 정거장을 달아 Create의 조립 기능으로 열차로 만든 뒤,
 * 앞쪽에 레일을 깔고 올라탑니다. 열차의 앞이 플레이어가 바라보는 방향입니다.
 */
public final class TrainSpawner {
	private static final int SETTLE_TICKS = 20, RETRY_EVERY = 10, GIVE_UP_AFTER = 120;

	private static final List<Spawn> SPAWNS = new ArrayList<>();
	private TrainSpawner() {}

	private static final class Spawn {
		final ServerPlayer player;
		final ServerLevel level;
		final BlockPos track, stationPos;
		final Direction dir;
		final int ahead;
		final TrainType type;
		final Set<UUID> before = new HashSet<>();
		int age;
		boolean assembled, railsDone, feeding;

		Spawn(ServerPlayer player, ServerLevel level, BlockPos track, BlockPos stationPos, Direction dir, int ahead, TrainType type) {
			this.ahead = ahead;
			this.type = type;
			this.player = player;
			this.level = level;
			this.track = track;
			this.stationPos = stationPos;
			this.dir = dir;
		}
	}

	/** 파일에 글루가 없는 기차: 대차 두 개씩을 한 객차로 보고 객차마다 글루 상자를 하나씩 붙입니다(레일 y=0 제외). */
	private static void glue(ServerLevel level, BlockPos origin, Rotation rot, TrainType type) {
		for (int[] range : type.glueRanges) {
			BlockPos a = origin.offset(rotate(new BlockPos(0, 1, range[0]), rot));
			BlockPos b = origin.offset(rotate(new BlockPos(4, 5, range[1]), rot));
			level.addFreshEntity(new SuperGlueEntity(level, SuperGlueEntity.span(a, b)));
		}
	}

	/**
	 * 열차가 서는 자리를 비웁니다. 땅이나 나무가 열차 안에 섞여 들어가 객차와 함께 움직이거나 열차 사이에 남는 일이 없게 합니다.
	 * 레일 높이의 줄도 비웁니다(지면은 그 한 칸 아래입니다).
	 */
	private static void clearFootprint(UUID owner, ServerLevel level, BlockPos origin, Rotation rot, TrainType type) {
		BlockPos other = origin.offset(rotate(type.size.offset(-1, -1, -1), rot));
		for (BlockPos p : BlockPos.betweenClosed(origin, other))
			Terrain.record(owner, level, p);
		for (BlockPos p : BlockPos.betweenClosed(origin, other))
			if (!level.getBlockState(p).isAir())
				level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
	}

	/**
	 * 구조물을 놓은 직후 파일과 하나씩 맞춰 봅니다. 놓는 도중 이웃 블록의 모양 갱신 때문에 사라진 블록(받침이 필요한 계단,
	 * 사다리 같은 것)이 있으면 같은 블록과 블록 엔티티 데이터로 다시 놓습니다. 몇 개를 되살렸는지 기록합니다.
	 */
	private static void restoreMissing(ServerLevel level, BlockPos origin, Rotation rot, List<Piece> pieces) {
		int restored = 0;
		for (Piece piece : pieces) {
			BlockPos at = origin.offset(rotate(piece.local, rot));
			var want = piece.state.rotate(rot);
			if (level.getBlockState(at).is(want.getBlock()))
				continue;
			level.setBlock(at, want, 2 | 16);
			restored++;
			if (piece.nbt != null && level.getBlockEntity(at) != null) {
				CompoundTag data = piece.nbt.copy();
				data.putInt("x", at.getX());
				data.putInt("y", at.getY());
				data.putInt("z", at.getZ());
				level.getBlockEntity(at).load(data);
			}
		}
		if (restored > 0)
			Conductor.LOGGER.info("restored {} blocks that were lost while placing the train", restored);
	}

	/** 파일 안에 들어 있는 슈퍼글루를 월드 좌표로 옮겨서 놓습니다. */
	private static void glueFromFile(ServerLevel level, BlockPos origin, Rotation rot, List<AABB> boxes) {
		for (AABB local : boxes) {
			Vec3 a = StructureTemplate.transform(new Vec3(local.minX, local.minY, local.minZ), Mirror.NONE, rot, BlockPos.ZERO);
			Vec3 b = StructureTemplate.transform(new Vec3(local.maxX, local.maxY, local.maxZ), Mirror.NONE, rot, BlockPos.ZERO);
			AABB world = new AABB(a, b).move(origin.getX(), origin.getY(), origin.getZ());
			level.addFreshEntity(new SuperGlueEntity(level, world));
		}
	}

	/** 구조물의 조립 방향이 월드의 조립 방향(바라보는 방향의 반대)과 같아지게 하는 회전. */
	private static Rotation rotationFor(Direction dir, TrainType type) {
		for (Rotation rot : Rotation.values())
			if (rot.rotate(type.assemblyLocal) == dir.getOpposite())
				return rot;
		return Rotation.NONE;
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

	/** 내 기차의 종류. 서버가 도는 동안만 기억하고, 없으면 조종기에 골라 둔 종류를 씁니다. */
	public static final java.util.Map<UUID, TrainType> OWN_TYPE = new java.util.concurrent.ConcurrentHashMap<>();

	/** 내 기차가 달리는 직선: 첫 레일 자리와 방향. 달리면서 깔기에서 열차 앞을 이어 깔 때 씁니다. */
	public record Line(BlockPos origin, Direction dir) {}

	public static final java.util.Map<UUID, Line> OWN_LINE = new java.util.concurrent.ConcurrentHashMap<>();

	/** 마지막으로 세운 구조물의 위치와 회전(시험이 놓인 블록을 검사할 때 씁니다). */
	public record Placement(BlockPos origin, Rotation rotation, TrainType type) {}

	public static final java.util.Map<UUID, Placement> PLACEMENTS = new java.util.concurrent.ConcurrentHashMap<>();

	/** 열차를 세우기 시작합니다. 실패하면 false. */
	public static boolean start(ServerPlayer player, Direction dir, TrainType type) {
		ServerLevel level = player.serverLevel();
		Loaded loaded = load(level, type);
		if (loaded == null)
			return false;
		Rotation rot = rotationFor(dir, type);
		int ahead = 3;
		BlockPos track = player.blockPosition().relative(dir, 4);
		BlockPos origin = track.subtract(rotate(type.stationTrack, rot));
		Terrain.record(player.getUUID(), level, track.relative(dir, 3).relative(dir.getClockWise(), 2));
		clearFootprint(player.getUUID(), level, origin, rot, type);
		loaded.template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true),
			level.random, 2);
		restoreMissing(level, origin, rot, loaded.pieces);
		PLACEMENTS.put(player.getUUID(), new Placement(origin, rot, type));
		if (type.gluedByFile)
			glueFromFile(level, origin, rot, loaded.glue);
		else
			glue(level, origin, rot, type);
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
		Spawn spawn = new Spawn(player, level, track, stationPos, dir, ahead, type);
		spawn.before.addAll(Create.RAILWAYS.trains.keySet());
		SPAWNS.add(spawn);
		player.displayClientMessage(Component.translatable("conductor.building"), true);
		return true;
	}

	/** 구조물 파일 속 블록 하나: 안쪽 좌표, 상태, 블록 엔티티 데이터. */
	private record Piece(BlockPos local, net.minecraft.world.level.block.state.BlockState state, CompoundTag nbt) {}

	private record Loaded(StructureTemplate template, List<AABB> glue, List<Piece> pieces) {}

	/**
	 * 열차 구조물을 읽습니다. 이 서버에 없는 모드의 블록(Copycats, Create Deco 등)은 그대로 두면 공기가 되어
	 * 열차 몸체가 끊어지므로, 비슷한 바닐라 블록으로 바꿔서 한 덩어리로 이어지게 합니다.
	 * 해당 모드가 설치되어 있으면 원래 블록 그대로 놓입니다.
	 */
	private static Loaded load(ServerLevel level, TrainType type) {
		try {
			var resource = level.getServer().getResourceManager()
				.getResource(new ResourceLocation(type.structure.getNamespace(), "structures/" + type.structure.getPath() + ".nbt"));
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
			List<AABB> glue = new ArrayList<>();
			for (Tag t : tag.getList("entities", Tag.TAG_COMPOUND)) {
				CompoundTag e = (CompoundTag) t;
				CompoundTag nbt = e.getCompound("nbt");
				if (!"create:super_glue".equals(nbt.getString("id")))
					continue;
				ListTag pos = e.getList("pos", Tag.TAG_DOUBLE), from = nbt.getList("From", Tag.TAG_DOUBLE), to = nbt.getList("To", Tag.TAG_DOUBLE);
				if (pos.size() < 3 || from.size() < 3 || to.size() < 3)
					continue;
				glue.add(new AABB(pos.getDouble(0) + from.getDouble(0), pos.getDouble(1) + from.getDouble(1), pos.getDouble(2) + from.getDouble(2),
					pos.getDouble(0) + to.getDouble(0), pos.getDouble(1) + to.getDouble(1), pos.getDouble(2) + to.getDouble(2)));
			}
			StructureTemplate template = new StructureTemplate();
			template.load(level.holderLookup(Registries.BLOCK), tag);
			List<net.minecraft.world.level.block.state.BlockState> states = new ArrayList<>();
			for (int i = 0; i < palette.size(); i++)
				states.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i)));
			List<Piece> pieces = new ArrayList<>();
			for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
				CompoundTag block = (CompoundTag) t;
				ListTag pos = block.getList("pos", Tag.TAG_INT);
				var state = states.get(block.getInt("state"));
				if (state.isAir())
					continue;
				pieces.add(new Piece(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), state,
					block.contains("nbt") ? block.getCompound("nbt") : null));
			}
			return new Loaded(template, glue, pieces);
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
			if (s.feeding && RailFeeder.laid(s.player.getUUID()) >= 8)
				s.railsDone = true;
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
			return;
		}
		if (station.edgePoint == null || !station.edgePoint.hasValidTrack() || station.getStation() == null)
			return;
		station.enterAssemblyMode(s.player);
		station.assemble(s.player.getUUID());
		station.exitAssemblyMode();
		for (Train train : Create.RAILWAYS.trains.values()) {
			if (s.before.contains(train.id) || !s.player.getUUID().equals(train.owner))
				continue;
			s.assembled = true;
			BlockPos origin = s.track.relative(s.dir, s.ahead);
			OWN_TYPE.put(s.player.getUUID(), s.type);
			OWN_LINE.put(s.player.getUUID(), new Line(origin, s.dir));
			if (Config.RAIL_MODE.get() == Config.RailMode.AHEAD) {
				s.feeding = true;
				RailFeeder.start(s.player, origin, s.dir, s.type);
			} else {
				RailLayer.start(s.player, origin, s.dir, s.type, () -> s.railsDone = true);
			}
			return;
		}
	}
}
