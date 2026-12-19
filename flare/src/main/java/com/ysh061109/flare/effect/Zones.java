package com.ysh061109.flare.effect;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 조명탄 지대(범위 제어). 떨어진 자리 둘레에 빛의 고리가 생기고, 안에 든 적은 느려지며 표식이 남습니다.
 * 지대 안의 적은 주인의 드론이 쉽게 찾아갈 수 있습니다.
 */
public final class Zones {
	public static final double RADIUS = 5.0;
	public static final int TICKS = 8 * 20;
	private static final List<Zone> ZONES = new ArrayList<>();

	private static final class Zone {
		final ServerLevel level;
		final Vec3 center;
		final UUID owner;
		final long until;

		Zone(ServerLevel level, Vec3 center, UUID owner, long until) {
			this.level = level;
			this.center = center;
			this.owner = owner;
			this.until = until;
		}
	}

	private Zones() {}

	public static void add(ServerLevel level, Vec3 center, UUID owner) {
		ZONES.add(new Zone(level, center, owner, level.getGameTime() + TICKS));
	}

	public static void tick() {
		for (Iterator<Zone> it = ZONES.iterator(); it.hasNext();) {
			Zone z = it.next();
			long now = z.level.getGameTime();
			if (now >= z.until) {
				it.remove();
				continue;
			}
			if (now % 4 == 0)
				ring(z);
			if (now % 10 == 0)
				for (LivingEntity e : z.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(z.center, RADIUS * 2, RADIUS * 2, RADIUS * 2),
						x -> x.isAlive() && !x.getUUID().equals(z.owner) && x.position().distanceToSqr(z.center) <= RADIUS * RADIUS)) {
					e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false));
					Marks.mark(e, z.owner, z.level);
				}
		}
	}

	private static void ring(Zone z) {
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 8;
			z.level.sendParticles(ParticleTypes.END_ROD, z.center.x + Math.cos(a) * RADIUS, z.center.y + 0.1, z.center.z + Math.sin(a) * RADIUS, 1, 0, 0, 0, 0);
		}
	}
}
