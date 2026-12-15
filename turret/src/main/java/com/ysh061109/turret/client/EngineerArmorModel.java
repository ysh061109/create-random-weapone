package com.ysh061109.turret.client;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * The engineer outfit's model for one armor slot. All slots share one mesh; each slot instance switches the pieces
 * that belong to other slots off, so a helmet never drags a vest along with it.
 */
public final class EngineerArmorModel extends HumanoidModel<LivingEntity> {
	private static final Map<EquipmentSlot, EngineerArmorModel> MODELS = new EnumMap<>(EquipmentSlot.class);

	private EngineerArmorModel(ModelPart root, EquipmentSlot slot) {
		super(root);
		for (String[] node : EngineerArmorGeometry.NODES)
			root.getChild(node[0]).getChild(node[1]).visible = shows(node[2], slot);
	}

	public static EngineerArmorModel forSlot(EquipmentSlot slot) {
		return MODELS.computeIfAbsent(slot, s -> new EngineerArmorModel(
			Minecraft.getInstance().getEntityModels().bakeLayer(EngineerArmorGeometry.LAYER), s));
	}

	private static boolean shows(String group, EquipmentSlot slot) {
		return switch (group) {
			case "vest" -> slot == EquipmentSlot.CHEST;
			case "belt", "leg" -> slot == EquipmentSlot.LEGS;
			case "boot" -> slot == EquipmentSlot.FEET;
			default -> true;
		};
	}
}
