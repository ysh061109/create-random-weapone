package com.ysh061109.driller;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;


public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, DrillerMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DrillerMod.ID);

	/** 가상 기계의 돌아가는 부분을 그리기 위한 아이템입니다. 얻거나 쓰는 아이템이 아닙니다. */
	public static final RegistryObject<Item> DRILL_HEAD = ITEMS.register("drill_head", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> BLADE = ITEMS.register("saw_blade", () -> new Item(new Item.Properties()));

	public static final RegistryObject<Item> HAND = ITEMS.register("deployer_hand", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> HAND_POLE = ITEMS.register("deployer_pole", () -> new Item(new Item.Properties()));

	public static final RegistryObject<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> SMOKE = PARTICLES.register("smoke", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> DUST = PARTICLES.register("dust", () -> new SimpleParticleType(true));

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		PARTICLES.register(bus);
	}
}
