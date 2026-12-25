package com.ysh061109.stoker.client;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.ysh061109.stoker.StokerMod;
import com.ysh061109.stoker.Registrations;

@Mod.EventBusSubscriber(modid = StokerMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
	private ClientSetup() {}

	@SubscribeEvent
	public static void particles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Registrations.FLAME.get(), set -> new Provider(set, FxParticle.Kind.FLAME));
		event.registerSpriteSet(Registrations.BLUE.get(), set -> new Provider(set, FxParticle.Kind.FLAME));
		event.registerSpriteSet(Registrations.SMOKE.get(), set -> new Provider(set, FxParticle.Kind.SMOKE));
		event.registerSpriteSet(Registrations.SPARK.get(), set -> new Provider(set, FxParticle.Kind.SPARK));
	}

	@SubscribeEvent
	public static void overlays(RegisterGuiOverlaysEvent event) {
		event.registerAboveAll("skills", (gui, graphics, partialTick, width, height) -> Hud.render(graphics, width, height));
	}

	private record Provider(SpriteSet sprites, FxParticle.Kind kind) implements ParticleProvider<SimpleParticleType> {
		@Override
		public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type, net.minecraft.client.multiplayer.ClientLevel level,
			double x, double y, double z, double dx, double dy, double dz) {
			return new FxParticle(level, x, y, z, dx, dy, dz, sprites, kind);
		}
	}
}
