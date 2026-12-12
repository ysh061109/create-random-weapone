package com.ysh061109.wrenchpuzzle.client;

import com.ysh061109.wrenchpuzzle.Particles;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ParticleSetup {
	private ParticleSetup() {}

	@SubscribeEvent
	public static void register(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Particles.SPARK.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.SPARK));
		event.registerSpriteSet(Particles.GEAR.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.GEAR));
		event.registerSpriteSet(Particles.SMOKE.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.SMOKE));
		event.registerSpriteSet(Particles.WARN.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.WARN));
		event.registerSpriteSet(Particles.STAR.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.STAR));
	}
}
