package com.ysh061109.smith.net;

import java.util.function.Supplier;

import com.ysh061109.smith.SmithMod;
import com.ysh061109.smith.item.BenchItem;
import com.ysh061109.smith.item.ForgedWeapon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 다른 플레이어에게도 휘두르기·스킬 연출이 보이도록 하는 통신.
 * 내가 휘두르면 서버가 주변 플레이어에게 그 동작 번호를 알려 주고, 받은 쪽은 그 자리에 같은 궤적을 그립니다.
 */
public final class Net {
	private static final String VERSION = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(SmithMod.ID, "main"),
		() -> VERSION, VERSION::equals, VERSION::equals);

	private Net() {}

	public static void register() {
		CHANNEL.registerMessage(0, Swing.class, Swing::encode, Swing::decode, Swing::handle, java.util.Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(1, Remote.class, Remote::encode, Remote::decode, Remote::handle, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	/** 내 동작(클라이언트 → 서버). */
	public record Swing(int kind) {
		static void encode(Swing m, FriendlyByteBuf buf) {
			buf.writeVarInt(m.kind);
		}

		static Swing decode(FriendlyByteBuf buf) {
			return new Swing(buf.readVarInt());
		}

		static void handle(Swing m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> {
				ServerPlayer sender = ctx.get().getSender();
				if (sender == null || !holdsSmith(sender))
					return;
				CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> sender), new Remote(sender.getId(), Math.floorMod(m.kind, 8)));
			});
			ctx.get().setPacketHandled(true);
		}
	}

	/** 다른 플레이어의 동작(서버 → 주변 클라이언트). */
	public record Remote(int id, int kind) {
		static void encode(Remote m, FriendlyByteBuf buf) {
			buf.writeVarInt(m.id);
			buf.writeVarInt(m.kind);
		}

		static Remote decode(FriendlyByteBuf buf) {
			return new Remote(buf.readVarInt(), buf.readVarInt());
		}

		static void handle(Remote m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
				() -> () -> com.ysh061109.smith.client.Feel.remoteTask(m.id, m.kind)));
			ctx.get().setPacketHandled(true);
		}
	}

	private static boolean holdsSmith(ServerPlayer p) {
		var item = p.getMainHandItem().getItem();
		return item instanceof ForgedWeapon || item instanceof BenchItem;
	}
}
