package com.ysh061109.flare.effect;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * 조명탄이 맞힌 표식. 표식이 남은 적은 발광 효과로 모두에게 밝게 보이고, 주기적으로 소리와 불꽃이 나서
 * 다른 플레이어도 그 적을 알아볼 수 있습니다. 표식을 남긴 사람의 드론은 이 적을 쫓습니다.
 */
public final class Marks {
	/** 표식이 유지되는 시간(15초). */
	public static final int TICKS = 15 * 20;
	private static final int GLOW_TICKS = 40;
	private static final List<Mark> MARKS = new ArrayList<>();
	/** 락온 고리의 붉은 점. */
	private static final DustParticleOptions LOCK = new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.1F), 0.9F);

	private static final class Mark {
		final LivingEntity target;
		final UUID owner;
		final ServerLevel level;
		long until;
		/** 표식이 붙은 틱. 조준틀이 좁혀지는 시간을 계산할 때 쓴다. */
		final long start;

		Mark(LivingEntity target, UUID owner, ServerLevel level, long until, long start) {
			this.target = target;
			this.owner = owner;
			this.level = level;
			this.until = until;
			this.start = start;
		}
	}

	private Marks() {}

	public static void mark(LivingEntity target, UUID owner, ServerLevel level) {
		if (!target.isAlive() || owner.equals(target.getUUID()))
			return;
		long until = level.getGameTime() + TICKS;
		for (Mark m : MARKS)
			if (m.target == target && m.owner.equals(owner)) {
				m.until = until;
				glow(target);
				return;
			}
		MARKS.add(new Mark(target, owner, level, until, level.getGameTime()));
		glow(target);
		level.sendParticles(ParticleTypes.FIREWORK, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 24, 0.3, 0.4, 0.3, 0.08);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
	}

	/** 주인이 남긴 표식 중 가장 가까운 살아 있는 적(없으면 null). */
	public static LivingEntity nearest(UUID owner, Vec3 from, double range) {
		LivingEntity best = null;
		double bestSq = range * range;
		for (Mark m : MARKS) {
			if (!m.owner.equals(owner) || !m.target.isAlive())
				continue;
			double d = m.target.position().distanceToSqr(from);
			if (d < bestSq) {
				bestSq = d;
				best = m.target;
			}
		}
		return best;
	}

	public static void tick() {
		for (Iterator<Mark> it = MARKS.iterator(); it.hasNext();) {
			Mark m = it.next();
			long now = m.level.getGameTime();
			if (!m.target.isAlive() || now >= m.until || m.target.level() != m.level) {
				it.remove();
				continue;
			}
			glow(m.target);
			if (now % 2 == 0)
				lockRing(m.level, m.target, now, m.start);
			if (now % 20 == 0) {
				m.level.sendParticles(ParticleTypes.END_ROD, m.target.getX(), m.target.getY() + m.target.getBbHeight() * 0.5, m.target.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
				m.level.playSound(null, m.target.getX(), m.target.getY(), m.target.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.7F, 1.6F);
			}
		}
	}

	/**
	 * 게임의 락온 조준틀처럼 대상 몸통을 둘러싼 네 모서리 브래킷. 처음 0.6초 동안 바깥에서 안으로 좁혀지고,
	 * 락온이 끝나면 같은 자리에서 맥박처럼 살짝 커졌다 작아진다. 가운데에는 밝은 조준점.
	 */
	private static void lockRing(ServerLevel level, LivingEntity t, long now, long start) {
		double closing = Math.max(0, 1 - (now - start) / 12.0);
		double half = Math.max(0.45, t.getBbWidth() * 0.75) * (1 + 1.2 * closing);
		if (closing == 0)
			half *= 1 + 0.04 * Math.sin(now * 0.4);
		double h = t.getBbHeight();
		double y0 = t.getY() + h * 0.08, y1 = t.getY() + h * 0.92;
		double seg = (y1 - y0) * 0.2;
		for (double sx : new double[] { -half, half })
			for (double sz : new double[] { -half, half })
				for (int k = 0; k <= 3; k++) {
					double f = k / 3.0;
					level.sendParticles(LOCK, t.getX() + sx, y0 + seg * f, t.getZ() + sz, 1, 0, 0, 0, 0);
					level.sendParticles(LOCK, t.getX() + sx, y1 - seg * f, t.getZ() + sz, 1, 0, 0, 0, 0);
				}
		level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + h * 0.5, t.getZ(), 1, 0, 0, 0, 0);
	}

	private static void glow(LivingEntity target) {
		target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, false, false));
	}
}
