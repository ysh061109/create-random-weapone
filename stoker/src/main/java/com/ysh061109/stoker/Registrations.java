package com.ysh061109.stoker;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, StokerMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES =
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, StokerMod.ID);
	private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, StokerMod.ID);

	/** 가상 장치를 그리기 위한 아이템(얻거나 쓰는 아이템이 아닙니다). 이름은 {@link Parts}. */
	static {
		for (String name : Parts.ALL)
			ITEMS.register(name, () -> new Item(new Item.Properties()));
	}

	public static final RegistryObject<MobEffect> SCORCHED = EFFECTS.register("scorched", ScorchedEffect::new);

	public static final RegistryObject<SimpleParticleType> FLAME = particle("flame"), BLUE = particle("blue"),
		SMOKE = particle("smoke"), SPARK = particle("spark");

	private Registrations() {}

	private static RegistryObject<SimpleParticleType> particle(String name) {
		return PARTICLES.register(name, () -> new SimpleParticleType(true));
	}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		PARTICLES.register(bus);
		EFFECTS.register(bus);
	}
}
