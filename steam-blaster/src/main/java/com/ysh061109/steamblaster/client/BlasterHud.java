package com.ysh061109.steamblaster.client;

import com.ysh061109.steamblaster.Blaster;
import com.ysh061109.steamblaster.Ghost;
import com.ysh061109.steamblaster.SteamBlaster;
import com.ysh061109.steamblaster.net.Network;
import com.ysh061109.steamblaster.net.StatePacket;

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

/** The overlay, the cooldown next to the hotbar, and the use key while building. */
@Mod.EventBusSubscriber(modid = SteamBlaster.ID, value = Dist.CLIENT)
public final class BlasterHud {
	private static final int RESULT_TICKS = 40;

	private static StatePacket state;
	private static int timeLeft, shownFor, cooldown, cooldownTotal;
	private static boolean pressed;

	private static boolean running() {
		return state != null && state.phase() == StatePacket.RUNNING;
	}

	public static void update(StatePacket packet) {
		if (!running() && packet.phase() == StatePacket.RUNNING && Minecraft.getInstance().options.keyUse.isDown())
			pressed = true; // the press that started it is not a build
		state = packet;
		timeLeft = packet.ticksLeft();
		cooldown = packet.cooldown();
		if (packet.phase() != StatePacket.RUNNING && cooldown > 0)
			cooldownTotal = cooldown;
		shownFor = 0;
	}

	@SubscribeEvent
	public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
		Minecraft mc = Minecraft.getInstance();
		if (!event.isUseItem() || !running() || mc.player == null)
			return;
		event.setCanceled(true); // nothing gets placed or opened while building
		event.setSwingHand(false);
		if (pressed)
			return;
		pressed = true;
		Network.sendToServer(new Network.Click(mc.player.getYRot(), mc.player.getXRot()));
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
		if (pressed && !mc.options.keyUse.isDown())
			pressed = false;
		// your own game moves you out of the virtual boxes, in step with the server
		if (mc.player != null && !mc.isPaused())
			com.ysh061109.steamblaster.VirtualSolids.resolve(mc.player);
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		state = null;
		cooldown = 0;
		pressed = false;
		com.ysh061109.steamblaster.VirtualSolids.clear();
	}

	@Mod.EventBusSubscriber(modid = SteamBlaster.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static class Setup {
		@SubscribeEvent
		public static void registerOverlays(RegisterGuiOverlaysEvent event) {
			event.registerAboveAll("blaster", (gui, graphics, partialTick, width, height) -> {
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
		if (state == null) {
			if (cooldown > 0 && Blaster.isEngine(mc.player.getMainHandItem()))
				cooldownWidget(g, width, height);
			return;
		}
		if (state.phase() != StatePacket.RUNNING) {
			boolean boom = state.phase() == StatePacket.SUCCESS;
			big(g, Component.translatable(boom ? "steamblaster.success" : "steamblaster.fail"), cx, 34, 2.2f,
				boom ? 0xFFFFC83D : 0xFFFF6060);
			if (boom)
				g.drawCenteredString(font, Component.translatable("steamblaster.result", state.level(),
					state.damage() / 10f, state.radius() / 10f), cx, 52, 0xFFE8E8E8);
			return;
		}
		g.fill(cx - 120, 4, cx + 120, 64, 0xB0101014);
		g.fill(cx - 120, 4, cx + 120, 6, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable("steamblaster.title"), cx, 10, 0xFFFFC83D);
		g.drawCenteredString(font, Component.translatable("steamblaster.how"), cx, 22, 0xFFE8E8E8);
		g.drawCenteredString(font, Component.translatable("steamblaster.stats", state.engines(), state.burners(),
			state.pumps(), state.level(), state.damage() / 10f, state.radius() / 10f), cx, 34, 0xFFFFFFFF);

		boolean warn = state.hits() > 0 && state.hits() >= state.hitsNeeded() - 1;
		int hitColor = !warn ? 0xFFA0A0A0 : System.currentTimeMillis() / 150 % 2 == 0 ? 0xFFFF3030 : 0xFFFFFFFF;
		g.drawString(font, Component.translatable("steamblaster.hits", state.hits(), state.hitsNeeded()), cx - 114, 46,
			hitColor);
		if (state.streak() >= 2)
			g.drawCenteredString(font, Component.translatable("steamblaster.combo", state.streak()), cx, 46,
				state.streak() >= 4 ? 0xFFFFB030 : 0xFFE8E8E8);
		Component seconds = Component.translatable("steamblaster.time", (timeLeft + 19) / 20);
		g.drawString(font, seconds, cx + 114 - font.width(seconds), 46, 0xFFFFFFFF);
		float left = timeLeft / (float) Math.max(1, state.ticksTotal());
		g.fill(cx - 114, 57, cx + 114, 61, 0xFF303038);
		g.fill(cx - 114, 57, cx - 114 + Math.round(228 * left), 61, left > 0.3f ? 0xFF40D060 : 0xFFFF4040);
	}

	private static void cooldownWidget(GuiGraphics g, int width, int height) {
		int x = width / 2 - 146, y = height - 21;
		g.fill(x, y, x + 44, y + 20, 0x90000000);
		g.renderItem(Ghost.item("create:steam_engine"), x + 2, y + 1);
		int seconds = Mth.ceil(cooldown / 20f);
		g.drawString(Minecraft.getInstance().font, Component.translatable("steamblaster.time", seconds), x + 21, y + 5,
			0xFFFFFFFF);
		int bar = Math.round(40 * Mth.clamp(cooldown / (float) Math.max(1, cooldownTotal), 0f, 1f));
		g.fill(x + 2, y + 17, x + 2 + bar, y + 19, seconds <= 3 ? 0xFFFF5555 : 0xFFFFA040);
	}

	private static void big(GuiGraphics g, Component text, int x, int y, float scale, int color) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1f);
		g.drawCenteredString(Minecraft.getInstance().font, text, 0, -4, color);
		g.pose().popPose();
	}
}
