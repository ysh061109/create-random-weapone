package com.ysh061109.stoker.net;

import java.util.Optional;

import com.ysh061109.stoker.StokerMod;
import com.ysh061109.stoker.client.Hud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 서버 → 클라이언트: 대기시간과 초가열 시간(HUD 표시용). */
public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(StokerMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	/** index가 스킬 수와 같으면 초가열 시간입니다. */
	public record Timer(int index, int ticks) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Timer.class, (Timer p, FriendlyByteBuf b) -> {
			b.writeVarInt(p.index);
			b.writeVarInt(p.ticks);
		}, b -> new Timer(b.readVarInt(), b.readVarInt()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Hud.timer(p.index, p.ticks)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void timer(ServerPlayer player, int index, int ticks) {
		if (player.connection != null)
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Timer(index, ticks));
	}
}
