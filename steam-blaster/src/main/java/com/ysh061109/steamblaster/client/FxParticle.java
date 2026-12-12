package com.ysh061109.steamblaster.client;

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
	public enum Kind { SPARK, SMOKE, STEAM, WARN }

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
			case SPARK -> {
				lifetime = 14 + random.nextInt(12);
				gravity = 0.35f;
				friction = 0.9f;
				quadSize = 0.07f + random.nextFloat() * 0.08f;
			}
			case SMOKE -> {
				lifetime = 34 + random.nextInt(18);
				gravity = -0.015f;
				friction = 0.9f;
				quadSize = 0.16f + random.nextFloat() * 0.12f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
			}
			case STEAM -> {
				lifetime = 22 + random.nextInt(14);
				gravity = -0.03f;
				friction = 0.92f;
				quadSize = 0.12f + random.nextFloat() * 0.1f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
			}
			case WARN -> {
				lifetime = 16;
				gravity = 0f;
				friction = 1f;
				quadSize = 0.25f;
				this.xd = this.yd = this.zd = 0; // a flash stays where it appeared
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
			case SPARK -> {
				setSpriteFromAge(sprites);
				quadSize = startSize * (1f - life * 0.8f);
			}
			case SMOKE -> {
				quadSize = startSize * (1f + life * 2.2f);
				alpha = 0.75f * (1f - life) * (1f - life);
				roll += 0.03f;
			}
			case STEAM -> {
				quadSize = startSize * (1f + life * 2.6f);
				alpha = 0.85f * (1f - life) * (1f - life);
				roll += 0.04f;
			}
			case WARN -> {
				quadSize = startSize + 0.9f * (1f - (1f - life) * (1f - life));
				alpha = life < 0.2f ? life / 0.2f : 1f - (life - 0.2f) / 0.8f;
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		// embers and the ring glow in the dark; smoke and steam are lit by their surroundings
		return kind == Kind.SPARK || kind == Kind.WARN ? 0xF000F0 : super.getLightColor(partialTick);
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
