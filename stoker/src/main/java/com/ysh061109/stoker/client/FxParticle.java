package com.ysh061109.stoker.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 불꽃(주황·푸른), 연기, 불똥. 모두 직접 그린 텍스처를 씁니다. */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { FLAME, SMOKE, SPARK }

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
				lifetime = 8 + random.nextInt(8);
				startSize = 0.1f + random.nextFloat() * 0.07f;
				endSize = 0.02f;
				gravity = 0.6f;
				friction = 0.92f;
				hasPhysics = true;
			}
			case SMOKE -> {
				lifetime = 18 + random.nextInt(12);
				startSize = 0.08f;
				endSize = 0.24f + random.nextFloat() * 0.14f;
				friction = 0.9f;
				yd += 0.015;
			}
			default -> { // FLAME
				lifetime = 9 + random.nextInt(6);
				startSize = 0.05f + random.nextFloat() * 0.04f; // 눈앞에서 뿜어도 시야를 덮지 않게 작게 시작
				endSize = 0.26f + random.nextFloat() * 0.12f;
				friction = 0.92f;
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
		quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
		alpha = kind == Kind.SMOKE ? 0.65f * (1f - t) : 1f - t * t;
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
