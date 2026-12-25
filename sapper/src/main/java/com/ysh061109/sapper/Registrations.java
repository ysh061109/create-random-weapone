package com.ysh061109.sapper;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, SapperMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES =
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, SapperMod.ID);
	private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, SapperMod.ID);

	/** 지뢰를 그리기 위한 아이템(얻거나 쓰는 아이템이 아닙니다). */
	public static final String[] PARTS = {"piston", "pole", "millstone", "saw", "blade", "disc", "fan", "propeller", "pulley", "coil",
		"rope", "lamp_on", "lamp_off", "shard"};

	static {
		for (String name : PARTS)
			ITEMS.register(name, () -> new Item(new Item.Properties()));
	}

	public static final RegistryObject<MobEffect> BOUND = EFFECTS.register("bound", BoundEffect::new);

	public static final RegistryObject<SimpleParticleType> FLASH = particle("flash"), SMOKE = particle("smoke"),
		SPARK = particle("spark"), MARK = particle("mark");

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
