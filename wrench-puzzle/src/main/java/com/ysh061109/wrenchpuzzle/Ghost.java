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

	private final Display entity;
	/** Block displays are drawn from their corner; item displays from their middle. */
	private final boolean block;
	private boolean flip;
	private Vector3f centre = new Vector3f();
	private float half;

	private Ghost(Display entity, boolean block) {
		this.entity = entity;
		this.block = block;
	}

	public static ItemStack item(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(id)));
	}

	/**
	 * An item, or a real block when the name looks like {@code block:create:gearbox[axis=z]}; either way the position
	 * is the middle of the thing.
	 */
	public static Ghost spawn(ServerLevel level, Vec3 pos, String item, Vector3f offset, Quaternionf rotation,
		Vector3f scale) {
		boolean block = item.startsWith("block:");
		Display entity = block ? new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level)
			: new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(pos);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity, block);
		ghost.remember(offset, scale);
		ghost.edit(tag -> {
			if (block)
				tag.put("block_state", blockState(item.substring(6)));
			else {
				tag.put("item", item(item).save(new CompoundTag()));
				tag.putString("item_display", "none");
			}
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", 15);
			tag.put("brightness", light);
			tag.putFloat("view_range", 4.0f); // seen from far away too, by everyone, not only the player who solves it
			tag.put("transformation", transformation(offset, rotation, scale, block));
		});
		level.addFreshEntity(entity);
		return ghost;
	}

	/** A floating text that always faces the viewer, e.g. the RPM above the creative motor. */
	public static Ghost label(ServerLevel level, Vec3 pos, String json, float scale) {
		Display entity = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
		entity.setPos(pos);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity, false);
		ghost.edit(tag -> {
			tag.putString("text", json);
			tag.putString("billboard", "center");
			tag.putInt("background", 0xC0101014);
			tag.putInt("line_width", 400);
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", 15);
			tag.put("brightness", light);
			tag.put("transformation", transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), false));
		});
		level.addFreshEntity(entity);
		return ghost;
	}

	/** Changes the text of a label made with {@link #label}. */
	public void setText(String json) {
		edit(tag -> tag.putString("text", json));
	}

	/** {@code create:gearbox[axis=z]} as a block state tag. */
	private static CompoundTag blockState(String text) {
		CompoundTag state = new CompoundTag();
		int open = text.indexOf('[');
		state.putString("Name", open < 0 ? text : text.substring(0, open));
		if (open >= 0) {
			CompoundTag props = new CompoundTag();
			for (String pair : text.substring(open + 1, text.length() - 1).split(",")) {
				String[] kv = pair.split("=");
				props.putString(kv[0], kv[1]);
			}
			state.put("Properties", props);
		}
		return state;
	}

	/** Glides to a new place and pose over the given number of ticks. */
	public void move(Vector3f offset, Quaternionf rotation, Vector3f scale, int ticks) {
		flip = !flip;
		remember(offset, scale);
		edit(tag -> {
			tag.put("transformation", transformation(offset, rotation, scale, block));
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

	public Display entity() {
		return entity;
	}

	private void edit(java.util.function.Consumer<CompoundTag> change) {
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		change.accept(tag);
		entity.load(tag);
	}

	private static CompoundTag transformation(Vector3f offset, Quaternionf rotation, Vector3f scale, boolean block) {
		if (block) // from the corner: shift by half the size, turned, so that the middle stays where it is
			offset = new Vector3f(offset).sub(new Vector3f(scale).mul(0.5f).rotate(rotation));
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
