package com.ysh061109.architect.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** One class for all of the mod's particles; the kind decides how it moves, fades and glows. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { BLUEPRINT, SPARK, FLASH }

	private final Kind kind;
	private final SpriteSet sprites;
	private final float startSize;

	protected FxParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, Kind kind,
		SpriteSet sprites) {
		super(level, x, y, z, xd, yd, zd);
		this.kind = kind;
		this.sprites = sprites;
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.hasPhysics = false;
		switch (kind) {
			case BLUEPRINT -> {
				lifetime = 20 + random.nextInt(14);
				gravity = -0.01f;
				friction = 0.93f;
				quadSize = 0.1f + random.nextFloat() * 0.06f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
			}
			case SPARK -> {
				lifetime = 14 + random.nextInt(10);
				gravity = 0.3f;
				friction = 0.88f;
				quadSize = 0.07f + random.nextFloat() * 0.07f;
			}
			case FLASH -> {
				lifetime = 12;
				gravity = 0f;
				friction = 1f;
				quadSize = 0.2f;
				this.xd = this.yd = this.zd = 0;
			}
		}
		startSize = quadSize;
		setSpriteFromAge(sprites);
	}

	@Override
	public void tick() {
		xo = x;
		yo = y;
		zo = z;
		if (age++ >= lifetime) {
			remove();
			return;
		}
		yd -= 0.04 * gravity;
		move(xd, yd, zd);
		xd *= friction;
		yd *= friction;
		zd *= friction;
		oRoll = roll;
		float life = age / (float) lifetime;
		switch (kind) {
			case BLUEPRINT -> {
				setSpriteFromAge(sprites);
				quadSize = startSize * (1f - life * 0.5f);
				alpha = 0.9f * (1f - life);
				roll += 0.02f;
			}
			case SPARK -> {
				setSpriteFromAge(sprites);
				quadSize = startSize * (1f - life * 0.8f);
			}
			case FLASH -> {
				quadSize = startSize + 0.6f * (1f - (1f - life) * (1f - life));
				alpha = 1f - life;
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return 0xF000F0;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd) {
			return new FxParticle(level, x, y, z, xd, yd, zd, kind, sprites);
		}
	}
}
