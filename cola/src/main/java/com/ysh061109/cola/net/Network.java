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

	/** 서버 → 클라이언트: 입에서 뿜는 거품 줄기(위치, 방향, 세기). */
	public record Jet(double x, double y, double z, float dx, float dy, float dz, float power) {}

	/** 서버 → 클라이언트: 간헐천이나 폭발(위치, 세기 0~1, 처음 터지는 순간인지). */
	public record Column(double x, double y, double z, float strength, boolean blast) {}

	/** 서버 → 클라이언트: 탄산 게이지(0~1). */
	public record Gauge(float value) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Gauge.class, (p, buffer) -> buffer.writeFloat(p.value),
			buffer -> new Gauge(buffer.readFloat()), (p, context) -> {
				context.get().enqueueWork(() -> ClientGauge.value = p.value);
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Jet.class, (p, b) -> {
			b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z);
			b.writeFloat(p.dx); b.writeFloat(p.dy); b.writeFloat(p.dz); b.writeFloat(p.power);
		}, b -> new Jet(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()),
			(p, context) -> {
				context.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
					() -> () -> com.ysh061109.cola.client.ClientFx.jet(p)));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(2, Column.class, (p, b) -> {
			b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeFloat(p.strength); b.writeBoolean(p.blast);
		}, b -> new Column(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readBoolean()),
			(p, context) -> {
				context.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
					() -> () -> com.ysh061109.cola.client.ClientFx.column(p)));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	/** 근처(64칸 안)에 있는 모두에게 보냅니다. */
	public static void near(net.minecraft.server.level.ServerLevel level, double x, double y, double z, Object packet) {
		CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, 64, level.dimension())), packet);
	}

	public static void sendGauge(ServerPlayer player, float value) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Gauge(value));
	}
}
