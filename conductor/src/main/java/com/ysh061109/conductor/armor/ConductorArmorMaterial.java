package com.ysh061109.conductor.armor;

import com.ysh061109.conductor.Conductor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 기관사 모자의 재질. 이름이 conductor:conductor 이므로 바닐라 armor 렌더러가
 * conductor:textures/models/armor/conductor_layer_1.png 를 찾아 씁니다.
 */
public final class ConductorArmorMaterial implements ArmorMaterial {
	public static final ConductorArmorMaterial INSTANCE = new ConductorArmorMaterial();

	private ConductorArmorMaterial() {}

	@Override
	public int getDurabilityForType(ArmorItem.Type type) {
		return new int[] {11, 16, 15, 13}[type.getSlot().getIndex()] * 10;
	}

	@Override
	public int getDefenseForType(ArmorItem.Type type) {
		return new int[] {2, 5, 4, 1}[type.getSlot().getIndex()];
	}

	@Override
	public int getEnchantmentValue() {
		return 9;
	}

	@Override
	public SoundEvent getEquipSound() {
		return SoundEvents.ARMOR_EQUIP_LEATHER;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.of(Items.BLACK_WOOL);
	}

	@Override
	public String getName() {
		return Conductor.ID + ":" + Conductor.ID;
	}

	@Override
	public float getToughness() {
		return 0.0F;
	}

	@Override
	public float getKnockbackResistance() {
		return 0.0F;
	}
}
