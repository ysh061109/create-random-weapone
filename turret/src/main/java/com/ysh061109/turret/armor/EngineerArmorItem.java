package com.ysh061109.turret.armor;

import java.util.function.Consumer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import com.ysh061109.turret.client.EngineerArmorModel;

/** One piece of the engineer outfit. On the client it wears the outfit's own 3D model instead of the vanilla armor. */
public class EngineerArmorItem extends ArmorItem {
	public EngineerArmorItem(ArmorItem.Type type, Item.Properties properties) {
		super(EngineerArmorMaterial.INSTANCE, type, properties);
	}

	@Override
	public void initializeClient(Consumer<IClientItemExtensions> consumer) {
		consumer.accept(new IClientItemExtensions() {
			@Override
			public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
				return EngineerArmorModel.forSlot(slot);
			}
		});
	}
}
