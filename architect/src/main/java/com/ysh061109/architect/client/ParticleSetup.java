package com.ysh061109.architect.client;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.Particles;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ParticleSetup {
	private ParticleSetup() {}

	@SubscribeEvent
	public static void register(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Particles.BLUEPRINT.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.BLUEPRINT));
		event.registerSpriteSet(Particles.SPARK.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.SPARK));
		event.registerSpriteSet(Particles.FLASH.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.FLASH));
	}
}
