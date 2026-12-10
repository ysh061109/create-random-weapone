package com.ysh061109.randomweapon.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.randomweapon.Roulette;
import com.ysh061109.randomweapon.Tier;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** The on-screen slot machine and the small "next roll" timer. */
public final class RouletteHud {
	private static final int REELS = 3;
	private static final int REEL_W = 40, REEL_H = 52, GAP = 6, SPACING = 30;
	private static final int PANEL_W = REELS * REEL_W + (REELS - 1) * GAP + 28;
	private static final int PANEL_H = REEL_H + 34;
	private static final int HOLD_TICKS = 40, FADE_TICKS = 8;
	/** Fraction of the spin at which each reel stops. */
	private static final float[] STOPS = {0.60f, 0.78f, 1.0f};

	private static final Random RANDOM = new Random();
	private static final List<Spark> SPARKS = new ArrayList<>();
	private static final ItemStack[][] STRIPS = new ItemStack[REELS][];

	private static boolean active;
	private static int age, spinTicks, intervalTicks, untilNext;
	private static ItemStack result = ItemStack.EMPTY;
	private static ItemStack current = ItemStack.EMPTY;
	private static Tier tier = Tier.COMMON;
	private static final int[] lastIndex = new int[REELS];

	private static final class Spark {
		float x, y, vx, vy;
		int life, color;
	}

	private RouletteHud() {}

	public static void start(SpinPacket packet) {
		List<ItemStack> pool = packet.items().stream().map(id -> icon(id.toString())).toList();
		result = icon(packet.result().toString());
		tier = Tier.of(packet.result());
		spinTicks = Math.max(10, packet.spinTicks());
		intervalTicks = packet.intervalTicks();
		untilNext = spinTicks + intervalTicks;
		age = 0;
		active = true;
		SPARKS.clear();
		for (int reel = 0; reel < REELS; reel++) {
			int length = 16 + reel * 8;
			STRIPS[reel] = new ItemStack[length + 3];
			for (int i = 0; i < STRIPS[reel].length; i++)
				STRIPS[reel][i] = pool.get(RANDOM.nextInt(pool.size()));
			STRIPS[reel][length] = result;
			lastIndex[reel] = 0;
		}
	}

	private static ItemStack icon(String id) {
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(id)));
		if (Roulette.WRENCH_ID.toString().equals(id))
			stack.enchant(Enchantments.SHARPNESS, 5);
		return stack;
	}

	public static void reset() {
		active = false;
		current = ItemStack.EMPTY;
		untilNext = 0;
		SPARKS.clear();
	}

	// ------------------------------------------------------------------ logic (20 tps)

	public static void tick() {
		if (untilNext > 0)
			untilNext--;
		for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ) {
			Spark s = it.next();
			s.x += s.vx;
			s.y += s.vy;
			s.vy += 0.35f;
			s.vx *= 0.96f;
			if (--s.life <= 0)
				it.remove();
		}
		if (!active)
			return;
		age++;

		boolean clicked = false;
		for (int reel = REELS - 1; reel >= 0; reel--) {
			int stopAt = stopTick(reel);
			if (age == stopAt) {
				play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8f + reel * 0.2f, 0.9f);
				play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.9f + reel * 0.25f, 0.5f);
				burst((reel - 1) * (REEL_W + GAP), 0, 8, tier.color);
			}
			int index = (int) position(reel, age);
			if (age < stopAt && index != lastIndex[reel] && !clicked) {
				play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.2f + 0.6f * age / spinTicks, 0.45f);
				clicked = true;
			}
			lastIndex[reel] = index;
		}

		if (age == spinTicks) {
			current = result;
			celebrate();
		}
		if (tier == Tier.LEGENDARY && age > spinTicks && age < spinTicks + 24 && age % 4 == 0)
			burst(RANDOM.nextInt(PANEL_W) - PANEL_W / 2, RANDOM.nextInt(40) - 20, 14, rainbow(age * 0.07f));
		if (age >= spinTicks + HOLD_TICKS + FADE_TICKS)
			active = false;
	}

	private static void celebrate() {
		switch (tier) {
			case LEGENDARY -> {
				play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
				play(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1f);
				burst(0, 0, 70, tier.color);
			}
			case EPIC -> {
				play(SoundEvents.PLAYER_LEVELUP, 1.3f, 0.8f);
				burst(0, 0, 40, tier.color);
			}
			case RARE -> {
				play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1f);
				play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, 1f);
				burst(0, 0, 24, tier.color);
			}
			default -> {
				play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.1f, 1f);
				burst(0, 0, 14, tier.color);
			}
		}
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	private static void burst(int x, int y, int count, int color) {
		for (int i = 0; i < count; i++) {
			Spark s = new Spark();
			double angle = RANDOM.nextDouble() * Math.PI * 2;
			float speed = 1.5f + RANDOM.nextFloat() * 4.5f;
			s.x = x;
			s.y = y;
			s.vx = (float) Math.cos(angle) * speed;
			s.vy = (float) Math.sin(angle) * speed - 2f;
			s.life = 12 + RANDOM.nextInt(14);
			s.color = RANDOM.nextInt(4) == 0 ? 0xFFFFFFFF : color;
			SPARKS.add(s);
		}
	}

	private static int stopTick(int reel) {
		return Math.round(spinTicks * STOPS[reel]);
	}

	/** Reel position in items: fast at first, slows down, then bounces slightly past the result. */
	private static float position(int reel, float time) {
		int target = STRIPS[reel].length - 3;
		float x = Mth.clamp(time / stopTick(reel), 0f, 1f);
		float c = 0.9f; // overshoot strength
		float t = x - 1f;
		float eased = 1f + (c + 1f) * t * t * t + c * t * t;
		return target * eased;
	}

	// ------------------------------------------------------------------ rendering

	public static void render(GuiGraphics g, float partialTick, int width, int height) {
		if (active)
			renderMachine(g, partialTick, width, height);
	}

	private static void renderMachine(GuiGraphics g, float partialTick, int width, int height) {
		Font font = Minecraft.getInstance().font;
		float time = age + partialTick;
		float in = Mth.clamp(time / 6f, 0f, 1f);
		float out = Mth.clamp((time - spinTicks - HOLD_TICKS) / FADE_TICKS, 0f, 1f);
		boolean done = age >= spinTicks;
		float since = Math.max(0f, time - spinTicks);
		int accent = done ? (tier == Tier.LEGENDARY ? rainbow(time * 0.05f) : tier.color) : 0xFFFFC83D;

		// slides down from above the screen, and back up when finished
		float slide = (1f - (1f - in) * (1f - in)) * (1f - out * out);
		int restY = Math.max(14, height / 10);
		int top = Math.round(Mth.lerp(slide, -PANEL_H - 40f, restY));
		int cx = width / 2;
		int cy = top + 22 + REEL_H / 2;
		if (done && since < 5f && tier.ordinal() >= Tier.EPIC.ordinal())
			cx += Math.round(Mth.sin(since * 7f) * (5f - since));

		if (done && tier != Tier.COMMON && out < 1f)
			drawRays(g, cx, cy, time, withAlpha(accent, (int) (46 * (1f - out))));

		int left = cx - PANEL_W / 2;
		g.fill(left - 4, top - 4, left + PANEL_W + 4, top + PANEL_H + 4, 0x60000000);
		g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, accent);
		g.fillGradient(left, top, left + PANEL_W, top + PANEL_H, 0xFF5A1620, 0xFF24070E);
		drawBulbs(g, left, top, done, time);
		g.drawCenteredString(font, Component.translatable("randomweapon.hud.title"), cx, top + 8, 0xFFFFE9A8);

		int reelsLeft = cx - (REELS * REEL_W + (REELS - 1) * GAP) / 2;
		for (int reel = 0; reel < REELS; reel++)
			drawReel(g, reel, reelsLeft + reel * (REEL_W + GAP), top + 22, time, done, accent);

		// win line pointers
		for (int i = 0; i < 5; i++) {
			g.fill(reelsLeft - 9 + i, cy - 4 + i, reelsLeft - 8 + i, cy + 5 - i, accent);
			int rx = cx + (cx - reelsLeft) + 8 - i;
			g.fill(rx, cy - 4 + i, rx + 1, cy + 5 - i, accent);
		}

		// result name, popping in under the machine
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(cx, top + PANEL_H + 14, 300);
		if (done) {
			float pop = Mth.clamp(since / 5f, 0f, 1f);
			float scale = 1.35f + (1f - pop) * 1.1f;
			pose.scale(scale, scale, 1f);
		}
		g.drawCenteredString(font, label(done), 0, -4, done ? accent : 0xFFBBBBBB);
		pose.popPose();

		if (done && since < 4f)
			g.fill(0, 0, width, height, withAlpha(accent, (int) ((tier == Tier.LEGENDARY ? 90 : 40) * (1f - since / 4f))));

		pose.pushPose();
		pose.translate(0, 0, 400);
		for (Spark s : SPARKS) {
			int x = Math.round(cx + s.x + s.vx * partialTick);
			int y = Math.round(cy + s.y + s.vy * partialTick);
			int size = s.life > 8 ? 3 : 2;
			g.fill(x, y, x + size, y + size, s.color);
		}
		pose.popPose();
	}

	private static Component label(boolean done) {
		if (!done)
			return Component.translatable("randomweapon.hud.rolling");
		if (Roulette.WRENCH_ID.equals(BuiltInRegistries.ITEM.getKey(result.getItem())))
			return Component.translatable("randomweapon.hud.wrench");
		if (tier == Tier.LEGENDARY)
			return Component.translatable("randomweapon.hud.legendary", result.getHoverName());
		return result.getHoverName();
	}

	private static void drawReel(GuiGraphics g, int reel, int x, int y, float time, boolean done, int accent) {
		int stopAt = stopTick(reel);
		boolean stopped = time >= stopAt;
		g.fill(x - 1, y - 1, x + REEL_W + 1, y + REEL_H + 1, stopped ? accent : 0xFF8A6A2A);
		g.fillGradient(x, y, x + REEL_W, y + REEL_H, 0xFFF8F1DC, 0xFFE4D8B4);

		float pos = position(reel, time);
		float speed = Math.abs(position(reel, time + 0.5f) - position(reel, time - 0.5f));
		int cy = y + REEL_H / 2;
		g.enableScissor(x, y, x + REEL_W, y + REEL_H);
		ItemStack[] strip = STRIPS[reel];
		for (int i = (int) pos - 1; i <= (int) pos + 2; i++) {
			if (i < 0 || i >= strip.length)
				continue;
			float offset = (pos - i) * SPACING;
			float scale = 1.75f - Math.min(Math.abs(offset) / SPACING, 1f) * 0.45f;
			if (done && i == strip.length - 3)
				scale *= 1f + 0.08f * Mth.sin(time * 0.6f);
			PoseStack pose = g.pose();
			pose.pushPose();
			pose.translate(x + REEL_W / 2f, cy + offset, 0);
			// stretched vertically while moving fast, as a cheap motion blur
			pose.scale(scale, scale * (1f + Math.min(speed, 1.2f) * 0.35f), 1f);
			g.renderItem(strip[i], -8, -8);
			pose.popPose();
		}
		g.disableScissor();

		// shading at the top and bottom makes the strip look like a drum
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(0, 0, 250);
		g.fillGradient(x, y, x + REEL_W, y + 14, 0xC0200A04, 0x00200A04);
		g.fillGradient(x, y + REEL_H - 14, x + REEL_W, y + REEL_H, 0x00200A04, 0xC0200A04);
		float flash = time - stopAt;
		if (flash >= 0f && flash < 4f)
			g.fill(x, y, x + REEL_W, y + REEL_H, withAlpha(0xFFFFFFFF, (int) (170 * (1f - flash / 4f))));
		pose.popPose();
	}

	private static void drawBulbs(GuiGraphics g, int left, int top, boolean done, float time) {
		int step = 10;
		int index = 0;
		int phase = (int) (time / (done ? 3f : 2f));
		for (int x = left + 3; x < left + PANEL_W - 4; x += step, index++) {
			bulb(g, x, top + 1, index, phase, done);
			bulb(g, x, top + PANEL_H - 4, index + 1, phase, done);
		}
		for (int y = top + 12; y < top + PANEL_H - 8; y += step, index++) {
			bulb(g, left + 2, y, index, phase, done);
			bulb(g, left + PANEL_W - 5, y, index + 1, phase, done);
		}
	}

	private static void bulb(GuiGraphics g, int x, int y, int index, int phase, boolean done) {
		boolean lit = done ? (phase % 2 == 0) : Math.floorMod(index - phase, 3) == 0;
		int color = !lit ? 0xFF6E4A1C : done && tier == Tier.LEGENDARY ? rainbow(index * 0.09f) : 0xFFFFF3A0;
		g.fill(x, y, x + 3, y + 3, color);
	}

	private static void drawRays(GuiGraphics g, int cx, int cy, float time, int color) {
		PoseStack pose = g.pose();
		for (int i = 0; i < 12; i++) {
			pose.pushPose();
			pose.translate(cx, cy, -50);
			pose.mulPose(Axis.ZP.rotationDegrees(i * 30f + time * 2.5f));
			for (int seg = 0; seg < 12; seg++) {
				int half = 2 + seg;
				g.fill(seg * 12, -half, seg * 12 + 12, half, color);
			}
			pose.popPose();
		}
	}

	/** Icon and countdown next to the hotbar while a roulette weapon is held. */
	public static void renderTimer(GuiGraphics g, int width, int height) {
		if (current.isEmpty() || intervalTicks <= 0)
			return;
		int x = Math.min(width / 2 + 100, width - 46);
		int y = height - 21;
		g.fill(x, y, x + 44, y + 20, 0x90000000);
		g.renderItem(current, x + 2, y + 1);
		int seconds = Mth.positiveCeil(untilNext / 20f);
		g.drawString(Minecraft.getInstance().font, Component.translatable("randomweapon.hud.next", seconds),
			x + 21, y + 5, 0xFFFFFFFF);
		int bar = Math.round(40 * Mth.clamp(untilNext / (float) intervalTicks, 0f, 1f));
		g.fill(x + 2, y + 17, x + 2 + bar, y + 19, seconds <= 3 ? 0xFFFF5555 : 0xFFFFC83D);
	}

	private static int rainbow(float hue) {
		return 0xFF000000 | Mth.hsvToRgb(hue - Mth.floor(hue), 0.75f, 1f);
	}

	private static int withAlpha(int color, int alpha) {
		return (color & 0x00FFFFFF) | (Mth.clamp(alpha, 0, 255) << 24);
	}
}
