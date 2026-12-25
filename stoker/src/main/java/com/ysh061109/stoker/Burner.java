package com.ysh061109.stoker;

import org.joml.Quaternionf;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Create의 블레이즈 버너. BlazeBurnerRenderer처럼 우리(cage), 고개를 돌리는 블레이즈 머리, 고글, 위아래로 떠다니는
 * 두 겹의 살을 따로 그립니다. 초가열이면 푸른 얼굴과 푸른 살이 됩니다.
 */
public final class Burner {
	private final Rig rig;
	private final Ghost cage, head, goggles, rodsSmall, rodsLarge;

	public Burner(Rig rig) {
		this.rig = rig;
		cage = rig.add(Parts.id("burner_cage"));
		head = rig.add(Parts.id("head_idle"));
		goggles = rig.add(Parts.id("goggles"));
		rodsSmall = rig.add(Parts.id("rods_small"));
		rodsLarge = rig.add(Parts.id("rods_large"));
	}

	/**
	 * @param centre 버너 블록의 가운데
	 * @param look   블레이즈가 바라보는 방향
	 * @param active 불을 뿜는 중
	 */
	public void pose(Vec3 centre, Vec3 look, double scale, boolean active, boolean seething, long time, int ticks) {
		double yaw = Math.atan2(look.x, look.z) + Math.PI; // 모델의 얼굴은 -z
		Quaternionf face = new Quaternionf().rotationY((float) yaw);
		double bob = Math.sin(time / 16.0) / 64, bob1 = Math.sin(time / 16.0 + Math.PI) / 16, bob2 = Math.sin(time / 16.0 + Math.PI / 2) / 16;
		head.show(Parts.id(seething ? "head_super" : active ? "head_active" : "head_idle"));
		rodsSmall.show(Parts.id(seething ? "super_rods_small" : "rods_small"));
		rodsLarge.show(Parts.id(seething ? "super_rods_large" : "rods_large"));
		rig.put(cage, centre, new Quaternionf(), scale, ticks);
		rig.put(head, centre.add(0, bob * scale, 0), face, scale, ticks);
		rig.put(goggles, centre.add(0, (bob + 0.5) * scale, 0), face, scale, ticks);
		rig.put(rodsSmall, centre.add(0, (bob1 + 0.125) * scale, 0), face, scale, ticks);
		rig.put(rodsLarge, centre.add(0, (bob2 - 3 / 16.0) * scale, 0), face, scale, ticks);
	}

	/** 우리에서 새어 나오는 불꽃과 연기. */
	public void flicker(ServerLevel level, Vec3 centre, double scale, boolean seething) {
		var random = level.random;
		if (random.nextInt(3) == 0)
			Fx.drift(level, seething ? Registrations.BLUE.get() : Registrations.FLAME.get(),
				centre.add((random.nextDouble() - 0.5) * 0.5 * scale, 0.35 * scale, (random.nextDouble() - 0.5) * 0.5 * scale),
				new Vec3(0, 0.025, 0));
		if (random.nextInt(12) == 0)
			Fx.drift(level, Registrations.SMOKE.get(), centre.add(0, 0.55 * scale, 0), new Vec3(0, 0.03, 0));
	}
}
