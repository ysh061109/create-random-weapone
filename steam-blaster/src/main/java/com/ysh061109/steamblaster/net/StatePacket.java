package com.ysh061109.steamblaster.net;

import java.util.function.Supplier;

import com.ysh061109.steamblaster.client.BlasterHud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server -> client: everything the overlay shows. Radius and damage come in tenths. */
public record StatePacket(int phase, int ticksLeft, int ticksTotal, int built, int slots, int level, int streak,
	int hits, int hitsNeeded, int cooldown, int radius, int damage, int engines, int burners, int pumps) {
	public static final int RUNNING = 0, SUCCESS = 1, FAIL = 2;

	public void encode(FriendlyByteBuf buffer) {
		for (int value : new int[] {phase, ticksLeft, ticksTotal, built, slots, level, streak, hits, hitsNeeded,
			cooldown, radius, damage, engines, burners, pumps})
			buffer.writeVarInt(value);
	}

	public static StatePacket decode(FriendlyByteBuf buffer) {
		return new StatePacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(
			() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BlasterHud.update(this)));
		context.get().setPacketHandled(true);
	}
}
