package com.ysh061109.foreman;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;


public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ForemanMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ForemanMod.ID);

	private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ForemanMod.ID);

	/** 가상 장치를 그리기 위한 아이템입니다. 얻거나 쓰는 아이템이 아닙니다. */
	public static final RegistryObject<Item> GRIP_BASE = part("grip_base"), GRIP_BAR = part("grip_bar"), GRIP_HAND = part("grip_hand"),
		BELT_START = part("belt_start"), BELT_MIDDLE = part("belt_middle"), BELT_END = part("belt_end"),
		PRESS_HEAD = part("press_head"), EJECTOR_LID = part("ejector_lid");

	public static final RegistryObject<MobEffect> SQUASHED = EFFECTS.register("squashed", SquashedEffect::new);

	public static final RegistryObject<SimpleParticleType> CHIP = particle("chip"), DUST = particle("dust"), STAR = particle("star");

	private Registrations() {}

	private static RegistryObject<Item> part(String name) {
		return ITEMS.register(name, () -> new Item(new Item.Properties()));
	}

	private static RegistryObject<SimpleParticleType> particle(String name) {
		return PARTICLES.register(name, () -> new SimpleParticleType(true));
	}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		PARTICLES.register(bus);
		EFFECTS.register(bus);
	}
}
