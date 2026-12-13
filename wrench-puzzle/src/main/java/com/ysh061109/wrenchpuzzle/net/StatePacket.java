package com.ysh061109.wrenchpuzzle.net;

import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.client.PuzzleHud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server -> client: everything the overlay shows. */
public record StatePacket(int phase, int type, int size, int ticksLeft, int ticksTotal, int hits, int hitsNeeded,
	int round, int rounds, int target, int tolerance, int grabbed, int cooldown, int streak,
	int direction) {
	public static final int RUNNING = 0, SUCCESS = 1, FAIL = 2;

	public void encode(FriendlyByteBuf buffer) {
		for (int value : new int[] {phase, type, size, ticksLeft, ticksTotal, hits, hitsNeeded, round, rounds, target,
			tolerance, grabbed, cooldown, streak, direction})
			buffer.writeVarInt(value);
	}

	public static StatePacket decode(FriendlyByteBuf buffer) {
		return new StatePacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
			buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
			buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(
			() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PuzzleHud.update(this)));
		context.get().setPacketHandled(true);
	}
}
