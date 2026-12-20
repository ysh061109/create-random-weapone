package com.ysh061109.launcher;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import org.joml.Vector3f;

/**
 * 락온. 런처를 든 채 십자선(7도 안)에 적을 두고 있으면 락온이 차오르고(1초), 끝나면 유도 미사일이 됩니다.
 * 락온 표시는 쏘는 사람에게만 보이는 네 모서리 브래킷으로, 진행 중에는 노랑, 완료되면 빨강입니다.
 */
public final class Lock {
	public static final int NEED = 20;
	public static final double RANGE = 80.0;
	private static final double CONE = Math.cos(Math.toRadians(7.0));

	private record State(UUID target, int ticks) {}
	private static final Map<UUID, State> STATES = new HashMap<>();

	private Lock() {}

	/** 십자선에 가장 가까운 적(7도 안, 80칸 안, 시야가 트인 것). */
	public static LivingEntity find(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		AABB box = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(10.0);
		LivingEntity pick = null;
		double best = CONE;
		for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != player && x.isAlive() && !x.isSpectator())) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			double dist = to.length();
			if (dist < 4.0 || dist > RANGE)
				continue;
			double dot = to.normalize().dot(look);
			if (dot > best && player.hasLineOfSight(e)) {
				best = dot;
				pick = e;
			}
		}
		return pick;
	}

	/** 락온이 끝난 목표(없으면 null). 쏘면 이 목표를 미사일이 쫓습니다. */
	public static LivingEntity locked(ServerPlayer player) {
		State s = STATES.get(player.getUUID());
		if (s == null || s.ticks < NEED)
			return null;
		Entity e = player.serverLevel().getEntity(s.target);
		return e instanceof LivingEntity l && l.isAlive() ? l : null;
	}

	@SubscribeEvent
	public static void onTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player))
			return;
		boolean holding = player.getMainHandItem().is(Registrations.LAUNCHER.get()) && !player.isShiftKeyDown();
		if (!holding) {
			STATES.remove(player.getUUID());
			return;
		}
		LivingEntity target = find(player);
		State old = STATES.get(player.getUUID());
		if (target == null) {
			if (old != null)
				STATES.remove(player.getUUID());
			return;
		}
		int ticks = old != null && old.target.equals(target.getUUID()) ? Math.min(NEED, old.ticks + 1) : 0;
		STATES.put(player.getUUID(), new State(target.getUUID(), ticks));
		ServerLevel level = player.serverLevel();
		if (ticks == 0)
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
		if (ticks == NEED)
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.9F);
		if (ticks % 2 == 0 || ticks == NEED)
			bracket(level, player, target, ticks);
		if (ticks < NEED && ticks % 4 == 0)
			player.displayClientMessage(Component.translatable("launcher.lock.progress", ticks * 100 / NEED), true);
		else if (ticks == NEED)
			player.displayClientMessage(Component.translatable("launcher.lock.done"), true);
	}

	/** 목표 몸에 맞춘 네 모서리 브래킷. 락온이 시작될 땐 크게 벌어졌다가 오므라듭니다. */
	private static void bracket(ServerLevel level, ServerPlayer viewer, LivingEntity t, int ticks) {
		double close = Math.max(0.0, 1.0 - ticks / (double) NEED);
		double half = Math.max(0.5, t.getBbWidth() * 0.8) * (1.0 + 1.4 * close);
		double h = t.getBbHeight() * 0.5 + 0.1;
		Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
		var type = ticks >= NEED ? Registrations.DOT.get() : Registrations.SPARK.get();
		for (int sx = -1; sx <= 1; sx += 2)
			for (int sy = -1; sy <= 1; sy += 2)
				for (int k = 0; k < 4; k++) {
					double along = k * 0.16;
					// 바라보는 쪽을 향한 면(화면 앞쪽 사각형)의 모서리 ㄱ자
					Vec3 look = viewer.getLookAngle();
					Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
					Vec3 corner = c.add(right.scale(sx * half)).add(0, sy * h, 0);
					level.sendParticles(viewer, type, true, corner.x - right.x * sx * along, corner.y, corner.z - right.z * sx * along, 1, 0, 0, 0, 0);
					level.sendParticles(viewer, type, true, corner.x, corner.y - sy * along, corner.z, 1, 0, 0, 0, 0);
				}
	}
}
