package com.ysh061109.conductor.rail;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.ysh061109.conductor.Config;

import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.track.TrackShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.TickEvent;

/**
 * 달리는 동안 열차 앞으로 레일을 계속 깝니다(AHEAD 방식). 열차 맨 앞에서 항상 lookahead 블록만큼 앞까지 레일이 있게 하고,
 * 막히거나 받침이 없는 곳에서 멈춥니다. 서 있는 열차 앞에서는 처음 한 번만 깔립니다.
 */
public final class RailFeeder {
	private static final int MAX_LENGTH = 4096, MAX_STEPS_PER_TICK = 96;
	private static final Map<UUID, Feed> FEEDS = new HashMap<>();

	private RailFeeder() {}

	private static final class Feed {
		final ServerPlayer player;
		final ServerLevel level;
		final BlockPos origin;
		final Direction dir;
		final Block track;
		final TrackShape shape;
		int next;
		boolean boarded;
		UUID target;

		Feed(ServerPlayer player, BlockPos origin, Direction dir, Block track) {
			this.player = player;
			this.level = player.serverLevel();
			this.origin = origin;
			this.dir = dir;
			this.track = track;
			this.shape = RailLayer.shapeFor(dir);
		}
	}

	/** origin(첫 레일 자리)부터 dir 방향으로 계속 깔기 시작합니다. */
	public static void start(ServerPlayer player, BlockPos origin, Direction dir, TrainType type) {
		Feed feed = new Feed(player, origin, dir, RailLayer.track(type));
		if (Config.CHASE.get()) {
			net.minecraft.world.entity.LivingEntity target = Chase.nearest(player);
			if (target != null)
				feed.target = target.getUUID();
		}
		FEEDS.put(player.getUUID(), feed);
		player.displayClientMessage(Component.translatable("conductor.feeding"), true);
	}

	public static boolean isFeeding(UUID player) {
		return FEEDS.containsKey(player);
	}

	/** 지금까지 깔기를 마친 칸 수. 처음 몇 칸이 깔려야 열차가 출발할 수 있습니다. */
	public static int laid(UUID player) {
		Feed feed = FEEDS.get(player);
		return feed == null ? 0 : feed.next;
	}

	public static void markBoarded(UUID player) {
		Feed feed = FEEDS.get(player);
		if (feed != null)
			feed.boarded = true;
	}

	public static void stop(UUID player) {
		FEEDS.remove(player);
	}

	public static void clear() {
		FEEDS.clear();
	}

	private static int along(BlockPos pos, Direction dir) {
		return pos.getX() * dir.getStepX() + pos.getZ() * dir.getStepZ();
	}

	/** 열차 맨 앞이 시작 자리에서 몇 칸 앞에 있는지. 열차가 아직 없으면 0. */
	private static int frontIndex(Feed feed) {
		Train train = Boarding.ownTrain(feed.player);
		if (train == null)
			return 0;
		int front = 0;
		for (Carriage c : train.carriages) {
			Entity entity = c.anyAvailableEntity();
			if (entity != null)
				front = Math.max(front, along(entity.blockPosition(), feed.dir) - along(feed.origin, feed.dir));
		}
		return front;
	}

	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || FEEDS.isEmpty())
			return;
		for (Iterator<Feed> it = FEEDS.values().iterator(); it.hasNext();) {
			Feed feed = it.next();
			if (!feed.player.isAlive() || feed.player.isRemoved()
				|| feed.boarded && (!feed.player.isPassenger() || Boarding.ownTrain(feed.player) == null)) {
				it.remove();
				continue;
			}
			int limit = Math.min(MAX_LENGTH, frontIndex(feed) + Config.LOOKAHEAD.get());
			int budget = Math.max(4, Config.TRACKS_PER_TICK.get());
			net.minecraft.world.entity.LivingEntity target = Chase.find(feed.player, feed.target);
			if (target != null && target.isAlive() && target.level() == feed.level) {
				// 쫓는 중: 상대가 있는 자리를 지나서까지 레일을 먼저 쫘라락 깔아 둡니다
				int toTarget = along(target.blockPosition(), feed.dir) - along(feed.origin, feed.dir) + 8;
				limit = Math.min(MAX_LENGTH, Math.max(limit, toTarget));
				budget *= 2;
			}
			for (int steps = 0; steps < MAX_STEPS_PER_TICK && budget > 0 && feed.next < limit; steps++) {
				BlockPos pos = feed.origin.relative(feed.dir, feed.next);
				if (!feed.level.isLoaded(pos))
					break;
				if (!RailLayer.canLay(feed.level, pos, feed.track)) {
					feed.player.displayClientMessage(Component.translatable("conductor.blocked"), true);
					it.remove();
					break;
				}
				if (!feed.level.getBlockState(pos).is(feed.track))
					budget--;
				RailLayer.place(feed.level, pos, feed.track, feed.shape, feed.player.getUUID());
				feed.next++;
			}
		}
	}
}
