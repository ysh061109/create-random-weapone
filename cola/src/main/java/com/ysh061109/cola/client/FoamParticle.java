package com.ysh061109.cola.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/**
 * 콜라 거품 덩어리와 갈색 방울. 거품은 처음엔 작고 빽빽하다가 빠르게 속도를 잃으며 부풀어 오르고, 한참 뒤에야 무게 때문에
 * 가라앉으며 흩어집니다. 방울은 작고 무거워서 포물선을 그리며 떨어집니다.
 */
public class FoamParticle extends TextureSheetParticle {
	public enum Kind { FOAM, DROP, MIST, STREAM }

	private final boolean drop;
	private final Kind kind;
	private final float startSize, endSize, spin;

	public FoamParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, Kind kind) {
		super(level, x, y, z, dx, dy, dz);
		this.kind = kind;
		this.drop = kind == Kind.DROP || kind == Kind.STREAM;
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.hasPhysics = true;
		if (kind == Kind.STREAM) {
			this.lifetime = 14 + random.nextInt(9);
			this.startSize = this.endSize = 0.06f + random.nextFloat() * 0.04f;
			this.gravity = 0.8f;
			this.friction = 0.93f;
			this.spin = 0;
		} else if (kind == Kind.MIST) {
			this.lifetime = 8 + random.nextInt(7);
			this.startSize = 0.07f + random.nextFloat() * 0.04f;
			this.endSize = 0.28f + random.nextFloat() * 0.18f;
			this.gravity = -0.02f;
			this.friction = 0.9f;
			this.spin = 0;
				// 흔든 콜라의 탄산 안개는 하얗지 않고 어두운 갈색 연기처럼 보인다
				this.rCol = 0.34f;
				this.gCol = 0.22f;
				this.bCol = 0.14f;
		} else if (drop) {
			this.lifetime = 14 + random.nextInt(14);
			this.startSize = this.endSize = 0.05f + random.nextFloat() * 0.05f;
			this.gravity = 1.5f;
			this.friction = 0.985f;
			this.spin = 0;
		} else {
			this.lifetime = 20 + random.nextInt(18);
			this.startSize = 0.10f + random.nextFloat() * 0.06f;
			this.endSize = 0.42f + random.nextFloat() * 0.34f;
			this.gravity = 0f;
			this.friction = 0.88f;
			this.spin = (random.nextFloat() - 0.5f) * 0.18f;
			this.roll = random.nextFloat() * 6.2832f;
			this.oRoll = roll;
		}
		this.quadSize = startSize;
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (kind == Kind.STREAM || kind == Kind.DROP)
			return;
		float t = (float) age / lifetime;
		if (kind == Kind.MIST) {
			this.quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
			this.alpha = 1f - t;
			return;
		}
		this.quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t); // 처음에 확 부풀고 점점 천천히
		this.gravity = Math.min(0.5f, t * t * 0.9f); // 시간이 갈수록 무거워져 가라앉는다
		this.oRoll = roll;
		this.roll += spin;
		this.alpha = t < 0.55f ? 1f : Math.max(0f, 1f - (t - 0.55f) / 0.45f);
		float tint = 1f - 0.12f * t; // 늙을수록 살짝 탁해진다
		this.rCol = tint;
		this.gCol = tint * 0.98f;
		this.bCol = tint * 0.92f;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
