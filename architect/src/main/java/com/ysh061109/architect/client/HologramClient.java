package com.ysh061109.architect.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.net.HologramPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client state for the hologram of each structure being built, keyed by the builder's entity id. */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class HologramClient {
	/** One hologram: its cells, the order they land in, and how many have landed already. */
	static final class Holo {
		final double ox, oy, oz;
		final int[] xyz;
		final int[] order;
		final int height, minX, maxX, minZ, maxZ;
		/** Per cell: the boxes of its real outline, and its tint. */
		final AABB[][] boxes;
		final int[] tints;
		final Set<Long> occupied = new HashSet<>();
		int built;

		Holo(HologramPacket p) {
			this.ox = p.ox();
			this.oy = p.oy();
			this.oz = p.oz();
			this.xyz = p.xyz();
			this.order = p.order();
			int top = 0, x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
			for (int i = 0; i + 2 < xyz.length; i += 3) {
				int x = xyz[i], y = xyz[i + 1], z = xyz[i + 2];
				occupied.add(key(x, y, z));
				top = Math.max(top, y + 1);
				x0 = Math.min(x0, x);
				x1 = Math.max(x1, x + 1);
				z0 = Math.min(z0, z);
				z1 = Math.max(z1, z + 1);
			}
			int cells = xyz.length / 3;
			this.boxes = new AABB[cells][];
			this.tints = new int[cells];
			for (int i = 0; i < cells; i++) {
				String state = p.states()[i];
				boxes[i] = BlockShapes.boxes(state);
				tints[i] = BlockShapes.tint(state);
			}
			this.height = top;
			this.minX = x0 == Integer.MAX_VALUE ? 0 : x0;
			this.maxX = x1 == Integer.MIN_VALUE ? 0 : x1;
			this.minZ = z0 == Integer.MAX_VALUE ? 0 : z0;
			this.maxZ = z1 == Integer.MIN_VALUE ? 0 : z1;
			this.built = p.built();
		}

		/** Packs cell coordinates (relative to the origin) into one key for the occupancy set. */
		static long key(int x, int y, int z) {
			long bias = 1L << 20;
			return ((x + bias) << 42) | ((y + bias) << 21) | (z + bias);
		}
	}

	private static final Map<Integer, Holo> HOLOS = new HashMap<>();
	private static float age;

	private HologramClient() {}

	static Map<Integer, Holo> holos() {
		return HOLOS;
	}

	static float age() {
		return age;
	}

	public static void accept(HologramPacket packet) {
		switch (packet.mode()) {
			case HologramPacket.SHOW -> HOLOS.put(packet.ownerId(), new Holo(packet));
			case HologramPacket.PROGRESS -> {
				Holo holo = HOLOS.get(packet.ownerId());
				if (holo != null)
					holo.built = packet.built();
			}
			case HologramPacket.OFF -> HOLOS.remove(packet.ownerId());
			default -> { }
		}
	}

	@SubscribeEvent
	public static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		age++;
		if (Minecraft.getInstance().level == null)
			HOLOS.clear();
	}
}
