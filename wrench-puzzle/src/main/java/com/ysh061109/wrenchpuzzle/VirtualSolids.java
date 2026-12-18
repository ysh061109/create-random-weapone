package com.ysh061109.wrenchpuzzle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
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
		return resolve((Entity) player);
	}

	/**
	 * Arrows, potato cannon shots and every other thing that flies are stopped where they meet a box: they are
	 * checked along the whole path of the tick, so even a fast one cannot slip through. Everything else that is
	 * not a player (mobs, items, boats...) is pushed out of the box like a player is.
	 */
	public static int blockEntities(MinecraftServer server) {
		if (SOLIDS.isEmpty())
			return 0;
		int blocked = 0;
		for (ServerLevel level : server.getAllLevels())
			for (List<AABB> boxes : SOLIDS.values())
				for (AABB solid : boxes) {
					List<Entity> near = level.getEntitiesOfClass(Entity.class, solid.inflate(8),
						e -> !(e instanceof Player) && !(e instanceof Display) && !e.isSpectator() && !e.isRemoved() && !e.isPassenger());
					for (Entity entity : near) {
						if (entity instanceof Projectile) {
							double w = entity.getBbWidth() / 2 + 0.05, h = entity.getBbHeight();
							AABB reach = new AABB(solid.minX - w, solid.minY - h, solid.minZ - w, solid.maxX + w, solid.maxY + 0.05, solid.maxZ + w);
							Vec3 from = new Vec3(entity.xo, entity.yo, entity.zo), to = entity.position();
							Vec3 hit = reach.contains(to) ? to : reach.clip(from, to).orElse(null);
							if (hit == null)
								continue;
							level.sendParticles(ParticleTypes.CRIT, hit.x, hit.y + h / 2, hit.z, 6, 0.1, 0.1, 0.1, 0.15);
							level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.8f, 1.2f);
							entity.discard();
							blocked++;
						} else if (resolve(entity)) {
							blocked++;
						}
					}
				}
		return blocked;
	}

	public static boolean resolve(Entity player) {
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
