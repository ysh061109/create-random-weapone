package com.ysh061109.wrenchpuzzle.net;

import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.client.ChargeMenuScreen;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> client: open the store-or-release menu, with what the player has right now: how many attacks are stored, and the storage cap (0 is unlimited).
 */
public record MenuPacket(int stored, int cap, int flags) {
	/** The menu's two picks (store = solve a puzzle and keep the attack, release = fire a kept one), as sent back in {@link Network.MenuAction}. */
	public static final int STORE = 0, RELEASE = 1, DRILL = 2, BULLDOZE = 3, SAW = 4;
	/** What the menu may offer: the gearbox and shaft for puzzles, a drill, a saw. */
	public static final int HAS_PARTS = 1, HAS_DRILL = 2, HAS_SAW = 4;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeVarInt(stored);
		buffer.writeVarInt(cap);
		buffer.writeVarInt(flags);
	}

	public static MenuPacket decode(FriendlyByteBuf buffer) {
		return new MenuPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ChargeMenuScreen.open(this)));
		context.get().setPacketHandled(true);
	}
}
