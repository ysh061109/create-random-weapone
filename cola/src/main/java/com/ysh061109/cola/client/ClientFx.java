package com.ysh061109.cola.client;

import com.ysh061109.cola.Registrations;
import com.ysh061109.cola.net.Network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * 실제 콜라 분수처럼 보이는 입자 연출. 서버는 "여기서 이 방향으로 뿜는다"는 신호만 보내고, 수많은 입자는 각자의
 * 화면에서 만듭니다.
 */
public final class ClientFx {
	private ClientFx() {}

	private static void foam(ClientLevel level, double x, double y, double z, Vec3 dir, double speed, double spread, RandomSource r) {
		Vec3 d = dir.add(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread).normalize().scale(speed);
		level.addParticle(Registrations.FOAM.get(), true, x, y, z, d.x, d.y, d.z);
	}

	private static void drop(ClientLevel level, double x, double y, double z, Vec3 dir, double speed, double spread, RandomSource r) {
		Vec3 d = dir.add(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread).normalize().scale(speed);
		level.addParticle(Registrations.DROP.get(), true, x, y, z, d.x, d.y, d.z);
	}

	private static void shoot(ClientLevel level, net.minecraft.core.particles.ParticleOptions type, double x, double y, double z, Vec3 dir, double speed, double spread, RandomSource r) {
		Vec3 d = dir.add(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread).normalize().scale(speed);
		level.addParticle(type, true, x, y, z, d.x, d.y, d.z);
	}

	/**
	 * 병 입에서 푸슉 하고 일자로 뻗는 줄기. 흔든 콜라를 열면 처음엔 갈색 콜라 물줄기가 곧게 나가고, 그 둘레를 크림색
	 * 거품과 하얀 탄산 안개가 감싸며 따라 나간다.
	 */
	public static void jet(Network.Jet p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null)
			return;
		RandomSource r = level.random;
		Vec3 dir = new Vec3(p.dx(), p.dy(), p.dz());
		double power = Math.max(0.1, p.power());
		double speed = 0.55 + power * 0.45;
		Vec3 mouth = new Vec3(p.x(), p.y(), p.z());
		double reach = com.ysh061109.cola.Spray.wallReach(level, null, mouth, dir, 5.5 + power * 3.5); // 벽 앞에서 멈춘다
		LiquidJet.spawn(mouth, dir, speed, (float) power, level.getGameTime(), reach); // 입체 액체 몸통
		for (int i = 0; i < 70; i++) { // 거의 검은 콜라 줄기: 입 근처는 촘촘하고 멀어질수록 조금씩 퍼진다
			double along = r.nextDouble() * speed;
			shoot(level, Registrations.STREAM.get(), p.x() + dir.x * along, p.y() + dir.y * along, p.z() + dir.z * along,
				dir, speed * (1.0 + r.nextDouble() * 0.25), 0.004 + along * 0.06, r);
		}
		for (int i = 0; i < 12; i++) { // 줄기를 감싸는 밝은 크림색 거품 (빛을 많이 산란해 색이 연하다)
			double along = r.nextDouble() * speed * 0.6;
			shoot(level, Registrations.FOAM.get(), p.x() + dir.x * along, p.y() + dir.y * along, p.z() + dir.z * along,
				dir, speed * (0.7 + r.nextDouble() * 0.4), 0.05, r);
		}
		for (int i = 0; i < 10; i++) // 갈색 빛이 도는 탄산 안개
			shoot(level, Registrations.MIST.get(), p.x(), p.y(), p.z(), dir, speed * (0.4 + r.nextDouble() * 0.9), 0.07, r);
		for (int i = 0; i < 4; i++) // 옆으로 튀는 검은 방울
			shoot(level, Registrations.DROP.get(), p.x(), p.y(), p.z(), dir, speed * (0.5 + r.nextDouble() * 0.5), 0.45, r);
	}

	/** 위로 솟는 거품 기둥(던진 콜라의 폭발, 사탕을 넣을 때의 부글거림). */
	public static void column(Network.Column p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null)
			return;
		RandomSource r = level.random;
		double s = Math.max(0.05, p.strength());
		Vec3 up = new Vec3(0, 1, 0);
		if (p.blast()) {
			int n = (int) (10 + 90 * s);
			for (int i = 0; i < n; i++) { // 터지는 순간 사방으로 번지는 거품
				double a = r.nextDouble() * Math.PI * 2, out = (0.2 + r.nextDouble() * 0.5) * (0.4 + s);
				level.addParticle(Registrations.FOAM.get(), true, p.x(), p.y() + 0.2, p.z(),
					Math.cos(a) * out, 0.15 + r.nextDouble() * 0.5 * (0.5 + s), Math.sin(a) * out);
			}
			for (int i = 0; i < n / 2; i++)
				drop(level, p.x(), p.y() + 0.2, p.z(), up, (0.5 + r.nextDouble() * 0.9) * (0.4 + s), 0.55, r);
			return;
		}
		// 계속 솟는 기둥: 가운데는 높이 곧게, 가장자리는 낮게 퍼진다 → 위가 버섯처럼 벌어진다
		int core = (int) (4 + 10 * s);
		for (int i = 0; i < core; i++) {
			double along = r.nextDouble() * 0.9 * s;
			foam(level, p.x(), p.y() + 0.3 + along, p.z(), up, (0.55 + r.nextDouble() * 0.75) * (0.35 + s), 0.04, r);
		}
		for (int i = 0; i < 4; i++)
			foam(level, p.x(), p.y() + 0.3, p.z(), up.add(0, 0, 0), (0.25 + r.nextDouble() * 0.4) * (0.4 + s), 0.45, r);
		for (int i = 0; i < (int) (2 + 8 * s); i++)
			shoot(level, Registrations.STREAM.get(), p.x(), p.y() + 0.5, p.z(), up, (0.5 + r.nextDouble() * 0.45) * (0.4 + s), 0.1, r);
		for (int i = 0; i < 4; i++)
			shoot(level, Registrations.MIST.get(), p.x(), p.y() + 0.3, p.z(), up, (0.3 + r.nextDouble() * 0.6) * (0.4 + s), 0.3, r);
	}
}
