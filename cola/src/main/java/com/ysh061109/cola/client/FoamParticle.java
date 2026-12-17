package com.ysh061109.cola.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 콜라 거품과 방울. 속도는 서버가 보낸 방향 × 속도를 그대로 씁니다. */
public class FoamParticle extends TextureSheetParticle {
	private final boolean drop;

	public FoamParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, boolean drop) {
		super(level, x, y, z, dx, dy, dz);
		this.drop = drop;
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.lifetime = drop ? 12 + random.nextInt(8) : 14 + random.nextInt(14);
		this.quadSize = drop ? 0.05f + random.nextFloat() * 0.04f : 0.12f + random.nextFloat() * 0.12f;
		this.gravity = drop ? 0.55f : 0.08f;
		this.friction = drop ? 0.98f : 0.9f;
		this.hasPhysics = true;
		float shade = drop ? 0.9f : 0.97f + random.nextFloat() * 0.03f;
		this.setColor(shade, drop ? 0.72f : shade, drop ? 0.55f : shade);
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (!drop) {
			this.quadSize *= 1.03f;
			this.alpha = Math.max(0f, 1f - (float) age / lifetime);
		}
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
