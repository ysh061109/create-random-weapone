package com.ysh061109.steamblaster;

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
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, SteamBlaster.ID);

	/** Golden embers, dark smoke, white steam and a flashing ring. */
	public static final RegistryObject<SimpleParticleType> SPARK = particle("spark"), SMOKE = particle("smoke"),
		STEAM = particle("steam"), WARN = particle("warn");

	private Particles() {}

	private static RegistryObject<SimpleParticleType> particle(String name) {
		return REGISTRY.register(name, () -> new SimpleParticleType(false));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}

	/** {@code spread}: how far from the point they start; {@code speed}: how fast they fly apart. */
	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread,
		double speed) {
		level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}
}
