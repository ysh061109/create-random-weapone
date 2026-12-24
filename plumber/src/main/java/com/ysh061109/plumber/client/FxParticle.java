package com.ysh061109.plumber.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 물방울, 불길, 증기. 모두 직접 그린 텍스처를 씁니다. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { WATER, FLAME, STEAM, DRIP }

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
			case WATER -> {
				lifetime = 12 + random.nextInt(8);
				startSize = 0.14f + random.nextFloat() * 0.08f;
				endSize = 0.05f;
				gravity = 0.8f;
				friction = 0.93f;
				hasPhysics = true;
			}
			case FLAME -> {
				lifetime = 9 + random.nextInt(8);
				startSize = 0.28f + random.nextFloat() * 0.16f;
				endSize = 0.06f;
				friction = 0.9f;
				gravity = -0.08f;
			}
			case DRIP -> {
				lifetime = 10 + random.nextInt(7);
				startSize = 0.075f + random.nextFloat() * 0.03f;
				endSize = 0.055f;
				gravity = 0.55f;
				friction = 0.92f;
				hasPhysics = true;
			}
			default -> { // STEAM
				lifetime = 22 + random.nextInt(14);
				startSize = 0.35f + random.nextFloat() * 0.25f;
				endSize = 1.2f + random.nextFloat() * 0.6f;
				friction = 0.9f;
				gravity = -0.02f;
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
			case STEAM -> {
				quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
				alpha = t < 0.15f ? t / 0.15f * 0.7f : 0.7f * (1f - (t - 0.15f) / 0.85f);
			}
			default -> {
				quadSize = startSize + (endSize - startSize) * t;
				alpha = 1f - t * t;
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return kind == Kind.FLAME ? 0xF000F0 : super.getLightColor(partialTick);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
