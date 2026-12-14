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
	private static final String VERSION = "1";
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
	}

	public static void sendTo(ServerPlayer player, StatePacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	public static void sendToServer(Object packet) {
		CHANNEL.sendToServer(packet);
	}
}
