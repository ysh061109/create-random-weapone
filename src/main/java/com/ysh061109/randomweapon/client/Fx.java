package com.ysh061109.randomweapon.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Little 2D particle system for the slot machine: sparks, coins, confetti, twinkles and shock rings. */
final class Fx {
	private enum Kind { SPARK, COIN, CONFETTI, STAR, RING }

	private static final class P {
		Kind kind;
		float x, y, vx, vy, spin;
		int age, life, color;
	}

	private static final Random RANDOM = new Random();
	private static final List<P> LIST = new ArrayList<>();

	private Fx() {}

	static void clear() {
		LIST.clear();
	}

	private static P add(Kind kind, float x, float y, float vx, float vy, int life, int color) {
		P p = new P();
		p.kind = kind;
		p.x = x;
		p.y = y;
		p.vx = vx;
		p.vy = vy;
		p.life = life;
		p.color = color;
		p.spin = RANDOM.nextFloat() * 6.28f;
		LIST.add(p);
		return p;
	}

	static void sparks(float x, float y, int count, int color) {
		for (int i = 0; i < count; i++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2;
			float speed = 2f + RANDOM.nextFloat() * 6f;
			add(Kind.SPARK, x, y, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed - 2f,
				10 + RANDOM.nextInt(16), RANDOM.nextInt(4) == 0 ? 0xFFFFFFFF : color);
		}
	}

	/** Coins spraying up and falling back down. */
	static void coins(float x, float y, int count) {
		for (int i = 0; i < count; i++)
			add(Kind.COIN, x + RANDOM.nextInt(40) - 20, y, (RANDOM.nextFloat() - 0.5f) * 11f,
				-4f - RANDOM.nextFloat() * 7f, 30 + RANDOM.nextInt(20), 0xFFFFC83D);
	}

	static void confetti(float halfWidth, int count) {
		for (int i = 0; i < count; i++)
			add(Kind.CONFETTI, (RANDOM.nextFloat() * 2 - 1) * halfWidth, -20 - RANDOM.nextInt(70),
				(RANDOM.nextFloat() - 0.5f) * 3f, RANDOM.nextFloat() * 2f, 40 + RANDOM.nextInt(25),
				0xFF000000 | Mth.hsvToRgb(RANDOM.nextFloat(), 0.8f, 1f));
	}

	static void star(float x, float y, int color) {
		add(Kind.STAR, x, y, 0, 0, 8 + RANDOM.nextInt(6), color);
	}

	static void ring(float x, float y, int color) {
		add(Kind.RING, x, y, 0, 0, 12, color);
	}

	static void tick() {
		for (Iterator<P> it = LIST.iterator(); it.hasNext(); ) {
			P p = it.next();
			p.x += p.vx;
			p.y += p.vy;
			if (p.kind == Kind.SPARK || p.kind == Kind.COIN)
				p.vy += 0.6f;
			if (p.kind == Kind.CONFETTI) {
				p.vy = Math.min(p.vy + 0.2f, 2.6f);
				p.vx = p.vx * 0.96f + Mth.sin(p.spin + p.age * 0.4f) * 0.4f;
			}
			if (++p.age >= p.life)
				it.remove();
		}
	}

	static void render(GuiGraphics g, float partial) {
		PoseStack pose = g.pose();
		for (P p : LIST) {
			float age = p.age + partial;
			pose.pushPose();
			pose.translate(p.x + p.vx * partial, p.y + p.vy * partial, 0);
			switch (p.kind) {
				case SPARK -> {
					int size = p.life - p.age > 7 ? 3 : 2;
					g.fill(0, 0, size, size, p.color);
				}
				case COIN -> {
					// squashing the width makes the coin look like it is flipping
					pose.scale(Math.max(0.18f, Math.abs(Mth.cos(p.spin + age * 0.55f))), 1f, 1f);
					disc(g, 5, 0xFF8A5A00);
					disc(g, 4, 0xFFFFC83D);
					g.fill(-1, -3, 1, 3, 0xFFFFF0A0);
				}
				case CONFETTI -> {
					pose.mulPose(Axis.ZP.rotation(p.spin + age * 0.35f));
					g.fill(-3, -1, 3, 2, p.color);
				}
				case STAR -> {
					float grow = Mth.sin((float) Math.PI * Math.min(1f, age / p.life));
					int r = Math.round(7 * grow);
					g.fill(-r, 0, r + 1, 1, p.color);
					g.fill(0, -r, 1, r + 1, p.color);
					g.fill(-1, -1, 2, 2, 0xFFFFFFFF);
				}
				case RING -> {
					float f = Math.min(1f, age / p.life);
					float radius = 12 + 150 * (1 - (1 - f) * (1 - f));
					int color = (p.color & 0x00FFFFFF) | ((int) (220 * (1 - f)) << 24);
					for (int i = 0; i < 72; i++) {
						double a = i * Math.PI / 36;
						int x = (int) Math.round(Math.cos(a) * radius), y = (int) Math.round(Math.sin(a) * radius);
						g.fill(x - 2, y - 2, x + 2, y + 2, color);
					}
				}
			}
			pose.popPose();
		}
	}

	private static void disc(GuiGraphics g, int r, int color) {
		g.fill(-r + 2, -r, r - 2, r, color);
		g.fill(-r, -r + 2, r, r - 2, color);
		g.fill(-r + 1, -r + 1, r - 1, r - 1, color);
	}
}
