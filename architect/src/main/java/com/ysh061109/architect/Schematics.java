package com.ysh061109.architect;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads the vanilla structure-NBT format (the same one Create's own schematics and structure blocks use) by
 * hand, rather than through {@code StructureTemplate}, so a block from any mod -- installed or not -- can still
 * be read and, if it's not actually available, swapped for a stand-in instead of failing the whole file.
 */
public final class Schematics {
	private static final String FALLBACK_BLOCK = "minecraft:light_gray_concrete";

	private Schematics() {}

	public static boolean isRegistered(String blockId) {
		return BuiltInRegistries.BLOCK.containsKey(new ResourceLocation(blockId));
	}

	public static Schem parse(byte[] raw, int maxBlocks) throws IOException {
		CompoundTag root;
		try (ByteArrayInputStream in = new ByteArrayInputStream(raw)) {
			root = NbtIo.readCompressed(in);
		}
		var size = root.getList("size", Tag.TAG_INT);
		if (size.size() != 3)
			throw new IOException("no size list");
		int sizeX = size.getInt(0), sizeY = size.getInt(1), sizeZ = size.getInt(2);

		var paletteList = root.contains("palette") ? root.getList("palette", Tag.TAG_COMPOUND)
			: root.getList("palettes", Tag.TAG_LIST).isEmpty() ? null
				: root.getList("palettes", Tag.TAG_LIST).getList(0);
		if (paletteList == null)
			throw new IOException("no palette");
		List<String> blocks = new ArrayList<>();
		List<Map<String, String>> propsList = new ArrayList<>();
		for (int i = 0; i < paletteList.size(); i++) {
			CompoundTag entry = paletteList.getCompound(i);
			blocks.add(entry.getString("Name"));
			Map<String, String> props = new HashMap<>();
			if (entry.contains("Properties")) {
				CompoundTag values = entry.getCompound("Properties");
				for (String key : values.getAllKeys())
					props.put(key, values.getString(key));
			}
			propsList.add(props);
		}

		var blocksList = root.getList("blocks", Tag.TAG_COMPOUND);
		List<Schem.Cell> cells = new ArrayList<>();
		int fallback = 0;
		Map<String, Integer> sources = new TreeMap<>();
		for (int i = 0; i < blocksList.size(); i++) {
			CompoundTag entry = blocksList.getCompound(i);
			var pos = entry.getList("pos", Tag.TAG_INT);
			int state = entry.getInt("state");
			if (state < 0 || state >= blocks.size())
				continue;
			String block = blocks.get(state);
			if (block.equals("minecraft:air") || block.equals("minecraft:cave_air") || block.equals("minecraft:void_air"))
				continue;
			if (!BuiltInRegistries.BLOCK.containsKey(new ResourceLocation(block))) {
				block = FALLBACK_BLOCK;
				fallback++;
			}
			cells.add(new Schem.Cell(pos.getInt(0), pos.getInt(1), pos.getInt(2), block, propsList.get(state)));
		}

		int original = cells.size();
		if (cells.size() > maxBlocks) {
			// closest to the structure's own corner first, so a trim still reads as a smaller, intact build
			cells.sort((a, b) -> Integer.compare(a.x() * a.x() + a.y() * a.y() + a.z() * a.z(),
				b.x() * b.x() + b.y() * b.y() + b.z() * b.z()));
			cells = new ArrayList<>(cells.subList(0, maxBlocks));
		}
		return new Schem(sizeX, sizeY, sizeZ, cells, original, fallback, sources);
	}
}
