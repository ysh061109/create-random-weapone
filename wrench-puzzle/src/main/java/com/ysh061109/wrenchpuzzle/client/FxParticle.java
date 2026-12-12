package com.ysh061109.wrenchpuzzle.client;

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
	public enum Kind { SPARK, GEAR, SMOKE, WARN, STAR }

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
		this.hasPhysics = kind == Kind.GEAR;
		switch (kind) {
			case SPARK -> {
				lifetime = 14 + random.nextInt(10);
				gravity = 0.35f;
				friction = 0.88f;
				quadSize = 0.07f + random.nextFloat() * 0.07f;
			}
			case GEAR -> {
				lifetime = 26 + random.nextInt(16);
				gravity = 0.9f;
				friction = 0.94f;
				quadSize = 0.09f + random.nextFloat() * 0.07f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
			}
			case SMOKE -> {
				lifetime = 30 + random.nextInt(16);
				gravity = -0.015f;
				friction = 0.9f;
				quadSize = 0.14f + random.nextFloat() * 0.1f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
			}
			case WARN -> {
				lifetime = 16;
				gravity = 0f;
				friction = 1f;
				quadSize = 0.25f;
				this.xd = this.yd = this.zd = 0; // a flash stays where it appeared
			}
			case STAR -> {
				lifetime = 20 + random.nextInt(14);
				gravity = 0.12f;
				friction = 0.92f;
				quadSize = 0.08f + random.nextFloat() * 0.08f;
				roll = oRoll = random.nextFloat() * Mth.TWO_PI;
				float hue = random.nextFloat();
				setColor(rgb(hue, 0.55f, 1f, 0), rgb(hue, 0.55f, 1f, 8), rgb(hue, 0.55f, 1f, 16));
			}
		}
		startSize = quadSize;
		setSpriteFromAge(sprites);
	}

	private static float rgb(float hue, float saturation, float value, int shift) {
		return ((Mth.hsvToRgb(hue, saturation, value) >> (16 - shift)) & 0xFF) / 255f;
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
		if (onGround && kind == Kind.GEAR) {
			xd *= 0.6;
			zd *= 0.6;
		}
		oRoll = roll;
		float life = age / (float) lifetime;
		switch (kind) {
			case SPARK -> {
				setSpriteFromAge(sprites);
				quadSize = startSize * (1f - life * 0.8f);
			}
			case GEAR -> {
				roll += (onGround ? 0f : 0.3f) * (xd >= 0 ? 1 : -1) + 0.02f;
				alpha = life > 0.7f ? 1f - (life - 0.7f) / 0.3f : 1f;
			}
			case SMOKE -> {
				quadSize = startSize * (1f + life * 2.2f);
				alpha = 0.7f * (1f - life) * (1f - life);
				roll += 0.03f;
			}
			case WARN -> {
				quadSize = startSize + 0.9f * (1f - (1f - life) * (1f - life));
				alpha = life < 0.2f ? life / 0.2f : 1f - (life - 0.2f) / 0.8f;
			}
			case STAR -> {
				quadSize = startSize * (0.6f + 0.6f * Mth.sin(Mth.PI * Math.min(1f, life * 1.4f)));
				alpha = life > 0.6f ? 1f - (life - 0.6f) / 0.4f : 1f;
				roll += 0.18f;
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		// glints, stars and the warning glow in the dark; smoke and cogs are lit by their surroundings
		return kind == Kind.GEAR || kind == Kind.SMOKE ? super.getLightColor(partialTick) : 0xF000F0;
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
