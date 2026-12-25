package com.ysh061109.sapper.net;

import java.util.Optional;

import com.ysh061109.sapper.SapperMod;
import com.ysh061109.sapper.client.Hud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 서버 → 클라이언트: 쌓아 둔 개수, 다음 것이 차는 시간, 깔린 수(HUD 표시용). */
public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(SapperMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	public record Stock(int[] count, int[] recharge, int placed, int max) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Stock.class, (Stock p, FriendlyByteBuf b) -> {
			b.writeVarIntArray(p.count);
			b.writeVarIntArray(p.recharge);
			b.writeVarInt(p.placed);
			b.writeVarInt(p.max);
		}, b -> new Stock(b.readVarIntArray(16), b.readVarIntArray(16), b.readVarInt(), b.readVarInt()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
				() -> () -> Hud.stock(p.count, p.recharge, p.placed, p.max)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void stock(ServerPlayer player, int[] count, int[] wait, int placed, int max) {
		if (player.connection != null)
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Stock(count, wait, placed, max));
	}
}
