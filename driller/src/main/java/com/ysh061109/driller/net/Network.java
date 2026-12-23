package com.ysh061109.driller.net;

import java.util.Optional;

import com.ysh061109.driller.DrillerMod;
import com.ysh061109.driller.Skill;
import com.ysh061109.driller.Skills;
import com.ysh061109.driller.client.SkillScreen;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 서버 → 클라이언트: 메뉴 열기. 클라이언트 → 서버: 고른 스킬. */
public final class Network {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(DrillerMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	public record OpenMenu(int flags) {}

	public record Pick(int skill) {}

	private Network() {}

	public static void register() {
		CHANNEL.registerMessage(0, OpenMenu.class, (OpenMenu p, FriendlyByteBuf b) -> b.writeVarInt(p.flags),
			b -> new OpenMenu(b.readVarInt()), (p, context) -> {
				context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkillScreen.open(p.flags)));
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Pick.class, (Pick p, FriendlyByteBuf b) -> b.writeVarInt(p.skill),
			b -> new Pick(b.readVarInt()), (p, context) -> {
				ServerPlayer player = context.get().getSender();
				context.get().enqueueWork(() -> {
					if (player != null && p.skill >= 0 && p.skill < Skill.values().length)
						Skills.use(player, Skill.values()[p.skill]);
				});
				context.get().setPacketHandled(true);
			}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	public static void openMenu(ServerPlayer player, int flags) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenMenu(flags));
	}

	public static void pick(Skill skill) {
		CHANNEL.sendToServer(new Pick(skill.ordinal()));
	}
}
