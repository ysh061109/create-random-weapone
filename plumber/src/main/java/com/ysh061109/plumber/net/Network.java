package com.ysh061109.plumber.net;

import java.util.Optional;

import com.ysh061109.plumber.PlumberMod;
import com.ysh061109.plumber.Skill;
import com.ysh061109.plumber.client.Hud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 서버 → 클라이언트: 대기시간(HUD 표시용). */
public final class Network {
	private static final String VERSION = "2";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(PlumberMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	public record Cooldown(int skill, int ticks, int spray) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Cooldown.class, (Cooldown p, FriendlyByteBuf b) -> {
			b.writeVarInt(p.skill);
			b.writeVarInt(p.ticks);
			b.writeVarInt(p.spray);
		}, b -> new Cooldown(b.readVarInt(), b.readVarInt(), b.readVarInt()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Hud.cooldown(p.skill, p.ticks, p.spray)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void cooldown(ServerPlayer player, Skill skill, int ticks, int spray) {
		if (player.connection != null)
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Cooldown(skill.ordinal(), ticks, spray));
	}
}
