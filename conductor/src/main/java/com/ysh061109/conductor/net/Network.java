package com.ysh061109.conductor.net;

import java.util.Optional;

import com.ysh061109.conductor.Conductor;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 서버가 클라이언트에게 "이 객차의 조종석으로 Create 조종 화면을 띄워라"를 알립니다. */
public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(Conductor.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	/** 서버 → 클라이언트: 객차 엔티티 번호와 그 안의 조종석 위치. */
	public record StartControls(int entityId, BlockPos controlsPos) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, StartControls.class, (StartControls p, FriendlyByteBuf buffer) -> {
			buffer.writeVarInt(p.entityId);
			buffer.writeBlockPos(p.controlsPos);
		}, buffer -> new StartControls(buffer.readVarInt(), buffer.readBlockPos()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
				() -> () -> com.ysh061109.conductor.client.ClientHandler.startControls(p.entityId, p.controlsPos)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void startControls(ServerPlayer player, int entityId, BlockPos controlsPos) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new StartControls(entityId, controlsPos));
	}
}
