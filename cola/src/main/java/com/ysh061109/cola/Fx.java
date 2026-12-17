package com.ysh061109.cola;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/** 날아가는 뚜껑, 병 속으로 떨어지는 사탕 같은 짧은 연출용 아이템 표시 물체. */
public final class Fx {
	private static final class Fly {
		final Display.ItemDisplay entity;
		Vec3 velocity;
		int left;
		final double gravity;
		final float spin;

		Fly(Display.ItemDisplay entity, Vec3 velocity, int left, double gravity, float spin) {
			this.entity = entity;
			this.velocity = velocity;
			this.left = left;
			this.gravity = gravity;
			this.spin = spin;
		}
	}

	private static final List<Fly> FLYING = new ArrayList<>();

	private Fx() {}

	/** 아이템 하나를 pos에서 날려 보냅니다. life틱 뒤에 사라집니다. */
	public static void fly(ServerLevel level, ItemStack stack, Vec3 pos, Vec3 velocity, int life, double gravity, float scale, float spin) {
		Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		entity.setPos(pos);
		CompoundTag tag = entity.saveWithoutId(new CompoundTag());
		tag.put("item", stack.save(new CompoundTag()));
		tag.putString("item_display", "fixed");
		CompoundTag transformation = new CompoundTag();
		transformation.put("left_rotation", floats(0, 0, 0, 1));
		transformation.put("right_rotation", floats(0, 0, 0, 1));
		transformation.put("translation", floats(0, 0, 0));
		transformation.put("scale", floats(scale, scale, scale));
		tag.put("transformation", transformation);
		CompoundTag light = new CompoundTag();
		light.putInt("sky", 15);
		light.putInt("block", 8);
		tag.put("brightness", light);
		entity.load(tag);
		level.addFreshEntity(entity);
		FLYING.add(new Fly(entity, velocity, life, gravity, spin));
	}

	private static ListTag floats(float... values) {
		ListTag list = new ListTag();
		for (float v : values)
			list.add(FloatTag.valueOf(v));
		return list;
	}

	public static int active() {
		return FLYING.size();
	}

	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Fly> it = FLYING.iterator(); it.hasNext();) {
			Fly f = it.next();
			if (f.entity.isRemoved() || --f.left <= 0) {
				f.entity.discard();
				it.remove();
				continue;
			}
			f.velocity = f.velocity.add(0, -f.gravity, 0);
			f.entity.setPos(f.entity.position().add(f.velocity));
			f.entity.setYRot(f.entity.getYRot() + f.spin);
			f.entity.setXRot(f.entity.getXRot() + f.spin * 0.6f);
		}
	}
}
