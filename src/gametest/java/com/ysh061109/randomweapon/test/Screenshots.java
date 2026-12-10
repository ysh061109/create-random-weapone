package com.ysh061109.randomweapon.test;

import java.util.List;
import java.util.Locale;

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

/** CI only: plays the slot machine over the title screen, one picture every other tick. */
@Mod.EventBusSubscriber(modid = RandomWeapon.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("randomweapon.screenshots");
	private static final String[] RESULTS = {"create:wrench", "minecraft:pumpkin_pie"};
	private static final int FRAMES = 58;
	private static int result = 0, frame = -1, tick = 0, wait = 40;

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || !(mc.screen instanceof TitleScreen) || mc.getOverlay() != null)
			return;
		if (wait > 0 && --wait == 0) {
			if (result == RESULTS.length) {
				mc.stop();
				return;
			}
			if (result == 0) {
				for (String name : List.of("lever", "tick", "stop", "riser", "win_small", "win_big", "jackpot", "coin")) {
					boolean found = mc.getSoundManager()
						.getSoundEvent(new ResourceLocation(RandomWeapon.ID, name)) != null;
					System.out.println("SOUNDCHECK " + name + " " + found);
				}
			}
			RouletteHud.manual = true;
			RouletteHud.listener = (name, pitch, volume) -> System.out.println(
				String.format(Locale.ROOT, "SOUND %d %d %s %.3f %.3f", result, tick, name, pitch, volume));
			List<ResourceLocation> pool = List.of("minecraft:potato", "minecraft:carrot", "minecraft:golden_apple",
				"create:blaze_cake", "minecraft:pumpkin_pie", "create:wrench").stream().map(ResourceLocation::new).toList();
			tick = 0;
			RouletteHud.start(new SpinPacket(pool, new ResourceLocation(RESULTS[result]), 60, 200));
			frame = 0;
		}
	}

	@SubscribeEvent
	public static void onRender(ScreenEvent.Render.Post event) {
		if (!ENABLED || !(event.getScreen() instanceof TitleScreen) || frame < 0)
			return;
		Minecraft mc = Minecraft.getInstance();
		var g = event.getGuiGraphics();
		g.pose().pushPose();
		g.pose().translate(0, 0, 500);
		g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), 0xFF5B86B8, 0xFF39503A);
		RouletteHud.render(g, 0f, g.guiWidth(), g.guiHeight());
		RouletteHud.renderTimer(g, g.guiWidth(), g.guiHeight());
		g.pose().popPose();
		g.flush();
		Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "slot_%d_%03d.png", result, frame),
			mc.getMainRenderTarget(), c -> {});
		for (int i = 0; i < 2; i++) {
			tick++;
			RouletteHud.tick();
		}
		if (++frame == FRAMES) {
			frame = -1;
			result++;
			wait = 40;
		}
	}
}
