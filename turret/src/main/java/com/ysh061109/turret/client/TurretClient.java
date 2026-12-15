package com.ysh061109.turret.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.Turret;

/** Client-only wiring: the models, the bolt renderer, the frost particle, and the engineer outfit's 3D model. */
@Mod.EventBusSubscriber(modid = Turret.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurretClient {
	private TurretClient() {}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(EngineerArmorGeometry.LAYER, EngineerArmorGeometry::create);
		event.registerLayerDefinition(TurretBoltGeometry.LAYER, TurretBoltGeometry::create);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(Registrations.TURRET_BOLT_ENTITY.get(), TurretBoltRenderer::new);
	}

	@SubscribeEvent
	public static void particles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Registrations.FROST_FLAKE.get(), FrostFlakeParticle.Provider::new);
	}

	@SubscribeEvent
	public static void armor(RegisterClientExtensionsEvent event) {
		IClientItemExtensions outfit = new IClientItemExtensions() {
			@Override
			public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
				return EngineerArmorModel.forSlot(slot);
			}
		};
		event.registerItem(outfit, Registrations.ENGINEER_HELMET.get(), Registrations.ENGINEER_CHESTPLATE.get(),
			Registrations.ENGINEER_LEGGINGS.get(), Registrations.ENGINEER_BOOTS.get());
	}
}
