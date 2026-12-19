package com.ysh061109.smith;

import java.util.List;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** 만들 수 있는 무기들. 내구도는 아주 낮고 공격력은 높습니다. 부서지면 cost를 그대로 돌려줍니다. */
public enum Weapon {
	SWORD("forged_sword", "sword", 6.5, 1.6, 6, 0.0, 0.0, new Cost(Items.IRON_INGOT, 2), new Cost(Items.STICK, 1)),
	AXE("forged_axe", "axe", 6.75, 1.0, 5, 0.0, 0.0, new Cost(Items.IRON_INGOT, 3), new Cost(Items.STICK, 2)),
	SPEAR("forged_spear", "spear", 6.25, 1.4, 8, 0.5, 0.0, new Cost(Items.IRON_INGOT, 2), new Cost(Items.STICK, 3)),
	HAMMER("forged_hammer", "hammer", 6.75, 0.9, 3, 0.0, 1.5, new Cost(Items.IRON_INGOT, 4), new Cost(Items.STICK, 2));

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

	/** 우클릭 스킬의 이름 키: 검 돌진 베기, 도끼 출혈 베기, 창 관통 찌르기, 망치 내려찍기. */
	public String skill() {
		return switch (this) {
			case SWORD -> "lunge";
			case AXE -> "bleed";
			case SPEAR -> "pierce";
			case HAMMER -> "slam";
		};
	}

	public static Weapon byIndex(int index) {
		Weapon[] all = values();
		return all[Math.floorMod(index, all.length)];
	}
}
