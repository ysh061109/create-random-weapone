package com.ysh061109.stoker;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.world.phys.Vec3;

/**
 * Create의 기계팔. 관절의 길이와 이어지는 순서는 ArmRenderer, 두 마디 각도를 푸는 방법은 ArmAngleTarget과 같고,
 * 크기만 바꿀 수 있습니다. 원하는 "집게 끝"과 집게가 향할 기울기를 주면 네 관절을 계산해 부품을 놓습니다.
 */
public final class Arm {
	/** 단위는 블록(크기 1). 받침 관절 높이, 아래팔, 위팔, 손목에서 집게 끝까지. */
	public static final double SHOULDER = 6 / 16.0, LOWER = 14 / 16.0, UPPER = 15 / 16.0, CLAW = 10 / 16.0;

	/** 각도(라디안): 받침의 방향, 아래팔·위팔·손의 올려본각. */
	public record Pose(double yaw, double lower, double upper, double head) {
		public Pose mix(Pose to, double t) {
			double turn = Math.IEEEremainder(to.yaw - yaw, Math.PI * 2);
			return new Pose(yaw + turn * t, lower + (to.lower - lower) * t, upper + (to.upper - upper) * t,
				head + (to.head - head) * t);
		}
	}

	private final Rig rig;
	private final Ghost cog, base, lower, upper, claw, gripUpper, gripLower;
	/** 등에 멘 팔은 큰 톱니바퀴를 숨깁니다(몸을 가려 둔해 보입니다). */
	private final boolean showCog;

	public Arm(Rig rig) {
		this(rig, true);
	}

	public Arm(Rig rig, boolean showCog) {
		this.rig = rig;
		this.showCog = showCog;
		cog = rig.add(Parts.id("arm_cog"));
		base = rig.add(Parts.id("arm_base"));
		lower = rig.add(Parts.id("arm_lower"));
		upper = rig.add(Parts.id("arm_upper"));
		claw = rig.add(Parts.id("arm_claw"));
		gripUpper = rig.add(Parts.id("arm_grip_upper"));
		gripLower = rig.add(Parts.id("arm_grip_lower"));
	}

	/**
	 * @param centre 기계팔 블록의 가운데
	 * @param tip    집게 끝이 가야 할 곳
	 * @param pitch  집게가 향할 올려본각(-90°면 위에서 내려 집음)
	 */
	public static Pose reach(Vec3 centre, Vec3 tip, double pitch, double scale) {
		Vec3 shoulder = centre.add(0, SHOULDER * scale, 0);
		Vec3 flat = tip.subtract(shoulder);
		double yaw = flat.x * flat.x + flat.z * flat.z < 1e-8 ? 0 : Math.atan2(flat.x, flat.z);
		// 손목은 집게 끝에서 집게 길이만큼 뒤
		double horizontal = Math.sqrt(flat.x * flat.x + flat.z * flat.z) - Math.cos(pitch) * CLAW * scale;
		double vertical = flat.y - Math.sin(pitch) * CLAW * scale;
		double a = LOWER * scale, b = UPPER * scale;
		double distance = Math.max(Math.abs(b - a) + 0.02, Math.min(a + b, Math.hypot(horizontal, vertical)));
		double alpha = Math.acos(clamp((a * a + distance * distance - b * b) / (2 * a * distance)))
			+ Math.atan2(vertical, horizontal);
		double beta = Math.acos(clamp((a * a + b * b - distance * distance) / (2 * a * b)));
		return new Pose(yaw + Math.PI, alpha, alpha + beta - Math.PI, pitch);
	}

	private static double clamp(double cos) {
		return Math.max(-1, Math.min(1, cos));
	}

	private static Quaternionf basis(double yaw, double pitch) {
		return new Quaternionf().rotationY((float) yaw).rotateX((float) pitch);
	}

	private static Vec3 along(Quaternionf basis, double x, double y, double z) {
		Vector3f v = new Vector3f((float) x, (float) y, (float) z).rotate(basis);
		return new Vec3(v.x, v.y, v.z);
	}

	private static Vec3 wrist(Vec3 centre, Pose p, double scale) {
		return centre.add(0, SHOULDER * scale, 0).add(along(basis(p.yaw, p.lower), 0, 0, -LOWER * scale))
			.add(along(basis(p.yaw, p.upper), 0, 0, -UPPER * scale));
	}

	/** 이 자세에서 집게 끝이 있는 곳. */
	public static Vec3 tip(Vec3 centre, Pose p, double scale) {
		return wrist(centre, p, scale).add(along(basis(p.yaw, p.head), 0, 0, -CLAW * scale));
	}

	/**
	 * @param grip 집게가 벌어진 정도(1 = 활짝, 0 = 다물어 물건을 뭄)
	 * @param spin 톱니바퀴가 돈 각도
	 */
	public void pose(Vec3 centre, Pose p, double scale, double grip, double spin, int ticks) {
		rig.put(cog, centre, new Quaternionf().rotationY((float) spin), showCog ? scale : 0.001, ticks);
		Vec3 pivot = centre.add(0, 4 / 16.0 * scale, 0);
		rig.joint(base, pivot, basis(p.yaw, 0), scale, ticks);
		Vec3 shoulder = centre.add(0, SHOULDER * scale, 0);
		Quaternionf low = basis(p.yaw, p.lower), up = basis(p.yaw, p.upper), head = basis(p.yaw, p.head);
		rig.joint(lower, shoulder, low, scale, ticks);
		Vec3 elbow = shoulder.add(along(low, 0, 0, -LOWER * scale));
		rig.joint(upper, elbow, up, scale, ticks);
		Vec3 wrist = wrist(centre, p, scale);
		rig.joint(claw, wrist, head, scale, ticks);
		double gap = (1 + grip * 3) / 16.0;
		rig.joint(gripLower, wrist.add(along(head, 0, -gap * scale, -6 / 16.0 * scale)), head, scale, ticks);
		rig.joint(gripUpper, wrist.add(along(head, 0, gap * scale, -6 / 16.0 * scale)), head, scale, ticks);
	}
}
