package com.ysh061109.conductor.rail;

import java.util.UUID;

import com.ysh061109.conductor.Config;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 가까운 다른 플레이어를 찾아, 그쪽으로 레일이 깔리게 합니다. Create 레일은 직선으로만 이어 깔 수 있어서
 * 방향은 상대가 있는 쪽의 가장 가까운 동서남북으로 정하고, 상대가 있는 자리를 지나서까지 레일을 먼저 깝니다.
 */
public final class Chase {
	/** 이 거리(블록) 안에 있는 사람만 쫓아갑니다. */
	public static final double RANGE = 128.0;

	private Chase() {}

	/** 주인이 아닌 가장 가까운 플레이어. 없으면 null. */
	public static ServerPlayer nearest(ServerPlayer owner) {
		ServerPlayer best = null;
		double bestDistance = RANGE * RANGE;
		for (ServerPlayer other : owner.serverLevel().players()) {
			if (other == owner || !other.isAlive() || other.isSpectator() || other.getUUID().equals(owner.getUUID()))
				continue;
			double d = other.distanceToSqr(owner);
			if (d < bestDistance) {
				bestDistance = d;
				best = other;
			}
		}
		return best;
	}

	/** 쫓을 사람이 있으면 그쪽을 향한 방향, 없으면 fallback. */
	public static Direction aim(ServerPlayer owner, Direction fallback) {
		if (!Config.CHASE.get())
			return fallback;
		ServerPlayer target = nearest(owner);
		if (target == null)
			return fallback;
		double dx = target.getX() - owner.getX(), dz = target.getZ() - owner.getZ();
		Direction dir = Math.abs(dx) >= Math.abs(dz)
			? (dx >= 0 ? Direction.EAST : Direction.WEST)
			: (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
		owner.displayClientMessage(Component.translatable("conductor.chase", target.getDisplayName()), true);
		return dir;
	}

	public static ServerPlayer find(ServerPlayer owner, UUID id) {
		return id == null ? null : owner.server.getPlayerList().getPlayer(id);
	}
}
