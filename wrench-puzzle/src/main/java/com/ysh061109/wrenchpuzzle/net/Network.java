package com.ysh061109.wrenchpuzzle.net;

import java.util.Optional;

import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(WrenchPuzzle.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	/** Client -> server: the use key went down while solving. */
	public record Click(float yRot, float xRot, boolean sneaking) {}

	/** Client -> server: the use key went up again after this many ticks. */
	public record Release(int heldTicks) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, StatePacket.class, StatePacket::encode, StatePacket::decode, StatePacket::handle,
			Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Click.class, (Click p, FriendlyByteBuf buffer) -> {
			buffer.writeFloat(p.yRot);
			buffer.writeFloat(p.xRot);
			buffer.writeBoolean(p.sneaking);
		}, buffer -> new Click(buffer.readFloat(), buffer.readFloat(), buffer.readBoolean()), (p, context) -> {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> Puzzles.click(player, p.yRot, p.xRot, p.sneaking));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, Release.class, (p, buffer) -> buffer.writeVarInt(p.heldTicks),
			buffer -> new Release(buffer.readVarInt()), (p, context) -> {
				ServerPlayer player = context.get().getSender();
				context.get().enqueueWork(() -> Puzzles.release(player, p.heldTicks));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	public static void sendTo(ServerPlayer player, StatePacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	public static void sendToServer(Object packet) {
		CHANNEL.sendToServer(packet);
	}
}
