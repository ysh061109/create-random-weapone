package com.ysh061109.wrenchpuzzle;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A virtual part: an item display entity. Everyone sees it, nothing can touch it. Its settings are only
 * reachable through the save format, so that is how they are written.
 */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID)
public final class Ghost {
	private static final String TAG = "wrenchpuzzle_ghost";

	private final Display.ItemDisplay entity;
	private boolean flip;
	private Vector3f centre = new Vector3f();
	private float half;

	private Ghost(Display.ItemDisplay entity) {
		this.entity = entity;
	}

	public static ItemStack item(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(id)));
	}

	public static Ghost spawn(ServerLevel level, Vec3 pos, String item, Vector3f offset, Quaternionf rotation,
		Vector3f scale) {
		Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(pos);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity);
		ghost.remember(offset, scale);
		ghost.edit(tag -> {
			tag.put("item", item(item).save(new CompoundTag()));
			tag.putString("item_display", "none");
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", 15);
			tag.put("brightness", light);
			tag.put("transformation", transformation(offset, rotation, scale));
		});
		level.addFreshEntity(entity);
		return ghost;
	}

	/** Glides to a new place and pose over the given number of ticks. */
	public void move(Vector3f offset, Quaternionf rotation, Vector3f scale, int ticks) {
		flip = !flip;
		remember(offset, scale);
		edit(tag -> {
			tag.put("transformation", transformation(offset, rotation, scale));
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", flip ? -1 : 0); // a new value restarts the glide
		});
	}

	private void remember(Vector3f offset, Vector3f scale) {
		centre = new Vector3f(offset);
		half = Math.max(scale.x, Math.max(scale.y, scale.z)) * 0.45f;
	}

	/** The box that stops players, or null for something too small to matter. */
	public net.minecraft.world.phys.AABB solid() {
		if (half < 0.08f)
			return null;
		net.minecraft.world.phys.Vec3 at = entity.position().add(centre.x, centre.y, centre.z);
		return new net.minecraft.world.phys.AABB(at.x - half, at.y - half, at.z - half, at.x + half, at.y + half,
			at.z + half);
	}

	/** An outline in the given colour, or none for 0. */
	public void glow(int color) {
		edit(tag -> {
			tag.putBoolean("Glowing", color != 0);
			tag.putInt("glow_color_override", color == 0 ? -1 : color);
		});
		entity.setGlowingTag(color != 0);
	}

	public void remove() {
		entity.discard();
	}

	public Display.ItemDisplay entity() {
		return entity;
	}

	private void edit(java.util.function.Consumer<CompoundTag> change) {
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		change.accept(tag);
		entity.load(tag);
	}

	private static CompoundTag transformation(Vector3f offset, Quaternionf rotation, Vector3f scale) {
		CompoundTag tag = new CompoundTag();
		tag.put("translation", floats(offset.x, offset.y, offset.z));
		tag.put("left_rotation", floats(rotation.x, rotation.y, rotation.z, rotation.w));
		tag.put("scale", floats(scale.x, scale.y, scale.z));
		tag.put("right_rotation", floats(0, 0, 0, 1));
		return tag;
	}

	private static ListTag floats(float... values) {
		ListTag list = new ListTag();
		for (float value : values)
			list.add(FloatTag.valueOf(value));
		return list;
	}

	/** Left over from a crash: gone when the chunk loads again. */
	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (event.loadedFromDisk() && event.getEntity().getPersistentData().getBoolean(TAG))
			event.setCanceled(true);
	}
}
