package com.ysh061109.plumber;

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
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, PlumberMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, PlumberMod.ID);

	/** 가상 장치를 그리기 위한 아이템입니다. 얻거나 쓰는 아이템이 아닙니다. */
	public static final RegistryObject<Item> WATER_BLOB = ITEMS.register("water_blob", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> LAVA_BLOB = ITEMS.register("lava_blob", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> BLAZE_HEAD = ITEMS.register("blaze_head", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> BLAZE_RODS = ITEMS.register("blaze_rods", () -> new Item(new Item.Properties()));

	private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, PlumberMod.ID);
	public static final RegistryObject<MobEffect> SOAKED = EFFECTS.register("soaked", SoakedEffect::new);

	public static final RegistryObject<SimpleParticleType> DRIP = PARTICLES.register("drip", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> WATER = PARTICLES.register("water", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> FLAME = PARTICLES.register("flame", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> STEAM = PARTICLES.register("steam", () -> new SimpleParticleType(true));

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		PARTICLES.register(bus);
		EFFECTS.register(bus);
	}
}
