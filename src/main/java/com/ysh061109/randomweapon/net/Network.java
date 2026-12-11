package com.ysh061109.randomweapon.net;

import java.util.Optional;

import com.ysh061109.randomweapon.RandomWeapon;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
	private static final String VERSION = "4";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(RandomWeapon.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, SpinPacket.class, SpinPacket::encode, SpinPacket::decode, SpinPacket::handle,
			Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void sendTo(ServerPlayer player, SpinPacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}
}
