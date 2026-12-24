package com.ysh061109.foreman.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 놋쇠 조각, 먼지, 별. 모두 직접 그린 텍스처를 씁니다. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { CHIP, DUST, STAR }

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
			case CHIP -> {
				lifetime = 12 + random.nextInt(8);
				startSize = 0.11f + random.nextFloat() * 0.06f;
				endSize = 0.06f;
				gravity = 0.8f;
				friction = 0.93f;
				hasPhysics = true;
			}
			case STAR -> {
				lifetime = 5;
				startSize = 0.16f;
				endSize = 0.12f;
				friction = 0.9f;
			}
			default -> { // DUST
				lifetime = 16 + random.nextInt(12);
				startSize = 0.3f + random.nextFloat() * 0.2f;
				endSize = 0.9f + random.nextFloat() * 0.5f;
				friction = 0.88f;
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
		if (kind == Kind.DUST) {
			quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
			alpha = 0.7f * (1f - t);
		} else {
			quadSize = startSize + (endSize - startSize) * t;
			alpha = 1f - t * t * t;
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return kind == Kind.STAR ? 0xF000F0 : super.getLightColor(partialTick);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
