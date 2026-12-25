package com.ysh061109.stoker;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 가상 부품: 아이템 디스플레이. 누구에게나 보이고 아무것도 건드릴 수 없습니다. 설정은 저장 형식으로만 바꿀 수 있어
 * 그렇게 씁니다. 사람에게 태우면(ride) 클라이언트가 매 프레임 따라가게 그려 줍니다.
 */
@Mod.EventBusSubscriber(modid = StokerMod.ID)
public final class Ghost {
	private static final String TAG = "stoker_ghost";

	private final Display.ItemDisplay entity;
	private String item;
	private boolean flip;
	private float[] last;

	private Ghost(Display.ItemDisplay entity, String item) {
		this.entity = entity;
		this.item = item;
	}

	public static ItemStack item(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(id)));
	}

	public static Ghost spawn(ServerLevel level, Vec3 pos, String item, Entity vehicle) {
		Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(pos);
		entity.getPersistentData().putBoolean(TAG, true);
		Ghost ghost = new Ghost(entity, item);
		ghost.edit(tag -> {
			tag.put("item", item(item).save(new CompoundTag()));
			tag.putString("item_display", "none");
			CompoundTag light = new CompoundTag();
			light.putInt("sky", 15);
			light.putInt("block", 15);
			tag.put("brightness", light);
			tag.putFloat("view_range", 4.0f); // 쓰는 사람뿐 아니라 모두에게 멀리서도 보입니다
			tag.put("transformation", transformation(new Vector3f(), new Quaternionf(), new Vector3f()));
		});
		level.addFreshEntity(entity);
		if (vehicle != null)
			entity.startRiding(vehicle, true);
		return ghost;
	}

	/** 새 자리·자세로 ticks 동안 미끄러지듯 움직입니다. 달라진 것이 없으면 아무것도 보내지 않습니다. */
	public void move(Vector3f offset, Quaternionf rotation, float scale, int ticks) {
		float[] next = {offset.x, offset.y, offset.z, rotation.x, rotation.y, rotation.z, rotation.w, scale};
		if (java.util.Arrays.equals(next, last))
			return;
		last = next;
		flip = !flip;
		edit(tag -> {
			tag.put("transformation", transformation(offset, rotation, new Vector3f(scale, scale, scale)));
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", flip ? -1 : 0); // 값이 새로워야 다시 미끄러집니다
		});
	}

	/** 다른 모델로 바꿉니다(블레이즈의 표정, 달궈진 살). */
	public void show(String id) {
		if (id.equals(item))
			return;
		item = id;
		edit(tag -> tag.put("item", item(id).save(new CompoundTag())));
	}

	public String shown() {
		return item;
	}

	public void remove() {
		entity.stopRiding();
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

	/** 서버가 꺼지며 남은 것은 다시 불러올 때 없앱니다. */
	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (event.loadedFromDisk() && event.getEntity().getPersistentData().getBoolean(TAG))
			event.setCanceled(true);
	}
}
