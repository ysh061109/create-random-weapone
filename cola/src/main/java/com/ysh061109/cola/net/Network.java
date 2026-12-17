package com.ysh061109.cola.net;

import java.util.Optional;

import com.ysh061109.cola.ColaMod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(ColaMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	/** 서버 → 클라이언트: 탄산 게이지(0~1). */
	public record Gauge(float value) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Gauge.class, (p, buffer) -> buffer.writeFloat(p.value),
			buffer -> new Gauge(buffer.readFloat()), (p, context) -> {
				context.get().enqueueWork(() -> ClientGauge.value = p.value);
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void sendGauge(ServerPlayer player, float value) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Gauge(value));
	}
}
