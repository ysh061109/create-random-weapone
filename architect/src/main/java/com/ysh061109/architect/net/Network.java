package com.ysh061109.architect.net;

import java.util.Optional;

import com.ysh061109.architect.Architect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
	private static final String VERSION = "2"; // 2: holograms carry block states
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(Architect.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, UploadPacket.class, UploadPacket::encode, UploadPacket::decode,
			UploadPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(1, StatePacket.class, StatePacket::encode, StatePacket::decode,
			StatePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(2, ChoicePacket.class, ChoicePacket::encode, ChoicePacket::decode,
			ChoicePacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, PreviewPacket.class, PreviewPacket::encode, PreviewPacket::decode,
			PreviewPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(4, ShowcasePacket.class, ShowcasePacket::encode, ShowcasePacket::decode,
			ShowcasePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(5, HologramPacket.class, HologramPacket::encode, HologramPacket::decode,
			HologramPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void sendTo(ServerPlayer player, StatePacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	/** Everyone currently seeing this player, plus the player themselves. */
	public static void showcase(ServerPlayer player, ShowcasePacket packet) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
	}

	/** Everyone currently seeing this player's build, plus the builder. */
	public static void hologram(ServerPlayer player, HologramPacket packet) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
	}

	public static void sendToServer(Object packet) {
		CHANNEL.sendToServer(packet);
	}
}
