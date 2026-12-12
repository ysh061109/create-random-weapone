package com.ysh061109.steamblaster.client;

import com.ysh061109.steamblaster.Particles;
import com.ysh061109.steamblaster.SteamBlaster;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SteamBlaster.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ParticleSetup {
	private ParticleSetup() {}

	@SubscribeEvent
	public static void register(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Particles.SPARK.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.SPARK));
		event.registerSpriteSet(Particles.SMOKE.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.SMOKE));
		event.registerSpriteSet(Particles.STEAM.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.STEAM));
		event.registerSpriteSet(Particles.WARN.get(), sprites -> new FxParticle.Provider(sprites, FxParticle.Kind.WARN));
	}
}
