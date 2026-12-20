package com.ysh061109.launcher.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.ysh061109.launcher.LauncherMod;
import com.ysh061109.launcher.Registrations;

@Mod.EventBusSubscriber(modid = LauncherMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
	private ClientSetup() {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(Registrations.MISSILE_SHOT.get(), MissileRenderer::new);
	}

	@SubscribeEvent
	public static void particles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Registrations.FIRE.get(), set -> new Provider(set, FxParticle.Kind.FIRE));
		event.registerSpriteSet(Registrations.SMOKE.get(), set -> new Provider(set, FxParticle.Kind.SMOKE));
		event.registerSpriteSet(Registrations.CORE.get(), set -> new Provider(set, FxParticle.Kind.CORE));
		event.registerSpriteSet(Registrations.MARK.get(), set -> new Provider(set, FxParticle.Kind.MARK));
		event.registerSpriteSet(Registrations.DOT.get(), set -> new Provider(set, FxParticle.Kind.DOT));
		event.registerSpriteSet(Registrations.SPARK.get(), set -> new Provider(set, FxParticle.Kind.SPARK));
		event.registerSpriteSet(Registrations.FLAME.get(), set -> new Provider(set, FxParticle.Kind.FLAME));
		event.registerSpriteSet(Registrations.TRAIL.get(), set -> new Provider(set, FxParticle.Kind.TRAIL));
	}

	private record Provider(SpriteSet sprites, FxParticle.Kind kind) implements ParticleProvider<SimpleParticleType> {
		@Override
		public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type, net.minecraft.client.multiplayer.ClientLevel level,
			double x, double y, double z, double dx, double dy, double dz) {
			return new FxParticle(level, x, y, z, dx, dy, dz, sprites, kind);
		}
	}
}
