package com.ysh061109.randomweapon.test;

import java.util.List;
import java.util.Locale;

import com.ysh061109.randomweapon.EnchantRoll;
import com.ysh061109.randomweapon.RandomWeapon;
import com.ysh061109.randomweapon.Tier;
import com.ysh061109.randomweapon.client.YaclScreen;
import com.ysh061109.randomweapon.client.RouletteHud;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** CI only: plays the slot machine over the title screen, one picture every other tick. */
@Mod.EventBusSubscriber(modid = RandomWeapon.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("randomweapon.screenshots");
	private static final String[] RESULTS = {"create:wrench", "minecraft:golden_apple", "enchant", "both"};
	private static int frames;
	private static int result = 0, frame = -1, tick = 0, wait = 40, configTicks = 0, stopIn = 0;

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || mc.getOverlay() != null)
			return;
		if (stopIn > 0 && --stopIn == 0)
			mc.stop();
		if (!(mc.screen instanceof TitleScreen) && configTicks == 0)
			return;
		if (wait > 0 && --wait == 0) {
			if (result == RESULTS.length) {
				if (configTicks++ == 0) {
					mc.setScreen(YaclScreen.create(mc.screen, List.of()));
					wait = 40;
				} else {
					Screenshot.grab(mc.gameDirectory, "config.png", mc.getMainRenderTarget(), c -> {});
					System.out.println("CONFIGSCREEN " + mc.screen.getClass().getName());
					wait = 0;
					stopIn = 40;
				}
				return;
			}
			if (result == 0) {
				for (ResourceLocation icon : EnchantRoll.reelIcons(EnchantRoll.ALL))
					System.out.println("ICONCHECK " + icon + " " + mc.getResourceManager().getResource(icon).isPresent());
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
				"farmersdelight:cabbage", "farmersdelight:tomato",
				"create:blaze_cake", "minecraft:pumpkin_pie", "create:wrench").stream().map(ResourceLocation::new).toList();
			tick = 0;
			// two misses, then a match; a ticket; and an enchant spin with one miss
			List<String> ammoStops = result == 0
				? List.of("minecraft:potato", "minecraft:golden_apple", "farmersdelight:cabbage",
					"create:blaze_cake", "create:blaze_cake", "farmersdelight:tomato",
					"create:wrench", "create:wrench", "create:wrench")
				: List.of("minecraft:golden_apple", "minecraft:golden_apple", "minecraft:golden_apple");
			var power = EnchantRoll.ALL.get(0);
			var packet = result < 2
				? new SpinPacket(pool, ammoStops.stream().map(ResourceLocation::new).toList(),
					result == 0 ? 132 : 60, 240, null, Tier.of(new ResourceLocation(RESULTS[result])).ordinal(),
					result == 1)
				: new SpinPacket(EnchantRoll.reelIcons(EnchantRoll.ALL),
					List.of(power.icon(2), EnchantRoll.ALL.get(3).icon(3), EnchantRoll.ALL.get(4).icon(1),
						power.icon(5), power.icon(5), power.icon(5)),
					96, 0, Enchantments.POWER_ARROWS.getFullname(5), Tier.LEGENDARY.ordinal(), false);
			frames = (packet.spinTicks() + 56) / 2;
			RouletteHud.start(packet);
			if (result == 3) // an ammo roll arriving while the enchant machine is still busy
				RouletteHud.start(new SpinPacket(pool,
					List.of(new ResourceLocation("minecraft:potato"), new ResourceLocation("minecraft:carrot"),
						new ResourceLocation("create:blaze_cake"), new ResourceLocation("create:blaze_cake"),
						new ResourceLocation("create:blaze_cake"), new ResourceLocation("create:blaze_cake")),
					96, 600, null, Tier.LEGENDARY.ordinal(), false));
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
		RouletteHud.renderTimer(g, g.guiWidth(), g.guiHeight(), 30);
		g.pose().popPose();
		g.flush();
		Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "slot_%d_%03d.png", result, frame),
			mc.getMainRenderTarget(), c -> {});
		for (int i = 0; i < 2; i++) {
			tick++;
			RouletteHud.tick();
		}
		if (++frame == frames) {
			frame = -1;
			result++;
			wait = 40;
		}
	}
}
