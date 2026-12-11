package com.ysh061109.wrenchpuzzle;

import org.joml.Quaternionf;

import net.minecraft.world.phys.Vec3;

/** The upright sheet in front of the player on which a puzzle floats. u points right, v points up. */
public record Plane(Vec3 center, Vec3 right, Vec3 forward) {

	public static Plane facing(Vec3 center, float yRot) {
		double rad = Math.toRadians(yRot);
		Vec3 forward = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
		return new Plane(center, new Vec3(-forward.z, 0, forward.x), forward);
	}

	public Vec3 at(double u, double v) {
		return center.add(right.scale(u)).add(0, v, 0);
	}

	/** Where a look from {@code eye} crosses the sheet as {u, v}, or null if it never does. */
	public double[] aim(Vec3 eye, Vec3 look) {
		double towards = look.dot(forward);
		if (towards < 1e-4)
			return null;
		double distance = center.subtract(eye).dot(forward) / towards;
		if (distance < 0)
			return null;
		Vec3 hit = eye.add(look.scale(distance)).subtract(center);
		return new double[] {hit.dot(right), hit.y};
	}

	/** Model rotation for something lying on the sheet, turned by {@code clockwise} quarter turns. */
	public Quaternionf rotation(int clockwise) {
		return new Quaternionf().rotateY((float) Math.atan2(-right.z, right.x))
			.rotateZ((float) (-Math.PI / 2 * clockwise));
	}
}
