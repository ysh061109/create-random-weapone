package com.ysh061109.architect.net;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.ysh061109.architect.client.HologramClient;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Server -> everyone tracking the builder: the hologram of a structure being built. {@code SHOW} carries the cells,
 * their block states and the firing order once; {@code PROGRESS} only moves the count of blocks already landed;
 * {@code OFF} ends it. Cells are sent as flat x,y,z triples relative to {@code origin}; {@code states} gives each
 * cell's block as {@code id[prop=value,...]}; {@code order} lists cell indices in firing order.
 */
public record HologramPacket(int ownerId, int mode, double ox, double oy, double oz, int[] xyz, int[] order,
		String[] states, int built) {
	public static final int OFF = 0, SHOW = 1, PROGRESS = 2;
	private static final int MAX_CELLS = 8192;

	public void encode(FriendlyByteBuf buffer) {
		buffer.writeVarInt(ownerId);
		buffer.writeVarInt(mode);
		buffer.writeVarInt(built);
		if (mode == SHOW) {
			buffer.writeDouble(ox);
			buffer.writeDouble(oy);
			buffer.writeDouble(oz);
			buffer.writeVarInt(order.length);
			// each distinct block state is written once, and every cell refers to it by index
			Map<String, Integer> palette = new HashMap<>();
			List<String> entries = new ArrayList<>();
			int[] index = new int[states.length];
			for (int i = 0; i < states.length; i++) {
				index[i] = palette.computeIfAbsent(states[i], k -> {
					entries.add(k);
					return entries.size() - 1;
				});
			}
			buffer.writeVarInt(entries.size());
			for (String entry : entries)
				buffer.writeUtf(entry);
			for (int v : index)
				buffer.writeVarInt(v);
			for (int v : xyz)
				buffer.writeVarInt(v);
			for (int v : order)
				buffer.writeVarInt(v);
		}
	}

	public static HologramPacket decode(FriendlyByteBuf buffer) {
		int ownerId = buffer.readVarInt();
		int mode = buffer.readVarInt();
		int built = buffer.readVarInt();
		if (mode != SHOW)
			return new HologramPacket(ownerId, mode, 0, 0, 0, new int[0], new int[0], new String[0], built);
		double ox = buffer.readDouble(), oy = buffer.readDouble(), oz = buffer.readDouble();
		int count = Math.min(MAX_CELLS, buffer.readVarInt());
		int paletteSize = Math.min(MAX_CELLS, buffer.readVarInt());
		String[] palette = new String[paletteSize];
		for (int i = 0; i < paletteSize; i++)
			palette[i] = buffer.readUtf(512);
		String[] states = new String[count];
		for (int i = 0; i < count; i++) {
			int v = buffer.readVarInt();
			states[i] = v >= 0 && v < paletteSize ? palette[v] : "minecraft:light_gray_concrete";
		}
		int[] xyz = new int[count * 3];
		for (int i = 0; i < xyz.length; i++)
			xyz[i] = buffer.readVarInt();
		int[] order = new int[count];
		for (int i = 0; i < count; i++)
			order[i] = buffer.readVarInt();
		return new HologramPacket(ownerId, mode, ox, oy, oz, xyz, order, states, built);
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HologramClient.accept(this)));
		context.get().setPacketHandled(true);
	}
}
