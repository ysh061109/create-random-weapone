package com.ysh061109.launcher.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/**
 * 미사일 폭발·연기 꼬리·표적 표시 파티클. 모두 직접 그린 텍스처를 쓰고, 종류마다 수명·크기 변화·색 변화가 다릅니다.
 * CORE와 MARK는 크기를 속도의 y값으로 받습니다(0이면 기본 크기).
 */
public class FxParticle extends TextureSheetParticle {
	public enum Kind { FIRE, SMOKE, CORE, MARK, DOT, SPARK, FLAME, TRAIL }

	private final Kind kind;
	private final float startSize, endSize, spin;

	public FxParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, Kind kind) {
		super(level, x, y, z, 0, 0, 0);
		this.kind = kind;
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.hasPhysics = false;
		float s;
		switch (kind) {
			case FIRE -> {
				lifetime = 16 + random.nextInt(12);
				startSize = 0.7f + random.nextFloat() * 0.5f;
				endSize = 0.1f;
				friction = 0.88f;
				gravity = -0.02f;
			}
			case SMOKE -> {
				lifetime = 44 + random.nextInt(30);
				startSize = 0.7f + random.nextFloat() * 0.4f;
				endSize = 2.0f + random.nextFloat() * 1.2f;
				friction = 0.93f;
				gravity = -0.012f;
			}
			case CORE -> {
				s = dy > 0 ? (float) dy : 3.0f;
				xd = yd = zd = 0;
				lifetime = 8 + (int) Math.min(10, s);
				startSize = s * 0.5f;
				endSize = s;
			}
			case MARK -> {
				s = dy > 0 ? (float) dy : 0.9f;
				xd = yd = zd = 0;
				lifetime = 5;
				startSize = endSize = s;
			}
			case DOT -> {
				lifetime = 12;
				startSize = endSize = 0.2f;
				friction = 1f;
			}
			case SPARK -> {
				lifetime = 12 + random.nextInt(10);
				startSize = 0.16f + random.nextFloat() * 0.06f;
				endSize = 0.02f;
				gravity = 0.5f;
				friction = 0.96f;
			}
			case FLAME -> {
				lifetime = 6 + random.nextInt(3);
				startSize = 0.34f + random.nextFloat() * 0.12f;
				endSize = 0.05f;
				friction = 0.8f;
			}
			default -> { // TRAIL: 오래 남는 흰 연기
				lifetime = 36 + random.nextInt(14);
				startSize = 0.3f;
				endSize = 1.0f + random.nextFloat() * 0.5f;
				friction = 0.9f;
				gravity = -0.004f;
			}
		}
		this.spin = (random.nextFloat() - 0.5f) * 0.2f;
		this.roll = this.oRoll = random.nextFloat() * 6.2832f;
		this.quadSize = startSize;
		this.pickSprite(sprites);
		if (kind == Kind.TRAIL) {
			rCol = 0.92f; gCol = 0.92f; bCol = 0.94f;
		}
	}

	@Override
	public void tick() {
		super.tick();
		float t = (float) age / lifetime;
		oRoll = roll;
		roll += spin;
		switch (kind) {
			case FIRE -> {
				quadSize = startSize + (endSize - startSize) * t;
				rCol = 1f;
				gCol = Math.max(0.15f, 1f - t * 0.85f);
				bCol = Math.max(0.05f, 0.7f - t * 0.9f);
				alpha = 1f - t * t;
			}
			case SMOKE -> {
				quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
				float c = 1f - 0.5f * t;
				rCol = gCol = bCol = c;
				alpha = t < 0.15f ? t / 0.15f * 0.9f : 0.9f * (1f - (t - 0.15f) / 0.85f);
			}
			case CORE -> {
				quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
				alpha = 1f - t;
			}
			case MARK -> {
				roll = oRoll = 0;
				quadSize = startSize * (1f + 0.06f * (float) Math.sin(age * 1.6));
				alpha = 1f;
			}
			case DOT -> alpha = 1f - t;
			case SPARK -> {
				quadSize = startSize + (endSize - startSize) * t;
				alpha = 1f - t;
			}
			case FLAME -> {
				quadSize = startSize + (endSize - startSize) * t;
				gCol = 1f - t * 0.6f;
				bCol = 0.8f - t * 0.8f;
			}
			default -> {
				quadSize = startSize + (endSize - startSize) * (float) Math.sqrt(t);
				alpha = 0.8f * (1f - t);
			}
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return switch (kind) {
			case FIRE, CORE, MARK, DOT, SPARK, FLAME -> 0xF000F0;
			default -> super.getLightColor(partialTick);
		};
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
