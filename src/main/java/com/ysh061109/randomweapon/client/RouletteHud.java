package com.ysh061109.randomweapon.client;

import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.randomweapon.ClientConfig;
import com.ysh061109.randomweapon.EnchantRoll;
import com.ysh061109.randomweapon.Reels;
import com.ysh061109.randomweapon.Roulette;
import com.ysh061109.randomweapon.Sounds;
import com.ysh061109.randomweapon.Tier;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.registries.RegistryObject;

/** The on-screen slot machine and the small "next roll" timer. */
public final class RouletteHud {
	// Machine layout in its own coordinates: x = 0 is the middle, y = 0 the top of the sign.
	private static final int REELS = 3;
	private static final int REEL_W = 52, REEL_H = 62, GAP = 7, SPACING = 36;
	private static final int REELS_TOP = 36, REEL_CY = REELS_TOP + REEL_H / 2;
	private static final int HALF_W = (REELS * REEL_W + (REELS - 1) * GAP) / 2 + 18;
	private static final int BODY_TOP = 24, BODY_BOTTOM = REELS_TOP + REEL_H + 36;
	private static final int HOLD_TICKS = 44, FADE_TICKS = 10;
	/** How long a miss stays on screen before the reels start again. */
	private static final int MISS_TICKS = 10;
	/** Fraction of the spin at which each reel stops. The last one keeps you waiting. */
	private static final float[] STOPS = {0.48f, 0.64f, 1.0f};
	private static final int GOLD = 0xFFFFC83D;

	private static final Random RANDOM = new Random();
	/** What a reel can show: an item (ammo) or one of the drawn enchantment pictures. */
	/** {@code name} and {@code color} are what the little screen shows while this passes by. */
	private record Icon(ItemStack item, ResourceLocation texture, Component name, int color) {
		void draw(GuiGraphics g) {
			if (texture == null) {
				g.renderItem(item, -8, -8);
			} else {
				// Create's own cannon between the two drawn layers
				layer(g, new ResourceLocation(texture.getNamespace(), texture.getPath().replace(".png", "_bg.png")));
				PoseStack pose = g.pose();
				pose.pushPose();
				// turned around so that the muzzle points at the effects in the upper right; a half turn also
				// flips the depth the item is drawn at, which the z offset makes up for
				pose.translate(-1.5f, 1.5f, 300f);
				pose.scale(0.95f, 0.95f, 1f);
				pose.mulPose(Axis.YP.rotationDegrees(180f));
				g.renderItem(cannonIcon(), -8, -8);
				pose.popPose();
				pose.pushPose();
				pose.translate(0, 0, 200);
				layer(g, texture);
				pose.popPose();
			}
		}
	}

	private static void layer(GuiGraphics g, ResourceLocation texture) {
		RenderSystem.enableBlend();
		g.blit(texture, -8, -8, 16, 16, 0f, 0f, 64, 64, 64, 64);
	}

	private static ItemStack cannonIcon;

	private static ItemStack cannonIcon() {
		if (cannonIcon == null)
			cannonIcon = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("create", "potato_cannon")));
		return cannonIcon;
	}

	private final Icon[][] strips = new Icon[REELS][];
	private final int[] lastIndex = new int[REELS];
	private final Fx fx = new Fx();
	private List<Icon> pool = List.of();
	/** Three per spin, as decided by the server. */
	private List<Icon> stops = List.of();
	private int round, rounds, roundStart;
	private boolean ticket;

	private boolean active;
	private int age, spinTicks;
	private Icon result;
	private Tier tier = Tier.COMMON;
	/** Name of the enchantment while the machine spins for one, otherwise null. */
	private Component enchant;
	/** -1: the ammo machine stands left of the middle; 1: the enchant machine stands right of it. */
	private final int side;

	/** The two never cover each other. */
	private static final RouletteHud AMMO = new RouletteHud(-1), ENCHANT = new RouletteHud(1);

	// the little timer next to the hotbar
	private static int intervalTicks, untilNext;
	private static ItemStack current = ItemStack.EMPTY;

	/** Set by the capture tool in CI so that it can step the animation frame by frame. */
	public static boolean manual;
	/** Hears every sound the machine plays (also for the capture tool). */
	public static SoundListener listener = (name, pitch, volume) -> {};

	public interface SoundListener {
		void played(String name, float pitch, float volume);
	}

	private RouletteHud(int side) {
		this.side = side;
	}

	public static void start(SpinPacket packet) {
		(packet.isEnchant() ? ENCHANT : AMMO).begin(packet);
	}

	private void begin(SpinPacket packet) {
		if (this == AMMO && active && age < spinTicks)
			current = result.item(); // an unfinished spin is cut short: still show what it gave
		pool = packet.items().stream().map(RouletteHud::icon).toList();
		stops = packet.stops().stream().map(RouletteHud::icon).toList();
		enchant = packet.label();
		result = icon(packet.result());
		tier = Tier.values()[Mth.clamp(packet.tier(), 0, Tier.values().length - 1)];
		spinTicks = Math.max(10, packet.spinTicks());
		ticket = packet.ticket();
		if (this == AMMO) {
			intervalTicks = packet.intervalTicks();
			untilNext = intervalTicks;
		}
		age = 0;
		round = 0;
		rounds = stops.size() / REELS;
		roundStart = 0;
		active = true;
		fx.clear();
		buildStrips();
		play(Sounds.LEVER, 1f, 1f);
	}

	/** Reel contents for the current spin; a respin starts from what the reel is showing. */
	private void buildStrips() {
		for (int reel = 0; reel < REELS; reel++) {
			int length = round == 0 ? 20 + reel * 10 : 10 + reel * 5;
			Icon[] strip = new Icon[length + 3];
			for (int i = 0; i < strip.length; i++)
				strip[i] = pool.get(RANDOM.nextInt(pool.size()));
			if (round > 0)
				strip[0] = stops.get((round - 1) * REELS + reel);
			strip[length] = stops.get(round * REELS + reel);
			strips[reel] = strip;
			lastIndex[reel] = 0;
		}
	}

	private boolean lastRound() {
		return round == rounds - 1;
	}

	private int roundTicks() {
		return round == 0 ? Math.max(10, spinTicks - (rounds - 1) * Reels.RESPIN_TICKS) : Reels.RESPIN_TICKS;
	}

	private static Icon icon(ResourceLocation id) {
		if (id.getPath().startsWith("textures/"))
			return enchantIcon(id);
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
		boolean wrench = Roulette.WRENCH_ID.equals(id);
		if (wrench)
			stack.enchant(Enchantments.SHARPNESS, 5);
		Component name = wrench ? Component.translatable("randomweapon.hud.wrench") : stack.getHoverName();
		return new Icon(stack, null, name, Tier.of(id).color);
	}

	/** The picture's file name says which enchantment and level it stands for: .../power_3.png */
	private static Icon enchantIcon(ResourceLocation texture) {
		String file = texture.getPath().substring(texture.getPath().lastIndexOf('/') + 1).replace(".png", "");
		int split = file.lastIndexOf('_');
		String path = file.substring(0, split);
		int level = Integer.parseInt(file.substring(split + 1));
		Component name = Component.literal(file);
		for (EnchantRoll.Option option : EnchantRoll.ALL)
			if (option.enchantment().getPath().equals(path))
				name = Component.literal(option.get().getFullname(level).getString()); // drop its grey style
		Tier look = level >= 4 ? Tier.LEGENDARY : level == 3 ? Tier.EPIC : level == 2 ? Tier.RARE : Tier.COMMON;
		return new Icon(ItemStack.EMPTY, texture, name, look.color);
	}

	public static void reset() {
		for (RouletteHud machine : new RouletteHud[] {AMMO, ENCHANT}) {
			machine.active = false;
			machine.fx.clear();
		}
		current = ItemStack.EMPTY;
		untilNext = 0;
	}

	// ------------------------------------------------------------------ logic (20 tps)

	public static void clientTick() {
		if (!manual)
			tick();
	}

	public static void tick() {
		// the time to the next roll stands still while the reels are deciding
		if (untilNext > 0 && !(AMMO.active && AMMO.age < AMMO.spinTicks))
			untilNext--;
		AMMO.step();
		ENCHANT.step();
	}

	private void step() {
		fx.tick();
		if (!active)
			return;
		age++;
		if (!lastRound() && age - roundStart >= roundTicks()) {
			round++;
			roundStart = age;
			buildStrips();
			play(Sounds.LEVER, 1f + 0.06f * round, 0.8f);
		}
		int local = age - roundStart;

		boolean clicked = false;
		for (int reel = REELS - 1; reel >= 0; reel--) {
			int stopAt = stopTick(reel);
			if (local == stopAt) {
				play(Sounds.STOP, 0.9f + reel * 0.12f, 1f);
				float x = reelX(reel) + REEL_W / 2f;
				fx.sparks(x, REEL_CY + REEL_H / 2f, 14, GOLD);
				fx.coins(x, REEL_CY + 20, 3);
			}
			int index = (int) position(reel, local);
			if (local < stopAt && index != lastIndex[reel] && !clicked) {
				play(Sounds.TICK, 0.85f + 0.5f * local / roundTicks(), 0.7f);
				clicked = true;
			}
			lastIndex[reel] = index;
		}
		if (local == stopTick(1)) {
			float seconds = (stopTick(REELS - 1) - local) / 20f;
			play(Sounds.RISER, Mth.clamp(1.05f / Math.max(0.2f, seconds), 0.6f, 1.8f), 0.9f);
		}
		if (age < spinTicks && age % 3 == 0)
			fx.star(RANDOM.nextInt(HALF_W * 2) - HALF_W, RANDOM.nextInt(BODY_BOTTOM), 0xFFFFF3A0);

		if (age == spinTicks) {
			if (this == AMMO)
				current = result.item();
			celebrate();
		}
		if (age > spinTicks && age < spinTicks + HOLD_TICKS)
			afterglow(age - spinTicks);
		if (age >= spinTicks + HOLD_TICKS + FADE_TICKS)
			active = false;
	}

	private void celebrate() {
		fx.ring(0, REEL_CY, accent(age));
		switch (tier) {
			case LEGENDARY -> {
				play(Sounds.JACKPOT, 1f, 1f);
				fx.sparks(0, REEL_CY, 110, GOLD);
				fx.coins(0, REEL_CY, 60);
				fx.confetti(HALF_W + 80, 110);
			}
			case EPIC -> {
				play(Sounds.WIN_BIG, 1f, 1f);
				fx.sparks(0, REEL_CY, 70, tier.color);
				fx.coins(0, REEL_CY, 30);
				fx.confetti(HALF_W + 40, 55);
			}
			case RARE -> {
				play(Sounds.WIN_BIG, 1.2f, 0.7f);
				fx.sparks(0, REEL_CY, 45, tier.color);
				fx.coins(0, REEL_CY, 16);
				fx.confetti(HALF_W, 25);
			}
			default -> {
				play(Sounds.WIN_SMALL, 1f, 0.9f);
				fx.sparks(0, REEL_CY, 26, tier.color);
				fx.coins(0, REEL_CY, 8);
			}
		}
	}

	private void afterglow(int since) {
		if (since % 2 == 0)
			fx.star(RANDOM.nextInt(HALF_W * 2 + 30) - HALF_W - 15, RANDOM.nextInt(BODY_BOTTOM + 10) - 5,
				accent(age + since));
		if (tier == Tier.LEGENDARY && since % 5 == 0 && since < 36) {
			fx.sparks(RANDOM.nextInt(HALF_W * 2) - HALF_W, RANDOM.nextInt(70), 22, rainbow(since * 0.06f));
			fx.coins(RANDOM.nextInt(HALF_W * 2) - HALF_W, BODY_BOTTOM - 10, 7);
			if (since % 10 == 0) {
				fx.ring(0, REEL_CY, rainbow(since * 0.04f));
				play(Sounds.COIN, 0.9f + RANDOM.nextFloat() * 0.4f, 0.7f);
			}
		}
	}

	private static void play(RegistryObject<SoundEvent> sound, float pitch, float volume) {
		float scaled = volume * ClientConfig.VOLUME.get().floatValue();
		listener.played(sound.getId().getPath(), pitch, scaled);
		if (scaled > 0f)
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), pitch, scaled));
	}

	/** When a reel stops, counted from the start of the current spin. */
	private int stopTick(int reel) {
		int window = lastRound() ? roundTicks() : roundTicks() - MISS_TICKS;
		return Math.round(window * STOPS[reel]);
	}

	private int reelX(int reel) {
		return -(REELS * REEL_W + (REELS - 1) * GAP) / 2 + reel * (REEL_W + GAP);
	}

	/** Reel position in items: fast at first, slows down, then bounces slightly past the result. */
	private float position(int reel, float time) {
		int target = strips[reel].length - 3;
		float x = Mth.clamp(time / stopTick(reel), 0f, 1f);
		float c = 0.9f; // overshoot strength
		float t = x - 1f;
		float eased = 1f + (c + 1f) * t * t * t + c * t * t;
		return target * eased;
	}

	// ------------------------------------------------------------------ rendering

	public static void render(GuiGraphics g, float partialTick, int width, int height) {
		for (RouletteHud machine : new RouletteHud[] {AMMO, ENCHANT})
			if (machine.active)
				machine.renderMachine(g, partialTick, width, height);
	}

	private int accent(float time) {
		if (age < spinTicks)
			return GOLD;
		return tier == Tier.LEGENDARY ? rainbow(time * 0.05f) : tier.color;
	}

	private void renderMachine(GuiGraphics g, float partialTick, int width, int height) {
		float time = age + partialTick;
		float in = Mth.clamp(time / 7f, 0f, 1f);
		float out = Mth.clamp((time - spinTicks - HOLD_TICKS) / FADE_TICKS, 0f, 1f);
		boolean done = age >= spinTicks;
		float local = time - roundStart;
		boolean suspense = !done && age - roundStart >= stopTick(1) && age - roundStart < stopTick(REELS - 1);
		float since = Math.max(0f, time - spinTicks);
		int accent = accent(time);
		boolean flashy = ClientConfig.FLASH.get();

		// small enough that two stand next to each other
		float scale = Math.min(Mth.clamp(height / 330f, 0.68f, 1.15f), (width / 2f - 6f) / (2 * HALF_W + 32));
		// drops in with a bounce, and leaves upwards
		float t = in - 1f;
		float drop = 1f + 2.7f * t * t * t + 1.7f * t * t;
		float restY = Math.max(5f, height * 0.025f);
		float top = Mth.lerp(drop, -(BODY_BOTTOM + 30) * scale, restY) - out * out * (BODY_BOTTOM + 40) * scale;
		float cx = width / 2f + side * (HALF_W + 16) * scale;
		if (flashy && suspense)
			cx += Mth.sin(time * 5.5f) * 1.6f * (local - stopTick(1)) / (stopTick(REELS - 1) - stopTick(1));
		if (flashy && done && since < 8f && tier.ordinal() >= Tier.EPIC.ordinal()) {
			cx += Mth.sin(since * 7f) * (8f - since) * 0.8f;
			top += Mth.cos(since * 9f) * (8f - since) * 0.5f;
		}

		// glow around the edges of the screen
		float fade = 1f - out;
		int glow = (int) ((done ? 105 + 45 * Mth.sin(time * 0.7f) : suspense ? 80 + 50 * Mth.sin(time * 1.3f) : 45) * fade);
		edgeGlow(g, width, height, suspense ? 0xFFFF3030 : accent, glow);

		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(cx, top, 0);
		pose.scale(scale, scale, 1f);

		if (done && out < 1f) {
			int alpha = (int) ((tier == Tier.COMMON ? 30 : 60) * fade);
			drawRays(g, REEL_CY, time * 3f, 16, withAlpha(accent, alpha));
			if (tier.ordinal() >= Tier.EPIC.ordinal())
				drawRays(g, REEL_CY, -time * 2f + 11f, 9, withAlpha(0xFFFFFFFF, (int) (38 * fade)));
		}

		drawBody(g, time, done, accent);
		drawLever(g, local, accent);
		drawSign(g, time, done, accent);
		for (int reel = 0; reel < REELS; reel++)
			drawReel(g, reel, local, done, accent, cx, top, scale);
		drawPointers(g, time, accent);
		drawDisplay(g, local, done, since, accent, cx, top, scale);

		pose.pushPose();
		pose.translate(0, 0, 400);
		fx.render(g, partialTick);
		pose.popPose();
		pose.popPose();

		if (flashy && done && since < 5f)
			g.fill(0, 0, width, height,
				withAlpha(accent, (int) ((tier == Tier.LEGENDARY ? 100 : 45) * (1f - since / 5f))));
		if (done && since > 4f)
			drawFlyingItem(g, time, out, cx, top + REEL_CY * scale, width, height, accent);
	}

	private void edgeGlow(GuiGraphics g, int width, int height, int color, int alpha) {
		if (alpha <= 0)
			return;
		int bands = 10, size = 5;
		for (int i = 0; i < bands; i++) {
			int c = withAlpha(color, alpha * (bands - i) * (bands - i) / (bands * bands));
			int a = i * size, b = a + size;
			g.fill(a, a, width - a, b, c);
			g.fill(a, height - b, width - a, height - a, c);
			g.fill(a, b, b, height - b, c);
			g.fill(width - b, b, width - a, height - b, c);
		}
	}

	private void drawRays(GuiGraphics g, int cy, float angle, int count, int color) {
		PoseStack pose = g.pose();
		for (int i = 0; i < count; i++) {
			pose.pushPose();
			pose.translate(0, cy, 0);
			pose.mulPose(Axis.ZP.rotationDegrees(i * 360f / count + angle));
			for (int seg = 0; seg < 16; seg++) {
				int half = 2 + seg;
				g.fill(seg * 14, -half, seg * 14 + 14, half, color);
			}
			pose.popPose();
		}
	}

	/** Rectangle with cut corners. */
	private void plate(GuiGraphics g, int x0, int y0, int x1, int y1, int top, int bottom) {
		g.fill(x0 + 3, y0, x1 - 3, y0 + 1, top);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, top);
		g.fillGradient(x0, y0 + 3, x1, y1 - 3, top, bottom);
		g.fill(x0 + 1, y1 - 3, x1 - 1, y1 - 1, bottom);
		g.fill(x0 + 3, y1 - 1, x1 - 3, y1, bottom);
	}

	private void drawBody(GuiGraphics g, float time, boolean done, int accent) {
		plate(g, -HALF_W - 6, BODY_TOP - 3, HALF_W + 6, BODY_BOTTOM + 6, 0x70000000, 0x70000000);
		plate(g, -HALF_W - 3, BODY_TOP - 3, HALF_W + 3, BODY_BOTTOM + 3, 0xFF2A1400, 0xFF2A1400);
		plate(g, -HALF_W - 2, BODY_TOP - 2, HALF_W + 2, BODY_BOTTOM + 2, 0xFFFFF0A8, 0xFFB87414);
		plate(g, -HALF_W + 2, BODY_TOP + 2, HALF_W - 2, BODY_BOTTOM - 2, accent, accent);
		plate(g, -HALF_W + 4, BODY_TOP + 4, HALF_W - 4, BODY_BOTTOM - 4, 0xFF8E1830, 0xFF2C0612);
		int index = 0;
		int phase = (int) (time / (done ? 3f : 2f));
		for (int x = -HALF_W + 6; x < HALF_W - 8; x += 9)
			bulb(g, x, BODY_BOTTOM - 6, index++, phase, done);
		for (int y = BODY_BOTTOM - 14; y > BODY_TOP + 4; y -= 9)
			bulb(g, HALF_W - 9, y, index++, phase, done);
		for (int y = BODY_BOTTOM - 14; y > BODY_TOP + 4; y -= 9)
			bulb(g, -HALF_W + 5, y, index++, phase, done);
	}

	private void bulb(GuiGraphics g, int x, int y, int index, int phase, boolean done) {
		boolean lit = done ? (index + phase) % 2 == 0 : Math.floorMod(index - phase, 3) == 0;
		int color = !lit ? 0xFF7A4A18 : done && tier == Tier.LEGENDARY ? rainbow(index * 0.07f) : 0xFFFFF6B0;
		if (lit)
			g.fill(x - 1, y - 1, x + 5, y + 5, withAlpha(color, 80));
		g.fill(x, y + 1, x + 4, y + 3, color);
		g.fill(x + 1, y, x + 3, y + 4, color);
	}

	/** The marquee on top, with the name of the game; it turns into the win banner. */
	private void drawSign(GuiGraphics g, float time, boolean done, int accent) {
		int half = HALF_W - 14;
		plate(g, -half - 2, -2, half + 2, 30, 0xFF2A1400, 0xFF2A1400);
		plate(g, -half, 0, half, 28, 0xFFFFF0A8, 0xFFB87414);
		plate(g, -half + 3, 3, half - 3, 25, 0xFF4A0A5A, 0xFF16022A);
		int index = 0;
		int phase = (int) (time / 2f);
		for (int x = -half + 5; x < half - 7; x += 9, index++) {
			bulb(g, x, -1, index, phase, done);
			bulb(g, x, 25, index + 2, phase, done);
		}

		Component text = Component.translatable(ticket ? "randomweapon.hud.ticket"
			: enchant == null ? "randomweapon.hud.title" : "randomweapon.hud.enchant_title");
		boolean banner = done && tier.ordinal() >= Tier.EPIC.ordinal();
		if (banner)
			text = Component.translatable(enchant == null && Tier.isDud(BuiltInRegistries.ITEM.getKey(result.item().getItem()))
				? "randomweapon.hud.congrats"
				: tier == Tier.LEGENDARY ? "randomweapon.hud.jackpot" : "randomweapon.hud.bigwin");
		float size = banner ? 2.0f + 0.2f * Mth.sin(time * 0.9f) : 1.35f;
		wavyText(g, text.getString(), 0, 14, size, time, banner);
	}

	/** Centred text drawn letter by letter, so each letter can hop and change colour. */
	private void wavyText(GuiGraphics g, String text, int x, int y, float scale, float time, boolean wild) {
		Font font = Minecraft.getInstance().font;
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(x, y, 480); // above the coins
		pose.scale(scale, scale, 1f);
		int cursor = -font.width(text) / 2;
		for (int i = 0; i < text.length(); i++) {
			String letter = String.valueOf(text.charAt(i));
			int hop = Math.round(Mth.sin(time * (wild ? 0.9f : 0.35f) - i * 0.7f) * (wild ? 2.2f : 1f));
			int color = wild ? rainbow(time * 0.06f + i * 0.08f)
				: rainbow(0.12f + 0.04f * Mth.sin(time * 0.3f - i * 0.5f));
			g.drawString(font, letter, cursor, -4 + hop, color, true);
			cursor += font.width(letter);
		}
		pose.popPose();
	}

	private void drawLever(GuiGraphics g, float time, int accent) {
		// pulled down during the first few ticks, then springs back
		float pull = time < 5f ? time / 5f : time < 14f ? 1f - (time - 5f) / 9f : 0f;
		int x = HALF_W + 8;
		int pivot = REEL_CY + 16;
		int knob = Math.round(Mth.lerp(pull, pivot - 52, pivot + 20));
		g.fill(HALF_W + 2, pivot - 9, x + 6, pivot + 9, 0xFF2A1400);
		g.fillGradient(HALF_W + 3, pivot - 8, x + 5, pivot + 8, 0xFFFFE080, 0xFF9A6010);
		g.fill(x, Math.min(knob, pivot), x + 4, Math.max(knob, pivot), 0xFFC8C8D0);
		g.fill(x, Math.min(knob, pivot), x + 1, Math.max(knob, pivot), 0xFFFFFFFF);
		plate(g, x - 5, knob - 8, x + 9, knob + 6, 0xFFFF6060, 0xFF8A0010);
		g.fill(x - 2, knob - 6, x + 2, knob - 3, 0xFFFFD0D0);
	}

	private void drawReel(GuiGraphics g, int reel, float time, boolean done, int accent,
		float cx, float top, float scale) {
		int x = reelX(reel), y = REELS_TOP;
		int stopAt = stopTick(reel);
		boolean stopped = time >= stopAt;
		int localAge = age - roundStart;
		boolean hot = reel == REELS - 1 && !done && localAge >= stopTick(1) && localAge < stopTick(REELS - 1);
		boolean missed = !lastRound() && time >= stopTick(REELS - 1);
		int frame = hot ? ((int) (time / 2) % 2 == 0 ? 0xFFFF2020 : 0xFFFFFFFF)
			: missed ? 0xFFFF3030 : stopped ? accent : 0xFF8A6A2A;
		if (hot)
			g.fill(x - 5, y - 5, x + REEL_W + 5, y + REEL_H + 5, 0x70FF3030);
		g.fill(x - 3, y - 3, x + REEL_W + 3, y + REEL_H + 3, 0xFF2A1400);
		g.fill(x - 2, y - 2, x + REEL_W + 2, y + REEL_H + 2, frame);
		g.fillGradient(x, y, x + REEL_W, y + REEL_H / 2, 0xFFD8CBA6, 0xFFFFFBEF);
		g.fillGradient(x, y + REEL_H / 2, x + REEL_W, y + REEL_H, 0xFFFFFBEF, 0xFFD8CBA6);

		float pos = position(reel, time);
		float speed = Math.abs(position(reel, time + 0.5f) - position(reel, time - 0.5f));
		// scissoring ignores the pose, so work out the window on screen
		g.enableScissor(Mth.floor(cx + x * scale), Mth.floor(top + y * scale),
			Mth.ceil(cx + (x + REEL_W) * scale), Mth.ceil(top + (y + REEL_H) * scale));
		Icon[] strip = strips[reel];
		for (int i = (int) pos - 1; i <= (int) pos + 2; i++) {
			if (i < 0 || i >= strip.length)
				continue;
			float offset = (pos - i) * SPACING;
			float size = 2.4f - Math.min(Math.abs(offset) / SPACING, 1f) * 0.8f;
			if (done && i == strip.length - 3)
				size *= 1f + 0.13f * Mth.sin(time * 0.7f);
			PoseStack pose = g.pose();
			pose.pushPose();
			pose.translate(x + REEL_W / 2f, REEL_CY + offset, 0);
			// stretched vertically while moving fast, as a cheap motion blur
			pose.scale(size, size * (1f + Math.min(speed, 1.2f) * 0.35f), 1f);
			strip[i].draw(g);
			pose.popPose();
		}
		g.disableScissor();

		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(0, 0, 250);
		g.fillGradient(x, y, x + REEL_W, y + 16, 0xC0200A04, 0x00200A04);
		g.fillGradient(x, y + REEL_H - 16, x + REEL_W, y + REEL_H, 0x00200A04, 0xC0200A04);
		g.fill(x + 4, y, x + 8, y + REEL_H, 0x38FFFFFF); // glass reflection
		float flash = time - stopAt;
		if (flash >= 0f && flash < 5f)
			g.fill(x, y, x + REEL_W, y + REEL_H, withAlpha(0xFFFFFFFF, (int) (200 * (1f - flash / 5f))));
		pose.popPose();
	}

	/** Arrows and the win line. */
	private void drawPointers(GuiGraphics g, float time, int accent) {
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(0, 0, 260);
		int edge = -reelX(0);
		int nudge = Math.round(Math.abs(Mth.sin(time * 0.6f)) * 2);
		for (int i = 0; i < 8; i++) {
			g.fill(-edge - 11 + i + nudge, REEL_CY - 7 + i, -edge - 10 + i + nudge, REEL_CY + 8 - i, accent);
			g.fill(edge + 10 - i - nudge, REEL_CY - 7 + i, edge + 11 - i - nudge, REEL_CY + 8 - i, accent);
		}
		if (age >= spinTicks && (int) (time / 3) % 2 == 0)
			g.fill(-edge, REEL_CY, edge, REEL_CY + 1, withAlpha(accent, 200));
		pose.popPose();
	}

	/** The little screens under the reels name what each one shows; a match merges them into one. */
	private void drawDisplay(GuiGraphics g, float time, boolean done, float since, int accent,
		float cx, float top, float scale) {
		int y = REELS_TOP + REEL_H + 7;
		if (!done) {
			for (int reel = 0; reel < REELS; reel++)
				rollNames(g, reel, time, y, accent, cx, top, scale);
			return;
		}
		g.fill(-HALF_W + 14, y - 1, HALF_W - 14, y + 23, accent);
		g.fill(-HALF_W + 15, y, HALF_W - 15, y + 22, 0xFF120408);
		Component text;
		if (enchant != null) {
			text = Component.literal(enchant.getString());
		} else if (Roulette.WRENCH_ID.equals(BuiltInRegistries.ITEM.getKey(result.item().getItem()))) {
			text = result.name();
		} else {
			text = Component.translatable("randomweapon.hud.loaded", result.item().getHoverName());
		}
		drawName(g, text, y + 11, 1f + Math.max(0f, 1f - since / 5f) * 0.8f, accent);
	}

	/** The names passing on one reel, scrolling in step with it. */
	private void rollNames(GuiGraphics g, int reel, float time, int y, int accent, float cx, float top,
		float scale) {
		int x = reelX(reel) - 2, w = REEL_W + 4;
		boolean stopped = time >= stopTick(reel);
		boolean missed = !lastRound() && time >= stopTick(REELS - 1);
		g.fill(x - 1, y - 1, x + w + 1, y + 23, missed ? 0xFFFF3030 : stopped ? accent : 0xFF8A6A2A);
		g.fill(x, y, x + w, y + 22, 0xFF120408);
		Icon[] strip = strips[reel];
		float pos = position(reel, time);
		g.enableScissor(Mth.floor(cx + x * scale), Mth.floor(top + y * scale),
			Mth.ceil(cx + (x + w) * scale), Mth.ceil(top + (y + 22) * scale));
		for (int i = (int) pos - 1; i <= (int) pos + 1; i++) {
			if (i < 0 || i >= strip.length)
				continue;
			// moves the same way as the reel: new names come in from above
			wrappedName(g, strip[i].name(), x + w / 2, y + 11 + Math.round((pos - i) * 22f), w - 2,
				strip[i].color());
		}
		g.disableScissor();
	}

	/** A name in a narrow window: up to two lines, shrunk if that is not enough. */
	private void wrappedName(GuiGraphics g, Component text, int centreX, int centreY, int width, int color) {
		Font font = Minecraft.getInstance().font;
		float size = 0.85f;
		var lines = font.split(text, (int) (width / size));
		while (lines.size() > 2 && size > 0.45f) {
			size -= 0.1f;
			lines = font.split(text, (int) (width / size));
		}
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(centreX, centreY, 480);
		pose.scale(size, size, 1f);
		int line = -lines.size() * 5 + 1;
		for (var part : lines) {
			g.drawString(font, part, -font.width(part) / 2, line, color, false);
			line += 10;
		}
		pose.popPose();
	}

	private void drawName(GuiGraphics g, Component text, int centreY, float pop, int color) {
		Font font = Minecraft.getInstance().font;
		float fit = Math.min(1.3f, (HALF_W * 2 - 36f) / Math.max(1, font.width(text)));
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(0, centreY, 480);
		pose.scale(fit * pop, fit * pop, 1f);
		g.drawCenteredString(font, text, 0, -4, color);
		pose.popPose();
	}

	/** The prize leaps out of the machine and flies into the hotbar. */
	private void drawFlyingItem(GuiGraphics g, float time, float out, float fromX, float fromY,
		int width, int height, int accent) {
		if (out <= 0f)
			return;
		Minecraft mc = Minecraft.getInstance();
		int slot = mc.player == null ? 4 : mc.player.getInventory().selected;
		float toX = width / 2f - 91 + 11 + slot * 20, toY = height - 11;
		float f = out * out;
		float x = Mth.lerp(f, fromX, toX) + Mth.sin((float) Math.PI * f) * 40f;
		float y = Mth.lerp(f, fromY, toY);
		float size = Mth.lerp(f, 3.5f, 1f);
		PoseStack pose = g.pose();
		for (int i = 1; i <= 6; i++) { // trail
			float e = Math.max(0f, out - i * 0.045f);
			e *= e;
			int px = Math.round(Mth.lerp(e, fromX, toX) + Mth.sin((float) Math.PI * e) * 40f);
			int py = Math.round(Mth.lerp(e, fromY, toY));
			int r = 7 - i;
			g.fill(px - r, py - r, px + r, py + r, withAlpha(accent, 190 - i * 28));
		}
		pose.pushPose();
		pose.translate(x, y, 500);
		pose.scale(size, size, 1f);
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.8f) * 18f));
		result.draw(g);
		pose.popPose();
	}

	/** Icon and countdown next to the hotbar while a roulette weapon is held. */
	public static void renderTimer(GuiGraphics g, int width, int height, int shotsLeft) {
		if (current.isEmpty() || intervalTicks <= 0)
			return;
		int x = Math.min(width / 2 + 100, width - 46);
		int y = height - 21;
		g.fill(x, y, x + 44, y + 20, 0x90000000);
		g.renderItem(current, x + 2, y + 1);
		if (shotsLeft >= 0) // shots left in the held cannon, like a stack count
			g.renderItemDecorations(Minecraft.getInstance().font, current, x + 2, y + 1,
				(shotsLeft == 0 ? "\u00a7c" : "") + shotsLeft);
		int seconds = Mth.ceil(untilNext / 20f);
		g.drawString(Minecraft.getInstance().font, Component.translatable("randomweapon.hud.next", seconds),
			x + 21, y + 5, 0xFFFFFFFF);
		int bar = Math.round(40 * Mth.clamp(untilNext / (float) intervalTicks, 0f, 1f));
		g.fill(x + 2, y + 17, x + 2 + bar, y + 19, seconds <= 3 ? 0xFFFF5555 : GOLD);
	}

	private static int rainbow(float hue) {
		return 0xFF000000 | Mth.hsvToRgb(hue - Mth.floor(hue), 0.75f, 1f);
	}

	private static int withAlpha(int color, int alpha) {
		return (color & 0x00FFFFFF) | (Mth.clamp(alpha, 0, 255) << 24);
	}
}
