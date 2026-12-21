package com.ysh061109.wrenchpuzzle.client;

import java.util.Locale;

import com.ysh061109.wrenchpuzzle.Ghost;
import com.ysh061109.wrenchpuzzle.PuzzleType;
import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;
import com.ysh061109.wrenchpuzzle.net.ChargesPacket;
import com.ysh061109.wrenchpuzzle.net.Network;
import com.ysh061109.wrenchpuzzle.net.StatePacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The overlay, the cooldown next to the hotbar, and the use key while a puzzle is running. */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT)
public final class PuzzleHud {
	private static final int RESULT_TICKS = 30;

	private static StatePacket state;
	private static int timeLeft, shownFor, cooldown, cooldownTotal;
	private static boolean pressed;
	private static int holdTicks;
	private static int bankedCount, bankedCap, pendingTicksLeft, pendingTotalTicks;

	public static void updateCharges(ChargesPacket packet) {
		bankedCount = packet.count();
		bankedCap = packet.cap();
		pendingTicksLeft = packet.pendingTicksLeft();
		pendingTotalTicks = packet.pendingTotalTicks();
	}

	private static boolean running() {
		return state != null && state.phase() == StatePacket.RUNNING;
	}

	public static void update(StatePacket packet) {
		if (!running() && packet.phase() == StatePacket.RUNNING && Minecraft.getInstance().options.keyUse.isDown()) {
			pressed = true; // the press that started the puzzle is not a move in it
		}
		boolean wasGrabbed = state != null && (state.grabbed() & 1) == 1;
		state = packet;
		Minecraft mc = Minecraft.getInstance();
		boolean panel = packet.type() == PuzzleType.SPEED.ordinal() || packet.type() == PuzzleType.PIPES.ordinal();
		if (packet.phase() == StatePacket.RUNNING && panel && (packet.grabbed() & 1) == 1 && !wasGrabbed
			&& mc.screen == null) // the value panel, while the controller or the motor is held
			mc.setScreen(new SpeedScreen(packet.target(), packet.direction(), packet.type() == PuzzleType.PIPES.ordinal()));
		else if ((packet.phase() != StatePacket.RUNNING || (packet.grabbed() & 1) == 0)
			&& mc.screen instanceof SpeedScreen)
			mc.setScreen(null);
		timeLeft = packet.ticksLeft();
		cooldown = packet.cooldown();
		if (packet.phase() != StatePacket.RUNNING && cooldown > 0)
			cooldownTotal = cooldown; // the bar is full right after the puzzle ends
		shownFor = 0;
	}

	@SubscribeEvent
	public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
		Minecraft mc = Minecraft.getInstance();
		if (!event.isUseItem() || !running() || mc.player == null)
			return;
		event.setCanceled(true); // nothing gets placed or opened while solving
		event.setSwingHand(false);
		if (pressed)
			return;
		pressed = true;
		Network.sendToServer(new Network.Click(mc.player.getYRot(), mc.player.getXRot(), mc.player.isShiftKeyDown()));
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (event.phase != TickEvent.Phase.END || mc.isPaused())
			return;
		if (cooldown > 0)
			cooldown--;
		if (state != null) {
			if (running()) {
				if ((state.grabbed() & 2) == 0) // the clock waits while the motor is being set
					timeLeft = Math.max(0, timeLeft - 1);
			} else if (++shownFor > RESULT_TICKS)
				state = null;
		}
		if (pressed && !mc.options.keyUse.isDown())
			pressed = false;
		// Shift + right-click held on the demolition: keep smashing, like holding the wrench in Create
		if (running() && state.type() == PuzzleType.DEMOLISH.ordinal() && mc.player != null && mc.screen == null
			&& mc.options.keyUse.isDown() && mc.player.isShiftKeyDown()) {
			if (++holdTicks % 3 == 0)
				Network.sendToServer(new Network.Click(mc.player.getYRot(), mc.player.getXRot(), true));
		} else {
			holdTicks = 0;
		}
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		state = null;
		cooldown = 0;
		pressed = false;
		bankedCount = 0;
		pendingTicksLeft = 0;
	}

	@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static class Setup {
		@SubscribeEvent
		public static void registerOverlays(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("puzzle", (gui, graphics, partialTick, width, height) -> {
				if (!Minecraft.getInstance().options.hideGui)
					render(graphics, width, height);
			});
		}
	}

	private static void render(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null)
			return;
		Font font = mc.font;
		int cx = width / 2;
		if (pendingTicksLeft > 0)
			releaseWidget(g, font, cx, height);
		if (bankedCount > 0)
			bankedWidget(g, font, width, height);
		if (state == null) {
			if (cooldown > 0 && Puzzles.isWrench(mc.player.getMainHandItem()))
				cooldownWidget(g, font, width, height);
			return;
		}
		if (state.phase() != StatePacket.RUNNING) {
			boolean won = state.phase() == StatePacket.SUCCESS;
			big(g, Component.translatable(won ? "wrenchpuzzle.success" : "wrenchpuzzle.fail"), cx, 34, 2.2f,
				won ? 0xFF60FF80 : 0xFFFF6060);
			return;
		}
		PuzzleType type = PuzzleType.values()[state.type()];
		String key = "wrenchpuzzle." + type.name().toLowerCase(Locale.ROOT);
		g.fill(cx - 110, 4, cx + 110, 68, 0xB0101014);
		g.fill(cx - 110, 4, cx + 110, 6, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable(key), cx, 10, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable(key + ".how"), cx, 22, 0xFFE8E8E8);

		// one more hit than the warning allows and the counter starts to flash
		boolean warn = state.hits() > 0 && state.hits() >= state.hitsNeeded() - 1;
		int hitColor = !warn ? 0xFFA0A0A0 : System.currentTimeMillis() / 150 % 2 == 0 ? 0xFFFF3030 : 0xFFFFFFFF;
		g.drawString(font, Component.translatable("wrenchpuzzle.hits", state.hits(), state.hitsNeeded()), cx - 104, 34,
			hitColor);
		Component streak = Component.translatable("wrenchpuzzle.streak", state.streak(),
			Component.translatable("wrenchpuzzle.size." + state.size()));
		// the difficulty gets a row of its own, so it cannot run into the hits or the seconds
		g.drawCenteredString(font, streak, cx, 47, 0xFFE8E8E8);
		Component seconds = Component.translatable("wrenchpuzzle.time", (timeLeft + 19) / 20);
		g.drawString(font, seconds, cx + 104 - font.width(seconds), 34, 0xFFFFFFFF);
		float left = timeLeft / (float) Math.max(1, state.ticksTotal());
		g.fill(cx - 104, 59, cx + 104, 63, 0xFF303038);
		g.fill(cx - 104, 59, cx - 104 + Math.round(208 * left), 63, left > 0.3f ? 0xFF40D060 : 0xFFFF4040);

		if (type == PuzzleType.SPEED) {
			g.drawCenteredString(font, Component.translatable("wrenchpuzzle.speed.target", state.target(),
				direction(state.direction()), state.round() + 1, state.rounds()), cx, height - 70, 0xFFFFFFFF);
		}
	}

	/** "Clockwise" or "counter-clockwise", with its arrow. */
	private static Component direction(int row) {
		return Component.translatable(row == 0 ? "wrenchpuzzle.dir.cw" : "wrenchpuzzle.dir.ccw");
	}

	/** How many solved puzzles are waiting to be released, next to the hotbar on the other side from the cooldown. */
	private static void bankedWidget(GuiGraphics g, Font font, int width, int height) {
		int x = width / 2 + 106, y = height - 21;
		g.fill(x, y, x + 40, y + 20, 0x90000000);
		g.renderItem(Ghost.item("create:gearbox"), x + 2, y + 1);
		String cap = bankedCap > 0 ? String.valueOf(bankedCap) : "∞"; // unlimited
		g.drawString(font, bankedCount + "/" + cap, x + 21, y + 7, 0xFF60D0FF);
	}

	/** The wind-up before a banked attack launches: loud and visible, so it can be dodged. */
	private static void releaseWidget(GuiGraphics g, Font font, int cx, int height) {
		int y = height / 2 - 40;
		big(g, Component.translatable("wrenchpuzzle.releasing"), cx, y, 1.3f, 0xFFFF9030);
		float left = pendingTicksLeft / (float) Math.max(1, pendingTotalTicks);
		g.fill(cx - 60, y + 14, cx + 60, y + 18, 0xFF303038);
		g.fill(cx - 60, y + 14, cx - 60 + Math.round(120 * (1 - left)), y + 18, 0xFFFF9030);
	}

	/** Next to the hotbar, like the roulette's timer: the wrench, the seconds and how far along it is. */
	private static void cooldownWidget(GuiGraphics g, Font font, int width, int height) {
		int x = width / 2 - 146, y = height - 21;
		g.fill(x, y, x + 44, y + 20, 0x90000000);
		g.renderItem(Ghost.item("create:wrench"), x + 2, y + 1);
		int seconds = Mth.ceil(cooldown / 20f);
		g.drawString(Minecraft.getInstance().font, Component.translatable("wrenchpuzzle.time", seconds), x + 21, y + 5,
			0xFFFFFFFF);
		int bar = Math.round(40 * Mth.clamp(cooldown / (float) Math.max(1, cooldownTotal), 0f, 1f));
		g.fill(x + 2, y + 17, x + 2 + bar, y + 19, seconds <= 3 ? 0xFFFF5555 : 0xFF60C8FF);
	}

	private static void big(GuiGraphics g, Component text, int x, int y, float scale, int color) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1f);
		g.drawCenteredString(Minecraft.getInstance().font, text, 0, -4, color);
		g.pose().popPose();
	}
}
