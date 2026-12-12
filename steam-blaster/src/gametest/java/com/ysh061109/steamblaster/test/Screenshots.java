package com.ysh061109.steamblaster.test;

import java.util.ArrayList;
import java.util.List;

import com.ysh061109.steamblaster.Blaster;
import com.ysh061109.steamblaster.Ghost;
import com.ysh061109.steamblaster.SteamBlaster;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** CI only: opens a flat world, plays each puzzle and takes pictures. */
@Mod.EventBusSubscriber(modid = SteamBlaster.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("steamblaster.screenshots");

	private record Step(int delay, Runnable action) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static boolean created;
	private static int next, wait = 60;

	private static void step(int delay, Runnable action) {
		STEPS.add(new Step(delay, action));
	}

	private static void shot(int delay, String name) {
		step(delay, () -> {
			Minecraft mc = Minecraft.getInstance();
			Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
			System.out.println("SHOT " + name);
		});
	}

	private static void server(int delay, java.util.function.Consumer<ServerPlayer> action) {
		step(delay, () -> {
			var server = Minecraft.getInstance().getSingleplayerServer();
			server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
		});
	}

	private static void script() {
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item("create:steam_engine"));
			player.getInventory().setItem(1, Ghost.item("create:fluid_tank"));
			player.getInventory().setItem(2, Ghost.item("create:blaze_burner"));
			player.getInventory().setItem(3, Ghost.item("create:mechanical_pump"));
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0f, 0f);
			var cow = EntityType.COW.spawn(player.serverLevel(), player.blockPosition().south(4), MobSpawnType.COMMAND);
			cow.setNoAi(true);
		});
		server(20, player -> {
			Blaster.resetCooldown(player);
			System.out.println("START " + Blaster.start(player));
		});
		shot(30, "boiler_start");
		server(2, player -> {
			for (int i : new int[] {0, 9, 18, 10})
				Aim.slot(player, i);
		});
		shot(20, "boiler_building");
		server(2, player -> {
			// walk into the boiler: the virtual boxes hold the player back
			var run = Blaster.run(player);
			System.out.println("SOLIDS " + com.ysh061109.steamblaster.VirtualSolids.all().size());
			for (int i = 0; i < Blaster.SLOTS; i++)
				Aim.slot(player, i);
		});
		shot(4, "blast");
		shot(25, "blast_after");
		shot(40, "cooldown");
		step(40, () -> Minecraft.getInstance().stop());
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || mc.getOverlay() != null)
			return;
		if (!created) {
			if (mc.screen instanceof TitleScreen && --wait <= 0) {
				created = true;
				script();
				wait = STEPS.get(0).delay;
				mc.createWorldOpenFlows().createFreshLevel("shots",
					new LevelSettings("shots", GameType.SURVIVAL, false, Difficulty.EASY, true, new GameRules(),
						WorldDataConfiguration.DEFAULT),
					new WorldOptions(1L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
						.createWorldDimensions());
			}
			return;
		}
		if (mc.level == null || mc.player == null || mc.screen != null || next >= STEPS.size())
			return;
		if (--wait <= 0) {
			STEPS.get(next++).action.run();
			if (next < STEPS.size())
				wait = STEPS.get(next).delay;
		}
	}
}
