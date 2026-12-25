package com.ysh061109.sapper.client;

import com.ysh061109.sapper.Registrations;
import com.ysh061109.sapper.SapperMod;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SapperMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
	private ClientSetup() {}

	@SubscribeEvent
	public static void particles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(Registrations.FLASH.get(), set -> new Provider(set, FxParticle.Kind.FLASH));
		event.registerSpriteSet(Registrations.SMOKE.get(), set -> new Provider(set, FxParticle.Kind.SMOKE));
		event.registerSpriteSet(Registrations.SPARK.get(), set -> new Provider(set, FxParticle.Kind.SPARK));
		event.registerSpriteSet(Registrations.MARK.get(), set -> new Provider(set, FxParticle.Kind.MARK));
	}

	@SubscribeEvent
	public static void overlays(RegisterGuiOverlaysEvent event) {
		event.registerAboveAll("stock", (gui, graphics, partialTick, width, height) -> Hud.render(graphics, width, height));
	}

	private record Provider(SpriteSet sprites, FxParticle.Kind kind) implements ParticleProvider<SimpleParticleType> {
		@Override
		public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type, net.minecraft.client.multiplayer.ClientLevel level,
			double x, double y, double z, double dx, double dy, double dz) {
			return new FxParticle(level, x, y, z, dx, dy, dz, sprites, kind);
		}
	}
}
