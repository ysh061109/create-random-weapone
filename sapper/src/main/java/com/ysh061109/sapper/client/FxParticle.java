package com.ysh061109.sapper.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 섬광, 연기, 불똥, 내 지뢰 표시. 모두 직접 그린 텍스처를 씁니다. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { FLASH, SMOKE, SPARK, MARK }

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
				lifetime = 7 + random.nextInt(9);
				startSize = 0.1f + random.nextFloat() * 0.08f;
				endSize = 0.02f;
				gravity = 0.6f;
				friction = 0.9f;
				hasPhysics = true;
			}
			case SMOKE -> {
				lifetime = 20 + random.nextInt(16);
				startSize = 0.2f;
				endSize = 0.7f + random.nextFloat() * 0.5f;
				friction = 0.86f;
				yd += 0.012;
			}
			case MARK -> {
				lifetime = 15;
				startSize = endSize = 0.16f;
				xd = yd = zd = 0;
			}
			default -> { // FLASH
				lifetime = 6 + random.nextInt(5);
				startSize = 0.3f + random.nextFloat() * 0.2f;
				endSize = 0.9f + random.nextFloat() * 0.5f;
				friction = 0.8f;
			}
		}
		this.spin = kind == Kind.MARK ? 0 : (random.nextFloat() - 0.5f) * 0.4f;
		this.roll = this.oRoll = kind == Kind.MARK ? 0 : random.nextFloat() * 6.2832f;
		this.quadSize = startSize;
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		float t = (float) age / lifetime;
		oRoll = roll;
		roll += spin;
		quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
		alpha = kind == Kind.MARK ? 0.9f : kind == Kind.SMOKE ? 0.7f * (1f - t) : 1f - t * t;
	}

	@Override
	protected int getLightColor(float partialTick) {
		return kind == Kind.SMOKE ? super.getLightColor(partialTick) : 0xF000F0;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
