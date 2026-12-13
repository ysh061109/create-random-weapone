package com.ysh061109.wrenchpuzzle.net;

import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.client.PuzzleHud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> client: how many solved puzzles are banked, and the countdown while one is winding up to launch.
 * Sent independently of {@link StatePacket}, since banked attacks exist whether or not a puzzle is running.
 */
public record ChargesPacket(int count, int cap, int pendingTicksLeft, int pendingTotalTicks) {
	public void encode(FriendlyByteBuf buffer) {
		for (int value : new int[] {count, cap, pendingTicksLeft, pendingTotalTicks})
			buffer.writeVarInt(value);
	}

	public static ChargesPacket decode(FriendlyByteBuf buffer) {
		return new ChargesPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(
			() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PuzzleHud.updateCharges(this)));
		context.get().setPacketHandled(true);
	}
}
