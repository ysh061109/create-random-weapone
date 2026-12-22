package com.ysh061109.driller.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 불꽃, 먼지 연기, 부서진 파편. 모두 직접 그린 텍스처를 씁니다. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { SPARK, SMOKE, DUST }

	private final Kind kind;
	private final float startSize, endSize, spin;

	public FxParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, Kind kind) {
		super(level, x, y, z, 0, 0, 0);
		this.kind = kind;
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.hasPhysics = false;
		switch (kind) {
			case SPARK -> {
				lifetime = 10 + random.nextInt(8);
				startSize = 0.2f + random.nextFloat() * 0.08f;
				endSize = 0.02f;
				gravity = 0.6f;
				friction = 0.94f;
			}
			case SMOKE -> {
				lifetime = 26 + random.nextInt(14);
				startSize = 0.5f + random.nextFloat() * 0.3f;
				endSize = 1.4f + random.nextFloat() * 0.8f;
				friction = 0.92f;
				gravity = -0.01f;
			}
			default -> { // DUST: 부서진 파편이 튀어 떨어집니다
				lifetime = 18 + random.nextInt(10);
				startSize = 0.16f + random.nextFloat() * 0.1f;
				endSize = 0.1f;
				gravity = 0.9f;
				friction = 0.9f;
				hasPhysics = true;
			}
		}
		this.spin = (random.nextFloat() - 0.5f) * 0.4f;
		this.roll = this.oRoll = random.nextFloat() * 6.2832f;
		this.quadSize = startSize;
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		float t = (float) age / lifetime;
		oRoll = roll;
		roll += spin;
		switch (kind) {
			case SPARK -> {
				quadSize = startSize + (endSize - startSize) * t;
				alpha = 1f - t;
			}
			case SMOKE -> {
				quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
				float c = 1f - 0.4f * t;
				rCol = gCol = bCol = c;
				alpha = t < 0.15f ? t / 0.15f * 0.8f : 0.8f * (1f - (t - 0.15f) / 0.85f);
			}
			default -> {
				quadSize = startSize + (endSize - startSize) * t;
				alpha = t < 0.7f ? 1f : 1f - (t - 0.7f) / 0.3f;
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return kind == Kind.SPARK ? 0xF000F0 : super.getLightColor(partialTick);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
