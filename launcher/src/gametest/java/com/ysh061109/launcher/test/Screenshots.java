package com.ysh061109.launcher.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.launcher.LauncherMod;
import com.ysh061109.launcher.Kit;
import com.ysh061109.launcher.Registrations;
import com.ysh061109.launcher.entity.MissileShot;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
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

/** CI 전용: 미사일 런처와 미사일의 모습, 락온 브래킷, 표적 표시, 발사와 폭발, 핵미사일을 찍습니다. */
@Mod.EventBusSubscriber(modid = LauncherMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("launcher.screenshots");

	private record Step(int delay, Runnable action) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static boolean created;
	private static int next, wait = 60, frame;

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

	private static void server(int delay, Consumer<ServerPlayer> action) {
		step(delay, () -> {
			var server = Minecraft.getInstance().getSingleplayerServer();
			server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
		});
	}

	private static void hold(net.minecraft.world.item.Item item) {
		server(25, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
	}

	private static void fire(boolean nuke) {
		server(2, player -> {
			player.setYRot(0);
			player.setXRot(nuke ? 4 : 0);
			player.getCooldowns().removeCooldown(Registrations.LAUNCHER.get());
			player.getInventory().add(new ItemStack(Registrations.MISSILE.get(), 4));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.LAUNCHER.get()));
			player.setItemInHand(InteractionHand.OFF_HAND, nuke ? new ItemStack(Registrations.NUKE.get()) : ItemStack.EMPTY);
			player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
		});
	}

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setYRot(0);
			player.setXRot(0);
			player.getInventory().clearContent();
		});
		hold(Registrations.LAUNCHER.get());
		shot(16, "fp_launcher");
		hold(Registrations.MISSILE.get());
		shot(16, "fp_missile");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		hold(Registrations.LAUNCHER.get());
		shot(8, "tp_launcher");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		shot(6, "tp_back");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		// 락온: 소 한 마리를 앞에 세워 두고 십자선을 맞춘다
		server(4, player -> {
			var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
			cow.setPos(player.getX(), player.getY(), player.getZ() + 14);
			cow.setNoAi(true);
			cow.setInvulnerable(true);
			player.serverLevel().addFreshEntity(cow);
		});
		shot(12, "lock_seek");
		shot(24, "lock_done");
		// 발사: 날아가는 중, 표적 표시, 폭발
		fire(false);
		shot(5, "missile_flight");
		shot(10, "missile_flight2");
		shot(16, "explosion");
		shot(12, "explosion_smoke");
		// 핵미사일
		server(30, player -> {
			player.serverLevel().getEntitiesOfClass(Cow.class, player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
			player.setXRot(4);
		});
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		fire(true);
		shot(6, "nuke_flight");
		shot(12, "nuke_flight2");
		shot(14, "nuke_blast");
		shot(14, "nuke_blast2");
		shot(22, "nuke_stem");
		shot(26, "nuke_cloud");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(5, player -> {
			player.getInventory().clearContent();
			Kit.give(player);
			player.getInventory().add(new ItemStack(Registrations.NUKE.get()));
		});
		step(5, () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)));
		shot(10, "inventory");
		step(2, () -> Minecraft.getInstance().setScreen(null));
		step(40, () -> {
			Minecraft mc = Minecraft.getInstance();
			Screenshot.grab(mc.gameDirectory, "done.png", mc.getMainRenderTarget(), c -> {});
		});
		step(30, () -> Minecraft.getInstance().stop());
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || mc.getOverlay() != null)
			return;
		if (mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)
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
		if (mc.level == null || mc.player == null || next >= STEPS.size())
			return;
		Screenshot.grab(mc.gameDirectory, String.format("frame_%05d.png", frame++), mc.getMainRenderTarget(), c -> {});
		if (--wait <= 0) {
			STEPS.get(next++).action.run();
			if (next < STEPS.size())
				wait = STEPS.get(next).delay;
		}
	}
}
