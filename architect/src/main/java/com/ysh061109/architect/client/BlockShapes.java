package com.ysh061109.architect.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

/**
 * The real outline of each block a hologram shows: a stair is a stair, a slab is a slab. Shapes are worked out from
 * the block state once and remembered, so a structure with a thousand cells only resolves its handful of kinds.
 */
final class BlockShapes {
	private static final AABB FULL = new AABB(0, 0, 0, 1, 1, 1);
	/** Four hues a block kind can take in the hologram, so different blocks read apart at a glance. */
	private static final int[] TINTS = {0x6FE8FF, 0x7FFFD4, 0x8AB8FF, 0xD6F6FF};
	private static final Map<String, AABB[]> SHAPES = new HashMap<>();

	private BlockShapes() {}

	/** The boxes making up a block's outline, in block-local coordinates (0..1). */
	static AABB[] boxes(String state) {
		return SHAPES.computeIfAbsent(state, BlockShapes::resolve);
	}

	/** A tint for the block kind (not its properties), so every stair in a build shares one colour. */
	static int tint(String state) {
		int bracket = state.indexOf('[');
		String id = bracket < 0 ? state : state.substring(0, bracket);
		return TINTS[Math.floorMod(id.hashCode(), TINTS.length)];
	}

	private static AABB[] resolve(String text) {
		try {
			BlockState state = parse(text);
			var shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			if (shape.isEmpty())
				return new AABB[] {FULL};
			return shape.toAabbs().toArray(new AABB[0]);
		} catch (RuntimeException e) {
			return new AABB[] {FULL}; // a block that won't report its shape without a world is drawn as a cube
		}
	}

	/** Reads {@code id[prop=value,...]} back into a block state; unknown properties are ignored. */
	static BlockState parse(String text) {
		int bracket = text.indexOf('[');
		String id = bracket < 0 ? text : text.substring(0, bracket);
		Block block = BuiltInRegistries.BLOCK.get(new ResourceLocation(id));
		BlockState state = block.defaultBlockState();
		if (bracket < 0)
			return state;
		for (String pair : text.substring(bracket + 1, text.length() - 1).split(",")) {
			int eq = pair.indexOf('=');
			if (eq < 0)
				continue;
			Property<?> property = state.getBlock().getStateDefinition().getProperty(pair.substring(0, eq));
			if (property != null)
				state = withValue(state, property, pair.substring(eq + 1));
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}
}
