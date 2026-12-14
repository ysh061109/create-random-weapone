package com.ysh061109.architect;

import com.ysh061109.architect.net.HologramPacket;
import com.ysh061109.architect.net.Network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Server side of the hologram: sends a structure's outline to everyone tracking the builder. */
public final class Holograms {
	private Holograms() {}

	public static void show(Player player, Vec3 origin, Schem schem, int[] order) {
		if (!(player instanceof ServerPlayer serverPlayer))
			return;
		int n = schem.cells().size();
		int[] xyz = new int[n * 3];
		for (int i = 0; i < n; i++) {
			Schem.Cell cell = schem.cells().get(i);
			xyz[3 * i] = cell.x();
			xyz[3 * i + 1] = cell.y();
			xyz[3 * i + 2] = cell.z();
		}
		Network.hologram(serverPlayer, new HologramPacket(serverPlayer.getId(), HologramPacket.SHOW,
			origin.x, origin.y, origin.z, xyz, order, 0));
	}

	public static void progress(Player player, int built) {
		if (player instanceof ServerPlayer serverPlayer)
			Network.hologram(serverPlayer, new HologramPacket(serverPlayer.getId(), HologramPacket.PROGRESS,
				0, 0, 0, new int[0], new int[0], built));
	}

	public static void off(Player player) {
		if (player instanceof ServerPlayer serverPlayer)
			Network.hologram(serverPlayer, new HologramPacket(serverPlayer.getId(), HologramPacket.OFF,
				0, 0, 0, new int[0], new int[0], 0));
	}
}
