package com.ysh061109.architect;

import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.ShowcasePacket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Server side of the showcase: tells everyone tracking a player what that player's blueprint is showing. */
public final class Showcases {
	private Showcases() {}

	public static void send(Player player, int phase, String name, int choice) {
		if (player instanceof ServerPlayer serverPlayer)
			Network.showcase(serverPlayer, new ShowcasePacket(serverPlayer.getId(), phase, name, choice));
	}
}
