package com.ysh061109.architect.net;

import java.util.function.Supplier;

import com.ysh061109.architect.Architects;
import com.ysh061109.architect.Config;
import com.ysh061109.architect.Schematics;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Client -> server: the raw bytes of the .nbt file the player picked, to build server-side. */
public record UploadPacket(byte[] data) {
	private static final int MAX_BYTES = 2 * 1024 * 1024;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeByteArray(data);
	}

	public static UploadPacket decode(FriendlyByteBuf buffer) {
		return new UploadPacket(buffer.readByteArray(MAX_BYTES));
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		ServerPlayer player = context.get().getSender();
		context.get().enqueueWork(() -> {
			if (player == null || data.length > MAX_BYTES)
				return;
			try {
				Architects.begin(player, Schematics.parse(data, Config.MAX_BLOCKS.get()));
			} catch (Exception e) {
				player.displayClientMessage(
					net.minecraft.network.chat.Component.translatable("architect.bad_file"), false);
			}
		});
		context.get().setPacketHandled(true);
	}
}
