package com.ysh061109.launcher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 폭발 연출. 일반 미사일은 한 번에, 핵미사일은 몇 초에 걸쳐 충격파 고리·불기둥·버섯구름이 자라도록 서버 틱마다 입자를 뿌립니다.
 * 모두 모드가 직접 그린 파티클만 쓰고, 파티클은 멀리서도 보이게 전송합니다.
 */
public final class Blast {
	private static final int NUKE_TICKS = 64;
	private static final List<Nuke> NUKES = new ArrayList<>();

	private record Nuke(ServerLevel level, Vec3 pos, int[] age) {}

	private Blast() {}

	/** 모든 플레이어에게 멀리서도 보이게 파티클을 보냅니다. count가 0이면 (dx,dy,dz)가 속도 방향입니다. */
	public static void send(ServerLevel sl, ParticleOptions type, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
		for (ServerPlayer p : sl.players())
			sl.sendParticles(p, type, true, x, y, z, count, dx, dy, dz, speed);
	}

	private static void dir(ServerLevel sl, ParticleOptions type, Vec3 c, Vec3 v, double speed) {
		send(sl, type, c.x, c.y, c.z, 0, v.x, v.y, v.z, speed);
	}

	private static Vec3 randomDir(RandomSource r, double up) {
		double x = r.nextGaussian(), y = r.nextGaussian() + up, z = r.nextGaussian();
		Vec3 v = new Vec3(x, y, z);
		return v.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : v.normalize();
	}

	/** 일반 미사일 폭발: 하얀 섬광, 불덩이, 불똥, 솟는 연기, 땅을 훑는 충격파. */
	public static void explode(ServerLevel sl, Vec3 c) {
		RandomSource r = sl.random;
		send(sl, Registrations.CORE.get(), c.x, c.y, c.z, 0, 0, 3.4, 0, 1);
		for (int i = 0; i < 34; i++)
			dir(sl, Registrations.FIRE.get(), c, randomDir(r, 0.3), 0.22 + r.nextDouble() * 0.35);
		for (int i = 0; i < 22; i++)
			dir(sl, Registrations.SPARK.get(), c, randomDir(r, 0.5), 0.5 + r.nextDouble() * 0.5);
		for (int i = 0; i < 20; i++)
			dir(sl, Registrations.SMOKE.get(), c.add(0, 0.4, 0), randomDir(r, 1.2), 0.08 + r.nextDouble() * 0.1);
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24;
			dir(sl, Registrations.SMOKE.get(), c.add(0, 0.1, 0), new Vec3(Math.cos(a), 0.02, Math.sin(a)), 0.45);
		}
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.2F, 0.75F);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.6F, 0.6F);
	}

	/** 핵미사일: 첫 틱에 거대한 섬광과 불덩이, 이어서 틱마다 충격파·기둥·버섯 갓이 자랍니다. */
	public static void nuke(ServerLevel sl, Vec3 c) {
		RandomSource r = sl.random;
		send(sl, Registrations.CORE.get(), c.x, c.y + 2, c.z, 0, 0, 16.0, 0, 1);
		for (int i = 0; i < 110; i++)
			dir(sl, Registrations.FIRE.get(), c.add(0, 1.5, 0), randomDir(r, 0.2), 0.35 + r.nextDouble() * 0.7);
		for (int i = 0; i < 60; i++)
			dir(sl, Registrations.SPARK.get(), c.add(0, 1.5, 0), randomDir(r, 0.6), 0.7 + r.nextDouble() * 0.9);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 8.0F, 0.45F);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 8.0F, 0.5F);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 6.0F, 0.4F);
		NUKES.add(new Nuke(sl, c, new int[] {0}));
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || NUKES.isEmpty())
			return;
		for (var it = NUKES.iterator(); it.hasNext();) {
			Nuke n = it.next();
			int a = n.age[0]++;
			if (a >= NUKE_TICKS) {
				it.remove();
				continue;
			}
			ServerLevel sl = n.level;
			RandomSource r = sl.random;
			Vec3 c = n.pos;
			if (a < 26) {   // 땅을 달리는 충격파 고리
				double rad = 1.0 + a * 0.95;
				for (int i = 0; i < 32; i++) {
					double ang = i * Math.PI * 2 / 32 + r.nextDouble() * 0.1;
					Vec3 p = c.add(Math.cos(ang) * rad, 0.3, Math.sin(ang) * rad);
					dir(sl, Registrations.SMOKE.get(), p, new Vec3(Math.cos(ang), 0.05, Math.sin(ang)), 0.12);
				}
			}
			if (a < 46) {   // 솟아오르는 불기둥
				double h = a * 0.75;
				for (int i = 0; i < 8; i++) {
					Vec3 p = c.add((r.nextDouble() - 0.5) * 2.6, h + r.nextDouble(), (r.nextDouble() - 0.5) * 2.6);
					dir(sl, Registrations.FIRE.get(), p, new Vec3(0, 1, 0), 0.08);
				}
				for (int i = 0; i < 5; i++) {
					double ang = r.nextDouble() * Math.PI * 2;
					Vec3 p = c.add(Math.cos(ang) * 1.6, h * 0.8, Math.sin(ang) * 1.6);
					dir(sl, Registrations.SMOKE.get(), p, new Vec3(Math.cos(ang), 0.4, Math.sin(ang)), 0.07);
				}
			}
			if (a >= 10 && a < 56) {   // 버섯 갓: 높이는 기둥 끝, 반지름은 점점 커지는 고리
				double h = Math.min(a, 46) * 0.75 + 1.5;
				double rad = 2.5 + (a - 10) * 0.2;
				for (int i = 0; i < 22; i++) {
					double ang = i * Math.PI * 2 / 22 + r.nextDouble() * 0.3;
					Vec3 p = c.add(Math.cos(ang) * rad * 0.6, h, Math.sin(ang) * rad * 0.6);
					boolean fire = (i & 1) == 0;
					dir(sl, fire ? Registrations.FIRE.get() : Registrations.SMOKE.get(), p,
						new Vec3(Math.cos(ang), 0.25 + r.nextDouble() * 0.2, Math.sin(ang)), 0.1 + rad * 0.012);
				}
			}
		}
	}
}
