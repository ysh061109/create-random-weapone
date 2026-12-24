package com.ysh061109.foreman.net;

import java.util.Optional;

import com.ysh061109.foreman.ForemanMod;
import com.ysh061109.foreman.Skill;
import com.ysh061109.foreman.client.BeltRider;
import com.ysh061109.foreman.client.Hud;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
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
		new ResourceLocation(ForemanMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	public record Cooldown(int skill, int ticks) {}

	/** 벨트가 플레이어를 이번 틱에 옮길 거리와, 가만히 있을 때 가운데로 모으는 거리. */
	public record Belt(double x, double z, double cx, double cz) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, Cooldown.class, (Cooldown p, FriendlyByteBuf b) -> {
			b.writeVarInt(p.skill);
			b.writeVarInt(p.ticks);
		}, b -> new Cooldown(b.readVarInt(), b.readVarInt()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Hud.cooldown(p.skill, p.ticks)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Belt.class, (Belt p, FriendlyByteBuf b) -> {
			b.writeDouble(p.x);
			b.writeDouble(p.z);
			b.writeDouble(p.cx);
			b.writeDouble(p.cz);
		}, b -> new Belt(b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble()), (p, context) -> {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
				() -> () -> BeltRider.ride(p.x, p.z, p.cx, p.cz)));
			context.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void belt(ServerPlayer player, Vec3 movement, Vec3 centering) {
		if (player.connection != null)
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Belt(movement.x, movement.z, centering.x, centering.z));
	}

	public static void cooldown(ServerPlayer player, Skill skill, int ticks) {
		if (player.connection != null)
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Cooldown(skill.ordinal(), ticks));
	}
}
