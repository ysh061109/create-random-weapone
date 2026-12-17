package com.ysh061109.cola;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/** 던진 콜라병이 터진 자리에 솟는 거품 기둥. 가까이 있는 것들에게 피해를 주고 위로 띄웁니다. */
public final class Geyser {
	public static final int LIFE = 44;
	public static final float RADIUS = 4.5f;

	private static final class Spout {
		final ServerLevel level;
		final Vec3 pos;
		final LivingEntity owner;
		int age;

		Spout(ServerLevel level, Vec3 pos, LivingEntity owner) {
			this.level = level;
			this.pos = pos;
			this.owner = owner;
		}
	}

	private static final List<Spout> SPOUTS = new ArrayList<>();

	private Geyser() {}

	public static int active() {
		return SPOUTS.size();
	}

	public static void start(ServerLevel level, Vec3 pos, @Nullable LivingEntity owner) {
		SPOUTS.add(new Spout(level, pos, owner));
		com.ysh061109.cola.ColaMod.LOGGER.info("GEYSER at {} owner {}", pos, owner == null ? null : owner.position());
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1f, 1.3f);
		level.sendParticles(Registrations.FOAM.get(), pos.x, pos.y + 0.3, pos.z, 90, 1.2, 0.3, 1.2, 0.25);
		level.sendParticles(Registrations.DROP.get(), pos.x, pos.y + 0.3, pos.z, 40, 1.0, 0.3, 1.0, 0.2);
		hurt(level, pos, owner, 8f, 0.9);
	}

	private static void hurt(ServerLevel level, Vec3 pos, @Nullable LivingEntity owner, float damage, double lift) {
		AABB box = new AABB(pos.x - RADIUS, pos.y - 1, pos.z - RADIUS, pos.x + RADIUS, pos.y + 7, pos.z + RADIUS);
		DamageSource source = owner instanceof net.minecraft.world.entity.player.Player p
			? level.damageSources().playerAttack(p) : level.damageSources().generic();
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
			if (target == owner)
				continue;
			double flat = Math.hypot(target.getX() - pos.x, target.getZ() - pos.z);
			if (flat > RADIUS)
				continue;
			target.hurt(source, damage);
			target.push(0, lift, 0);
			target.hurtMarked = true;
		}
	}

	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Spout> it = SPOUTS.iterator(); it.hasNext();) {
			Spout s = it.next();
			if (++s.age > LIFE) {
				it.remove();
				continue;
			}
			double fade = 1.0 - s.age / (double) LIFE;
			// 거품 기둥: 위로 치솟고 사방으로 퍼진다
			s.level.sendParticles(Registrations.FOAM.get(), s.pos.x, s.pos.y + 0.4, s.pos.z, 0, 0.0, 1.0, 0.0, 0.5 + 0.7 * fade);
			s.level.sendParticles(Registrations.FOAM.get(), s.pos.x, s.pos.y + 0.4, s.pos.z, 12, 0.35, 0.2, 0.35, 0.28 * fade + 0.05);
			s.level.sendParticles(Registrations.DROP.get(), s.pos.x, s.pos.y + 0.6, s.pos.z, 6, 0.25, 0.1, 0.25, 0.3 * fade + 0.05);
			if (s.age % 4 == 0)
				hurt(s.level, s.pos, s.owner, 2.5f, 0.45);
			if (s.age % 8 == 1)
				s.level.playSound(null, s.pos.x, s.pos.y, s.pos.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.6f);
		}
	}
}
