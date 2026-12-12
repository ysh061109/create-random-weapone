package com.ysh061109.steamblaster;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Boxes that are not in the world but that players cannot walk through: they stand on them and bump into them.
 * The server and the owner's game both run {@link #resolve} on the player after each move, so they agree and
 * nothing in the map changes.
 */
public final class VirtualSolids {
	private static final Map<UUID, List<AABB>> SOLIDS = new HashMap<>();
	/** Walking into something this low steps up onto it, like a stair. */
	private static final double STEP = 0.6;

	private VirtualSolids() {}

	public static void set(UUID owner, List<AABB> boxes) {
		if (boxes.isEmpty())
			SOLIDS.remove(owner);
		else
			SOLIDS.put(owner, List.copyOf(boxes));
	}

	public static Map<UUID, List<AABB>> all() {
		return SOLIDS;
	}

	public static void clear() {
		SOLIDS.clear();
	}

	/** Pushes the player out of every box. Returns whether anything moved. */
	public static boolean resolve(Player player) {
		boolean moved = false;
		if (SOLIDS.isEmpty() || player.isSpectator())
			return false;
		for (List<AABB> boxes : SOLIDS.values())
			for (AABB solid : boxes) {
				AABB body = player.getBoundingBox();
				if (!body.intersects(solid))
					continue;
				Vec3 motion = player.getDeltaMovement();
				double up = solid.maxY - body.minY, down = body.maxY - solid.minY;
				double pushX = Math.min(body.maxX - solid.minX, solid.maxX - body.minX);
				double pushZ = Math.min(body.maxZ - solid.minZ, solid.maxZ - body.minZ);
				double x = player.getX(), y = player.getY(), z = player.getZ();
				if (up <= STEP && motion.y <= 0.2) { // standing on it
					y = solid.maxY;
					player.setOnGround(true);
					player.fallDistance = 0;
					player.setDeltaMovement(motion.x, Math.max(0, motion.y), motion.z);
				} else if (down <= 0.3 && motion.y >= 0) { // bumped a head
					y = solid.minY - body.getYsize();
					player.setDeltaMovement(motion.x, Math.min(0, motion.y), motion.z);
				} else if (pushX < pushZ) {
					x += body.getCenter().x < solid.getCenter().x ? -pushX : pushX;
					player.setDeltaMovement(0, motion.y, motion.z);
				} else {
					z += body.getCenter().z < solid.getCenter().z ? -pushZ : pushZ;
					player.setDeltaMovement(motion.x, motion.y, 0);
				}
				player.setPos(x, y, z);
				moved = true;
			}
		return moved;
	}
}
