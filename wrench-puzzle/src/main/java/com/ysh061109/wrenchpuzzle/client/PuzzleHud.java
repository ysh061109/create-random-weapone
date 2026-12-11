package com.ysh061109.wrenchpuzzle.client;

import com.ysh061109.wrenchpuzzle.PuzzleType;
import com.ysh061109.wrenchpuzzle.SpeedSession;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;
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

/** The overlay, and the use key while a puzzle is running. */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT)
public final class PuzzleHud {
	private static final int RESULT_TICKS = 30;

	private static StatePacket state;
	private static int timeLeft, shownFor, cooldown, held;
	private static boolean pressed;

	private static boolean running() {
		return state != null && state.phase() == StatePacket.RUNNING;
	}

	public static void update(StatePacket packet) {
		if (!running() && packet.phase() == StatePacket.RUNNING && Minecraft.getInstance().options.keyUse.isDown()) {
			pressed = true; // the press that started the puzzle is not a move in it
			held = -1;
		}
		state = packet;
		timeLeft = packet.ticksLeft();
		cooldown = packet.cooldown();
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
		held = 0;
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
			if (running())
				timeLeft = Math.max(0, timeLeft - 1);
			else if (++shownFor > RESULT_TICKS)
				state = null;
		}
		if (!pressed)
			return;
		if (mc.options.keyUse.isDown()) {
			if (held >= 0)
				held++;
		} else {
			if (running() && state.type() == PuzzleType.SPEED.ordinal() && held >= 0)
				Network.sendToServer(new Network.Release(held));
			pressed = false;
		}
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		state = null;
		cooldown = 0;
		pressed = false;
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
		Font font = mc.font;
		int cx = width / 2;
		if (state == null) {
			if (cooldown > 0 && mc.player != null
				&& com.ysh061109.wrenchpuzzle.Puzzles.isWrench(mc.player.getMainHandItem()))
				g.drawCenteredString(font, Component.translatable("wrenchpuzzle.cooldown", (cooldown + 19) / 20), cx,
					height / 2 + 14, 0xFFFF8080);
			return;
		}
		if (state.phase() != StatePacket.RUNNING) {
			boolean won = state.phase() == StatePacket.SUCCESS;
			big(g, Component.translatable(won ? "wrenchpuzzle.success" : "wrenchpuzzle.fail"), cx, 34, 2.2f,
				won ? 0xFF60FF80 : 0xFFFF6060);
			return;
		}
		PuzzleType type = PuzzleType.values()[state.type()];
		String key = "wrenchpuzzle." + type.name().toLowerCase(java.util.Locale.ROOT);
		g.fill(cx - 110, 4, cx + 110, 52, 0xB0101014);
		g.fill(cx - 110, 4, cx + 110, 6, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable(key), cx, 10, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable(key + ".how"), cx, 22, 0xFFE8E8E8);
		g.drawString(font, Component.translatable("wrenchpuzzle.hits", state.hits(), state.hitsNeeded()), cx - 104, 34,
			state.hits() > 0 ? 0xFFFF8080 : 0xFFA0A0A0);
		Component seconds = Component.translatable("wrenchpuzzle.time", (timeLeft + 19) / 20);
		g.drawString(font, seconds, cx + 104 - font.width(seconds), 34, 0xFFFFFFFF);
		float left = timeLeft / (float) Math.max(1, state.ticksTotal());
		g.fill(cx - 104, 45, cx + 104, 49, 0xFF303038);
		g.fill(cx - 104, 45, cx - 104 + Math.round(208 * left), 49, left > 0.3f ? 0xFF40D060 : 0xFFFF4040);

		if (type == PuzzleType.SPEED)
			gauge(g, font, cx, height - 78);
	}

	private static void gauge(GuiGraphics g, Font font, int cx, int y) {
		int value = pressed && held > 0 ? SpeedSession.gauge(held, state.rate()) : 0;
		boolean on = Math.abs(value - state.target()) <= state.tolerance();
		g.fill(cx - 132, y - 16, cx + 132, y + 16, 0xB0101014);
		g.drawCenteredString(font, Component.translatable("wrenchpuzzle.speed.target", state.target(), value,
			state.round() + 1, state.rounds()), cx, y - 12, 0xFFFFFFFF);
		g.fill(cx - 128, y + 2, cx + 128, y + 12, 0xFF303038);
		int low = Mth.clamp(state.target() - state.tolerance(), 0, 256);
		int high = Mth.clamp(state.target() + state.tolerance(), 0, 256);
		g.fill(cx - 128 + low, y + 2, cx - 128 + high, y + 12, 0xFF2E8040);
		g.fill(cx - 128, y + 5, cx - 128 + value, y + 9, on ? 0xFF60FF80 : 0xFF40A0FF);
		g.fill(cx - 129 + value, y, cx - 127 + value, y + 14, 0xFFFFFFFF);
	}

	private static void big(GuiGraphics g, Component text, int x, int y, float scale, int color) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1f);
		g.drawCenteredString(Minecraft.getInstance().font, text, 0, -4, color);
		g.pose().popPose();
	}
}
