package com.ysh061109.turret.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A pale snowflake that drifts a moment after a frost shot and fades out. */
final class FrostFlakeParticle extends TextureSheetParticle {
	private final SpriteSet sprites;

	FrostFlakeParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
		super(level, x, y, z, dx, dy, dz);
		this.sprites = sprites;
		this.lifetime = 14 + this.random.nextInt(10);
		this.quadSize = 0.1F;
		this.gravity = 0.02F;
		this.hasPhysics = false;
		this.setColor(0.82F, 0.95F, 1.0F);
		this.pickSprite(sprites);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	static final class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;

		Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
			return new FrostFlakeParticle(level, x, y, z, dx, dy, dz, sprites);
		}
	}
}
