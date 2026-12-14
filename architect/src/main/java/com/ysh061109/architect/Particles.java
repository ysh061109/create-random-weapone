package com.ysh061109.architect;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own particles. How they look is in the client package; the server only says where. */
public final class Particles {
	private static final DeferredRegister<ParticleType<?>> REGISTRY =
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Architect.ID);

	/** Cyan blueprint motes, a construction spark, and a flash on impact. */
	public static final RegistryObject<SimpleParticleType> BLUEPRINT = particle("blueprint"), SPARK = particle("spark"),
		FLASH = particle("flash");

	private Particles() {}

	private static RegistryObject<SimpleParticleType> particle(String name) {
		return REGISTRY.register(name, () -> new SimpleParticleType(false));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}

	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}
}
