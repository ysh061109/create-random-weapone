package com.ysh061109.architect.net;

import java.util.function.Supplier;

import com.ysh061109.architect.Architects;
import com.ysh061109.architect.Showcases;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Client -> server: the schematic the player is currently looking at in the picker ("" when closed). */
public record PreviewPacket(String name) {
	private static final int MAX_NAME = 64;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeUtf(name, MAX_NAME);
	}

	public static PreviewPacket decode(FriendlyByteBuf buffer) {
		return new PreviewPacket(buffer.readUtf(MAX_NAME));
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		ServerPlayer sender = context.get().getSender();
		context.get().enqueueWork(() -> {
			// once a build is running, the job owns the showcase
			if (sender == null || Architects.job(sender) != null)
				return;
			Showcases.send(sender, name.isEmpty() ? ShowcasePacket.CLOSED : ShowcasePacket.PREVIEW, name, -1);
		});
		context.get().setPacketHandled(true);
	}
}
