package com.ysh061109.architect.net;

import java.util.function.Supplier;

import com.ysh061109.architect.client.ChoiceScreen;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server -> client: the build is finished; show the three-way attack choice. */
public record StatePacket(int phase, int blockCount, int damage) {
	public void encode(FriendlyByteBuf buffer) {
		buffer.writeVarInt(phase);
		buffer.writeVarInt(blockCount);
		buffer.writeVarInt(damage);
	}

	public static StatePacket decode(FriendlyByteBuf buffer) {
		return new StatePacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ChoiceScreen.open(this)));
		context.get().setPacketHandled(true);
	}
}
