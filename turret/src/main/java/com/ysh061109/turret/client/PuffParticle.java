package com.ysh061109.turret.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** 폭발과 발사 연출에 쓰는 파티클. 텍스처는 이 모드의 것이고, 나이에 따라 점점 투명해집니다. */
final class PuffParticle extends TextureSheetParticle {
	PuffParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
		SpriteSet sprites, float gravity, int life, float size) {
		super(level, x, y, z, dx, dy, dz);
		this.gravity = gravity;
		this.lifetime = life + this.random.nextInt(life / 2 + 1);
		this.quadSize = size * (0.8F + this.random.nextFloat() * 0.4F);
		this.hasPhysics = false;
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		setAlpha(1.0F - (float) this.age / (float) this.lifetime);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	static final class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;
		private final float gravity;
		private final int life;
		private final float size;

		Provider(SpriteSet sprites, float gravity, int life, float size) {
			this.sprites = sprites;
			this.gravity = gravity;
			this.life = life;
			this.size = size;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
			double dx, double dy, double dz) {
			return new PuffParticle(level, x, y, z, dx, dy, dz, sprites, gravity, life, size);
		}
	}
}
