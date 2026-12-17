package com.ysh061109.architect;

import java.util.Map;
import java.util.function.Consumer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A virtual block: a block display entity drawn with a real blockstate. Everyone sees it, nothing can touch it.
 * Used both for the cyan hologram look and, once "built", for the solid look of the finished structure.
 */
@Mod.EventBusSubscriber(modid = Architect.ID)
public final class Ghost {
	/** Marks every virtual entity this mod spawns, so leftovers from a crash can be removed on load. */
	static final String TAG = "architect_ghost";

	private final Display.BlockDisplay entity;
	private boolean flip;

	private Ghost(Display.BlockDisplay entity) {
		this.entity = entity;
	}

	/** A real block, drawn at a position (the block's own corner, like a normal block) as a block display. */
	public static Ghost spawn(ServerLevel level, Vec3 corner, String block, Map<String, String> props) {
		Display.BlockDisplay entity = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
		entity.setPos(corner);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity);
		ghost.edit(tag -> {
			CompoundTag state = new CompoundTag();
			state.putString("Name", block);
			if (props != null && !props.isEmpty()) {
				CompoundTag values = new CompoundTag();
				props.forEach(values::putString);
				state.put("Properties", values);
			}
			tag.put("block_state", state);
			tag.put("transformation", transformation(new Vector3f(), new Quaternionf(), 1f));
			tag.putFloat("view_range", 4f); // 멀리 날아가도 사라지지 않게 보이는 거리를 넓혀 둡니다
		});
		level.addFreshEntity(entity);
		return ghost;
	}

	/** The faint cyan outline before it's built; off again once the real thing appears. */
	public void hologram(boolean on) {
		edit(tag -> {
			tag.putBoolean("Glowing", on);
			tag.putInt("glow_color_override", on ? 0x50C8FF : -1);
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", on ? 15 : 0);
			tag.put("brightness", light);
		});
		entity.setGlowingTag(on);
	}

	/** A short pulse to mark the moment a block is actually laid down. */
	public void built(int ticks) {
		flip = !flip;
		edit(tag -> {
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", flip ? -1 : 0);
		});
		hologram(false);
	}

	/** Moves the block; used for the projectile in flight (the display interpolates between positions). */
	public void move(Vec3 pos) {
		entity.setPos(pos);
	}

	/** Changes how big the block is drawn, without moving it. */
	public void resize(float size) {
		edit(tag -> {
			tag.put("transformation", transformation(new Vector3f(), new Quaternionf(), size));
			tag.putInt("teleport_duration", 1);
		});
	}

	/**
	 * Draws the block at {@code size} and turns it about its own middle. The entity's position is the block's corner,
	 * so the transform moves the rotation pivot back to the centre of the block.
	 */
	public void spin(float size, float rotX, float rotY) {
		Quaternionf rotation = new Quaternionf().rotationY(rotY).rotateX(rotX);
		Vector3f centre = new Vector3f(0.5f, 0.5f, 0.5f);
		Vector3f translation = new Vector3f(centre).sub(rotation.transform(new Vector3f(centre).mul(size)));
		edit(tag -> {
			tag.put("transformation", transformation(translation, rotation, size));
			tag.putInt("teleport_duration", 1);
		});
	}

	/**
	 * Starts a glide: over {@code ticks} the block slides by {@code offset} from where its entity stands, scales and turns
	 * about its middle, all animated by the client from this one update. Moving blocks this way costs a single update per
	 * stretch instead of one per tick, which is what keeps big blueprints and multiplayer smooth.
	 */
	public void glide(Vector3f offset, float size, float rotX, float rotY, int ticks) {
		Quaternionf rotation = new Quaternionf().rotationY(rotY).rotateX(rotX);
		Vector3f centre = new Vector3f(0.5f, 0.5f, 0.5f);
		Vector3f translation = new Vector3f(centre).sub(rotation.transform(new Vector3f(centre).mul(size))).add(offset);
		edit(tag -> {
			tag.put("transformation", transformation(translation, rotation, size));
			tag.putInt("interpolation_duration", Math.max(0, ticks));
			tag.putInt("start_interpolation", 0);
		});
	}

	public void remove() {
		entity.discard();
	}

	public Display.BlockDisplay entity() {
		return entity;
	}

	private void edit(Consumer<CompoundTag> change) {
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		change.accept(tag);
		entity.load(tag);
	}

	static CompoundTag transformation(Vector3f translation, Quaternionf rotation, float size) {
		CompoundTag tag = new CompoundTag();
		tag.put("translation", floats(translation.x, translation.y, translation.z));
		tag.put("left_rotation", floats(rotation.x, rotation.y, rotation.z, rotation.w));
		tag.put("scale", floats(size, size, size));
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
