package com.ysh061109.architect.net;

import java.util.function.Supplier;

import com.ysh061109.architect.client.ShowcaseClient;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> everyone tracking the player: what a player's blueprint is showing above their head.
 * {@code choice} is -1 when there is none.
 */
public record ShowcasePacket(int entityId, int phase, String name, int choice) {
	public static final int CLOSED = 0, PREVIEW = 1, BUILDING = 2, CHOOSING = 3, CHOSEN = 4;
	private static final int MAX_NAME = 64;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeVarInt(entityId);
		buffer.writeVarInt(phase);
		buffer.writeUtf(name, MAX_NAME);
		buffer.writeVarInt(choice + 1);
	}

	public static ShowcasePacket decode(FriendlyByteBuf buffer) {
		return new ShowcasePacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(MAX_NAME), buffer.readVarInt() - 1);
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShowcaseClient.accept(this)));
		context.get().setPacketHandled(true);
	}
}
