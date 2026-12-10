package com.ysh061109.randomweapon.net;

import java.util.List;
import java.util.function.Supplier;

import com.ysh061109.randomweapon.client.RouletteHud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server -> client: start the slot machine. The result is decided on the server. */
public record SpinPacket(List<ResourceLocation> items, ResourceLocation result, int spinTicks, int intervalTicks) {

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeCollection(items, FriendlyByteBuf::writeResourceLocation);
		buffer.writeResourceLocation(result);
		buffer.writeVarInt(spinTicks);
		buffer.writeVarInt(intervalTicks);
	}

	public static SpinPacket decode(FriendlyByteBuf buffer) {
		return new SpinPacket(buffer.readList(FriendlyByteBuf::readResourceLocation), buffer.readResourceLocation(),
			buffer.readVarInt(), buffer.readVarInt());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(
			() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RouletteHud.start(this)));
		context.get().setPacketHandled(true);
	}
}
