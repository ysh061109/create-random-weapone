package com.ysh061109.randomweapon.test;

import java.util.List;

import com.ysh061109.randomweapon.RandomWeapon;
import com.ysh061109.randomweapon.client.RouletteHud;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** CI only: draws the slot machine over the title screen and saves pictures of it. */
@Mod.EventBusSubscriber(modid = RandomWeapon.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("randomweapon.screenshots");
	private static final String[] RESULTS = {"create:wrench", "minecraft:pumpkin_pie"};
	private static final int[] SHOTS = {14, 36, 62};
	private static int ticks = -100, result = 0, shot = 0;
	private static boolean wanted;

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || !(mc.screen instanceof TitleScreen) || mc.getOverlay() != null)
			return;
		ticks++;
		if (ticks == 0) {
			List<ResourceLocation> pool = List.of("minecraft:potato", "minecraft:carrot", "minecraft:golden_apple",
				"create:blaze_cake", "minecraft:pumpkin_pie", "create:wrench").stream().map(ResourceLocation::new).toList();
			RouletteHud.start(new SpinPacket(pool, new ResourceLocation(RESULTS[result]), 50, 200));
		}
		if (shot < SHOTS.length && ticks == SHOTS[shot])
			wanted = true;
		if (ticks == 110) {
			ticks = -5;
			shot = 0;
			if (++result == RESULTS.length)
				mc.stop();
			result %= RESULTS.length;
		}
	}

	@SubscribeEvent
	public static void onRender(ScreenEvent.Render.Post event) {
		if (!ENABLED || !(event.getScreen() instanceof TitleScreen) || ticks < 0)
			return;
		Minecraft mc = Minecraft.getInstance();
		var g = event.getGuiGraphics();
		g.pose().pushPose();
		g.pose().translate(0, 0, 500);
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF5B7FA6);
		RouletteHud.render(g, event.getPartialTick(), g.guiWidth(), g.guiHeight());
		RouletteHud.renderTimer(g, g.guiWidth(), g.guiHeight());
		g.pose().popPose();
		if (wanted) {
			wanted = false;
			g.flush();
			Screenshot.grab(mc.gameDirectory, "slot_" + result + "_" + shot++ + ".png", mc.getMainRenderTarget(), c -> {});
		}
	}
}
