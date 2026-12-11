package com.ysh061109.randomweapon.net;

import java.util.List;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.ysh061109.randomweapon.client.RouletteHud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> client: start the slot machine. Everything is decided on the server: {@code stops} holds what the
 * three reels stop on, spin after spin, and ends with three times the prize.
 */
public record SpinPacket(List<ResourceLocation> items, List<ResourceLocation> stops, int spinTicks,
	int intervalTicks, @Nullable Component label, int tier, boolean ticket) {

	/** Enchant spins carry the name to show; ammo spins do not. */
	public boolean isEnchant() {
		return label != null;
	}

	public ResourceLocation result() {
		return stops.get(stops.size() - 1);
	}

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeCollection(items, FriendlyByteBuf::writeResourceLocation);
		buffer.writeCollection(stops, FriendlyByteBuf::writeResourceLocation);
		buffer.writeVarInt(spinTicks);
		buffer.writeVarInt(intervalTicks);
		buffer.writeNullable(label, FriendlyByteBuf::writeComponent);
		buffer.writeVarInt(tier);
		buffer.writeBoolean(ticket);
	}

	public static SpinPacket decode(FriendlyByteBuf buffer) {
		return new SpinPacket(buffer.readList(FriendlyByteBuf::readResourceLocation),
			buffer.readList(FriendlyByteBuf::readResourceLocation), buffer.readVarInt(), buffer.readVarInt(),
			buffer.readNullable(FriendlyByteBuf::readComponent), buffer.readVarInt(), buffer.readBoolean());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(
			() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RouletteHud.start(this)));
		context.get().setPacketHandled(true);
	}
}
