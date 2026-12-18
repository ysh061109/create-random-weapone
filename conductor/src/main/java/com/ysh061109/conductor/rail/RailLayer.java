package com.ysh061109.conductor.rail;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.ysh061109.conductor.Config;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;

/** 바라보는 방향으로 레일을 한 줄 깔고, 다 깔리면 올라탑니다. 한 틱에 몇 블록씩 깔려서 "쫘라락" 펼쳐지는 모양입니다. */
public final class RailLayer {
	private static final List<Job> JOBS = new ArrayList<>();

	private RailLayer() {}

	private static final class Job {
		final ServerPlayer player;
		final ServerLevel level;
		final List<BlockPos> tiles;
		final TrackShape shape;
		final Block track;
		final Iterator<BlockPos> next;
		final Runnable done;

		Job(ServerPlayer player, ServerLevel level, List<BlockPos> tiles, TrackShape shape, Block track, Runnable done) {
			this.track = track;
			this.done = done;
			this.player = player;
			this.level = level;
			this.tiles = tiles;
			this.shape = shape;
			this.next = tiles.iterator();
		}
	}

	public static boolean isLaying(ServerPlayer player) {
		UUID id = player.getUUID();
		return JOBS.stream().anyMatch(job -> job.player.getUUID().equals(id));
	}

	/** start 위치부터 dir 방향으로 레일을 깔기 시작합니다. 다 깔리면 done을 실행합니다(깔 곳이 없어도 실행). */
	public static void start(ServerPlayer player, BlockPos start, Direction dir, TrainType type, Runnable done) {
		ServerLevel level = player.serverLevel();
		Block track = track(type);
		int length = Config.RAIL_LENGTH.get();
		var target = Config.CHASE.get() ? Chase.nearest(player) : null;
		if (target != null) {
			// 쫓는 중이면 상대가 있는 자리를 지나서까지 깝니다
			int toTarget = (target.blockPosition().getX() - start.getX()) * dir.getStepX() + (target.blockPosition().getZ() - start.getZ()) * dir.getStepZ() + 8;
			length = Math.min(512, Math.max(length, toTarget));
		}
		List<BlockPos> tiles = plan(level, start, dir, length, track);
		startTiles(player, level, tiles, dir, track, done);
	}

	private static void startTiles(ServerPlayer player, ServerLevel level, List<BlockPos> tiles, Direction dir, Block track, Runnable done) {
		if (tiles.isEmpty()) {
			player.displayClientMessage(net.minecraft.network.chat.Component.translatable("conductor.blocked"), true);
			done.run();
			return;
		}
		TrackShape shape = shapeFor(dir);
		JOBS.add(new Job(player, level, tiles, shape, track, done));
		player.displayClientMessage(net.minecraft.network.chat.Component.translatable("conductor.laying", tiles.size()), true);
	}

	/** 지금 깔 수 있는 레일 위치들. 발밑에 받침이 없거나 막히면 거기서 멈춥니다. 이미 깔린 레일은 그대로 이어 갑니다. */
	public static List<BlockPos> plan(Level level, BlockPos start, Direction dir, int length) {
		return plan(level, start, dir, length, AllBlocks.TRACK.get());
	}

	public static List<BlockPos> plan(Level level, BlockPos start, Direction dir, int length, Block track) {
		List<BlockPos> out = new ArrayList<>();
		for (int i = 0; i < length; i++) {
			BlockPos pos = start.relative(dir, i);
			if (!canLay(level, pos, track))
				break;
			out.add(pos);
		}
		return out;
	}

	/** 이 자리에 레일을 깔 수 있는지: 발밑에 받침이 있고, 비어 있거나 이미 같은 레일이어야 합니다. */
	public static boolean canLay(Level level, BlockPos pos, Block track) {
		BlockState below = level.getBlockState(pos.below());
		if (!below.isFaceSturdy(level, pos.below(), Direction.UP))
			return false;
		BlockState here = level.getBlockState(pos);
		return here.is(track) || here.isAir() || here.canBeReplaced();
	}

	/** 레일 한 칸을 깔고 소리를 냅니다. 이미 있으면 그대로 둡니다. */
	public static void place(ServerLevel level, BlockPos pos, Block track, TrackShape shape) {
		place(level, pos, track, shape, null);
	}

	/** owner가 있으면 바꾸기 전 블록을 기억해 두어, 나중에 땅을 되돌릴 수 있게 합니다. */
	public static void place(ServerLevel level, BlockPos pos, Block track, TrackShape shape, UUID owner) {
		if (level.getBlockState(pos).is(track))
			return;
		if (owner != null)
			Terrain.record(owner, level, pos);
		level.setBlock(pos, track.defaultBlockState().setValue(TrackBlock.SHAPE, shape), 3);
		level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F + level.random.nextFloat() * 0.4F);
	}

	public static TrackShape shapeFor(Direction dir) {
		return dir.getAxis() == Direction.Axis.X ? TrackShape.XO : TrackShape.ZO;
	}

	/** 기차 종류에 맞는 레일. 넓은 기차는 넓은 레일이 있어야 달립니다. 해당 모드가 없으면 Create 레일을 씁니다. */
	public static Block track(TrainType type) {
		Block block = BuiltInRegistries.BLOCK.get(type.track);
		return block instanceof TrackBlock ? block : AllBlocks.TRACK.get();
	}

	/** 서버 틱마다 몇 블록씩 깔고, 끝나면 기차에 올라탑니다. */
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || JOBS.isEmpty())
			return;
		Iterator<Job> jobs = JOBS.iterator();
		while (jobs.hasNext()) {
			Job job = jobs.next();
			Block track = job.track;
			for (int placed = 0; placed < Config.TRACKS_PER_TICK.get() && job.next.hasNext(); placed++) {
				BlockPos pos = job.next.next();
				place(job.level, pos, track, job.shape, job.player.getUUID());
			}
			if (!job.next.hasNext()) {
				jobs.remove();
				job.done.run();
			}
		}
	}
}
