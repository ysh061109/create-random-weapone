package com.ysh061109.wrenchpuzzle.net;

import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.client.ChargeMenuScreen;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> client: open the store-or-release menu, with what the player has right now: whether a solved puzzle is
 * waiting, how many attacks are stored, and the storage cap (0 is unlimited).
 */
public record MenuPacket(boolean ready, int stored, int cap) {
	/** The menu's three picks, as sent back in {@link Network.MenuAction}. */
	public static final int STORE = 0, RELEASE = 1, START = 2;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeBoolean(ready);
		buffer.writeVarInt(stored);
		buffer.writeVarInt(cap);
	}

	public static MenuPacket decode(FriendlyByteBuf buffer) {
		return new MenuPacket(buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ChargeMenuScreen.open(this)));
		context.get().setPacketHandled(true);
	}
}
