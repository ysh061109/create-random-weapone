package com.ysh061109.steamblaster;

import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The explosion: hurts and shoves everything alive in range and changes nothing in the map. */
public final class Blast {
	private Blast() {}

	public static double radius(int level) {
		return Math.min(Config.MAX_RADIUS.get(), Config.BASE_RADIUS.get() + Config.RADIUS_PER_LEVEL.get() * level);
	}

	public static double damage(int level) {
		return Config.BASE_DAMAGE.get() + Config.DAMAGE_PER_LEVEL.get() * level;
	}

	/** Returns how many were hit. {@code boost} multiplies the damage (combo bonus). */
	public static int explode(ServerLevel level, Player owner, Vec3 at, int power, double boost) {
		double radius = radius(power), damage = damage(power) * boost;
		List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
			e -> e != owner && e.isAlive() && !e.isSpectator());
		int hit = 0;
		for (LivingEntity victim : victims) {
			Vec3 centre = victim.getBoundingBox().getCenter();
			double distance = centre.distanceTo(at);
			if (distance > radius)
				continue;
			// full damage in the middle, half at the edge
			victim.hurt(level.damageSources().playerAttack(owner), (float) (damage * (1 - 0.5 * distance / radius)));
			Vec3 away = centre.subtract(at);
			away = away.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : away.normalize();
			double push = 0.6 + 0.07 * power;
			victim.push(away.x * push, 0.25 + 0.2 * away.y, away.z * push);
			victim.hurtMarked = true;
			hit++;
		}
		effects(level, at, radius, power);
		return hit;
	}

	private static void effects(ServerLevel level, Vec3 at, double radius, int engineLevel) {
		level.playSound(null, at.x, at.y, at.z, Sounds.BOOM.get(), SoundSource.PLAYERS,
			(float) Math.min(4.0, 1.5 + radius * 0.25), 1.15f - Math.min(0.4f, engineLevel * 0.03f));
		int scale = Math.min(3, 1 + engineLevel / 4);
		Particles.burst(level, Particles.SPARK.get(), at, 50 * scale, radius * 0.1, 0.45);
		Particles.burst(level, Particles.STEAM.get(), at, 28 * scale, radius * 0.25, 0.18);
		Particles.burst(level, Particles.SMOKE.get(), at, 20 * scale, radius * 0.2, 0.1);
		// a ring of flashes marks how far it reaches
		int marks = Math.min(28, 12 + (int) (radius * 2)); // 한 번에 보내는 패킷 수를 제한
		for (int i = 0; i < marks; i++) {
			double a = i * Math.PI * 2 / marks;
			Vec3 point = at.add(Math.cos(a) * radius, -0.2, Math.sin(a) * radius);
			Particles.burst(level, Particles.WARN.get(), point, 1, 0, 0);
		}
	}
}
