package com.ysh061109.conductor.rail;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;

/**
 * 레일과 기차를 놓으면서 바뀐 땅을 모두 기억해 두었다가, 기차가 폭발할 때 원래대로 되돌립니다.
 * 처음 바뀌기 전의 블록(과 블록 엔티티 데이터)만 기억하고, 되돌릴 때는 아직 레일/정거장/빈 칸인 자리만 건드립니다.
 * 그 사이에 플레이어가 지은 블록은 지우지 않습니다. 되돌리기는 한 틱에 몇 칸씩, 뒤쪽 레일부터 사라지는 모양으로 합니다.
 */
public final class Terrain {
	private static final int PER_TICK = 120;

	private record Saved(BlockState state, CompoundTag nbt) {}

	private static final class Journal {
		final ServerLevel level;
		final Map<BlockPos, Saved> saved = new LinkedHashMap<>();

		Journal(ServerLevel level) {
			this.level = level;
		}
	}

	private static final Map<UUID, Journal> JOURNALS = new HashMap<>();
	private static final Deque<Journal> RESTORING = new ArrayDeque<>();
	private static final Deque<List<BlockPos>> ORDER = new ArrayDeque<>();

	private Terrain() {}

	/** pos가 바뀌기 전에 불러서, 원래 모습을 기억해 둡니다. 한 자리는 처음 한 번만 기억합니다. */
	public static void record(UUID owner, ServerLevel level, BlockPos pos) {
		Journal journal = JOURNALS.computeIfAbsent(owner, k -> new Journal(level));
		if (journal.level != level)
			return;
		BlockPos key = pos.immutable();
		if (journal.saved.containsKey(key))
			return;
		BlockState state = level.getBlockState(key);
		CompoundTag nbt = null;
		BlockEntity be = level.getBlockEntity(key);
		if (be != null)
			nbt = be.saveWithFullMetadata();
		journal.saved.put(key, new Saved(state, nbt));
	}

	public static int recorded(UUID owner) {
		Journal journal = JOURNALS.get(owner);
		return journal == null ? 0 : journal.saved.size();
	}

	/** 기억해 둔 땅을 되돌리기 시작합니다. 되돌릴 칸의 수를 돌려줍니다. */
	public static int restore(UUID owner) {
		Journal journal = JOURNALS.remove(owner);
		if (journal == null)
			return 0;
		RESTORING.add(journal);
		ORDER.add(new ArrayList<>(journal.saved.keySet()));
		return journal.saved.size();
	}

	public static boolean restoring() {
		return !RESTORING.isEmpty();
	}

	public static void clear() {
		JOURNALS.clear();
		RESTORING.clear();
		ORDER.clear();
	}

	private static boolean ours(BlockState now) {
		return now.isAir() || now.getBlock() instanceof TrackBlock || now.is(AllBlocks.TRACK_STATION.get()) || now.canBeReplaced();
	}

	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || RESTORING.isEmpty())
			return;
		int budget = PER_TICK;
		while (budget > 0 && !RESTORING.isEmpty()) {
			Journal journal = RESTORING.peek();
			List<BlockPos> order = ORDER.peek();
			if (order.isEmpty()) {
				RESTORING.poll();
				ORDER.poll();
				continue;
			}
			// 가장 처음 깔린 자리(기차 쪽)부터 차례로 되돌립니다
			BlockPos pos = order.remove(0);
			Saved saved = journal.saved.get(pos);
			budget--;
			if (saved == null || !journal.level.isLoaded(pos))
				continue;
			BlockState now = journal.level.getBlockState(pos);
			if (now.equals(saved.state()) || !ours(now))
				continue;
			boolean wasTrack = now.getBlock() instanceof TrackBlock;
			journal.level.setBlock(pos, saved.state(), 3);
			if (saved.nbt() != null) {
				BlockEntity be = journal.level.getBlockEntity(pos);
				if (be != null) {
					CompoundTag data = saved.nbt().copy();
					data.putInt("x", pos.getX());
					data.putInt("y", pos.getY());
					data.putInt("z", pos.getZ());
					be.load(data);
					be.setChanged();
				}
			}
			if (wasTrack && pos.hashCode() % 5 == 0)
				journal.level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0.01);
		}
	}
}
