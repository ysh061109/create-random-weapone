package com.ysh061109.turret.armor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Sturdy iron-grade gear for the turret engineer. Slot order follows EquipmentSlot.getIndex(): feet, legs, chest, head. */
public final class EngineerArmorMaterial implements ArmorMaterial {
	public static final EngineerArmorMaterial INSTANCE = new EngineerArmorMaterial();

	private static final int[] DURABILITY = {13, 15, 16, 11};
	private static final int[] DEFENSE = {2, 5, 6, 2};

	private EngineerArmorMaterial() {}

	@Override
	public int getDurabilityForType(ArmorItem.Type type) {
		return DURABILITY[type.getSlot().getIndex()] * 22;
	}

	@Override
	public int getDefenseForType(ArmorItem.Type type) {
		return DEFENSE[type.getSlot().getIndex()];
	}

	@Override
	public int getEnchantmentValue() {
		return 12;
	}

	@Override
	public SoundEvent getEquipSound() {
		return SoundEvents.ARMOR_EQUIP_IRON;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.of(Items.IRON_INGOT);
	}

	/** Also the texture name: turret:engineer resolves to textures/models/armor/engineer_layer_1.png in this mod. */
	@Override
	public String getName() {
		return "turret:engineer";
	}

	@Override
	public float getToughness() {
		return 0.5F;
	}

	@Override
	public float getKnockbackResistance() {
		return 0.0F;
	}
}
