package com.ysh061109.wrenchpuzzle.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.VirtualSolids;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
	private static final String VERSION = "6"; // 6: the menu has two picks, store (starts a puzzle) and release
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(WrenchPuzzle.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	/** Client -> server: the use key went down while solving. */
	public record Click(float yRot, float xRot, boolean sneaking) {}

	/** Client -> server: the use key went up again after this many ticks. */
	public record Release(int value, int row) {}

	/** Client -> server: the pick in the store-or-release menu (see {@link MenuPacket}). */
	public record MenuAction(int action) {}

	/** Server -> client: the virtual boxes of one player (none: they are gone). */
	public record Solids(UUID owner, List<AABB> boxes) {}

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
		CHANNEL.registerMessage(2, Release.class, (p, buffer) -> { buffer.writeVarInt(p.value); buffer.writeVarInt(p.row); },
			buffer -> new Release(buffer.readVarInt(), buffer.readVarInt()), (p, context) -> {
				ServerPlayer player = context.get().getSender();
				context.get().enqueueWork(() -> Puzzles.release(player, p.value, p.row));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, Solids.class, (Solids p, FriendlyByteBuf buffer) -> {
			buffer.writeUUID(p.owner);
			buffer.writeVarInt(p.boxes.size());
			for (AABB box : p.boxes)
				for (double value : new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ})
					buffer.writeDouble(value);
		}, buffer -> {
			UUID owner = buffer.readUUID();
			List<AABB> boxes = new ArrayList<>();
			for (int i = buffer.readVarInt(); i > 0; i--)
				boxes.add(new AABB(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
					buffer.readDouble(), buffer.readDouble()));
			return new Solids(owner, boxes);
		}, (p, context) -> {
			context.get().enqueueWork(() -> VirtualSolids.set(p.owner, p.boxes));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(4, ChargesPacket.class, ChargesPacket::encode, ChargesPacket::decode,
			ChargesPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(5, MenuPacket.class, MenuPacket::encode, MenuPacket::decode, MenuPacket::handle,
			Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(6, MenuAction.class, (MenuAction p, FriendlyByteBuf buffer) -> buffer.writeVarInt(p.action),
			buffer -> new MenuAction(buffer.readVarInt()), (p, context) -> {
				ServerPlayer player = context.get().getSender();
				context.get().enqueueWork(() -> Puzzles.menuAction(player, p.action));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	/** Everyone in the dimension needs the boxes, to bump into them too. */
	public static void sendSolids(ServerLevel level, UUID owner, List<AABB> boxes) {
		CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), new Solids(owner, boxes));
	}

	/** A player who just joined learns about the boxes that are already standing. */
	public static void sendAllSolids(ServerPlayer player) {
		VirtualSolids.all().forEach(
			(owner, boxes) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Solids(owner, boxes)));
	}

	public static void sendTo(ServerPlayer player, StatePacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	public static void sendTo(ServerPlayer player, ChargesPacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	public static void sendTo(ServerPlayer player, MenuPacket packet) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
	}

	public static void sendToServer(Object packet) {
		CHANNEL.sendToServer(packet);
	}
}
