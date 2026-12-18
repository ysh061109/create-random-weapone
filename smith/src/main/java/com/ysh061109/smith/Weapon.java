package com.ysh061109.smith;

import java.util.List;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** 만들 수 있는 무기들. 내구도는 아주 낮고 공격력은 높습니다. 부서지면 cost를 그대로 돌려줍니다. */
public enum Weapon {
	SWORD("forged_sword", "sword", 11.0, 1.6, 6, 0.0, 0.0, new Cost(Items.IRON_INGOT, 2), new Cost(Items.STICK, 1)),
	AXE("forged_axe", "axe", 14.0, 1.0, 5, 0.0, 0.0, new Cost(Items.IRON_INGOT, 3), new Cost(Items.STICK, 2)),
	SPEAR("forged_spear", "spear", 9.0, 1.4, 8, 1.5, 0.0, new Cost(Items.IRON_INGOT, 2), new Cost(Items.STICK, 3)),
	HAMMER("forged_hammer", "hammer", 18.0, 0.9, 3, 0.0, 1.5, new Cost(Items.IRON_INGOT, 4), new Cost(Items.STICK, 2));

	public record Cost(Item item, int count) {}

	public final String id, key;
	/** 공격력(하트 반 칸 단위), 초당 공격 횟수, 내구도, 추가 공격 거리, 추가 밀치기. */
	public final double damage, speed, reach, knockback;
	public final int durability;
	public final List<Cost> cost;

	Weapon(String id, String key, double damage, double speed, int durability, double reach, double knockback, Cost... cost) {
		this.id = id;
		this.key = key;
		this.damage = damage;
		this.speed = speed;
		this.durability = durability;
		this.reach = reach;
		this.knockback = knockback;
		this.cost = List.of(cost);
	}

	public static Weapon byIndex(int index) {
		Weapon[] all = values();
		return all[Math.floorMod(index, all.length)];
	}
}
