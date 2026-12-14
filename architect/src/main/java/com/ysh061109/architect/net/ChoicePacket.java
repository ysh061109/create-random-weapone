package com.ysh061109.architect.net;

import java.util.function.Supplier;

import com.ysh061109.architect.Architects;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Client -> server: which of the three attacks the player picked. */
public record ChoicePacket(int choice) {
	public void encode(FriendlyByteBuf buffer) {
		buffer.writeVarInt(choice);
	}

	public static ChoicePacket decode(FriendlyByteBuf buffer) {
		return new ChoicePacket(buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		ServerPlayer player = context.get().getSender();
		context.get().enqueueWork(() -> {
			if (player != null && choice >= 0 && choice < Architects.Choice.values().length)
				Architects.choose(player, Architects.Choice.values()[choice]);
		});
		context.get().setPacketHandled(true);
	}
}
