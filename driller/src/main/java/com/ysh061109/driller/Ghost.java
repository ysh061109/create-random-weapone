package com.ysh061109.driller;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 스킬에서 날아다니는 드릴과 톱날: 아이템 디스플레이 엔티티. 모두가 보고, 아무것도 닿지 못합니다.
 * 설정은 저장 형식으로만 바꿀 수 있어서 NBT로 씁니다.
 */
public final class Ghost {
	private static final String TAG = "driller_ghost";

	private final Display entity;
	private boolean flip;

	private Ghost(Display entity) {
		this.entity = entity;
	}

	public static Ghost spawn(ServerLevel level, Vec3 pos, ItemStack stack, Quaternionf rotation, float scale) {
		Display entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(pos);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity);
		ghost.edit(tag -> {
			tag.put("item", stack.save(new CompoundTag()));
			tag.putString("item_display", "none");
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", 15);
			tag.put("brightness", light);
			tag.putFloat("view_range", 4.0f); // 멀리서도, 모든 플레이어에게 보입니다
			tag.put("transformation", transformation(new Vector3f(), rotation, scale));
		});
		level.addFreshEntity(entity);
		return ghost;
	}

	/** 주어진 틱 동안 부드럽게 새 자리와 자세로 옮깁니다. offset은 처음 놓은 자리에서의 상대 위치입니다. */
	public void move(Vector3f offset, Quaternionf rotation, float scale, int ticks) {
		flip = !flip;
		edit(tag -> {
			tag.put("transformation", transformation(offset, rotation, scale));
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", flip ? -1 : 0); // 값이 바뀌어야 보간이 다시 시작됩니다
		});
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

	private static CompoundTag transformation(Vector3f offset, Quaternionf rotation, float scale) {
		CompoundTag tag = new CompoundTag();
		tag.put("translation", floats(offset.x, offset.y, offset.z));
		tag.put("left_rotation", floats(rotation.x, rotation.y, rotation.z, rotation.w));
		tag.put("scale", floats(scale, scale, scale));
		tag.put("right_rotation", floats(0, 0, 0, 1));
		return tag;
	}

	private static ListTag floats(float... values) {
		ListTag list = new ListTag();
		for (float value : values)
			list.add(FloatTag.valueOf(value));
		return list;
	}

	/** 비정상 종료로 남은 것: 청크가 다시 열릴 때 사라집니다. */
	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (event.loadedFromDisk() && event.getEntity().getPersistentData().getBoolean(TAG))
			event.setCanceled(true);
	}
}
