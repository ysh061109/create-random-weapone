package com.ysh061109.sapper;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** 서버가 "어디에"만 말하면 모양은 클라이언트의 모드 고유 파티클이 그립니다. */
public final class Fx {
	private Fx() {}

	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	/** 정해진 속도로 흐르는 입자 하나. */
	public static void drift(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 velocity) {
		level.sendParticles(particle, at.x, at.y, at.z, 0, velocity.x, velocity.y, velocity.z, 1);
	}
}
