package com.ysh061109.flare.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.flare.FlareMod;
import com.ysh061109.flare.Kit;
import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.effect.Marks;
import com.ysh061109.flare.entity.Drone;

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

/** CI 전용: 조명탄 발사기와 관제 호출기의 모습, 드론이 방패가 되는 장면, 표식이 남은 적을 쫓는 장면을 찍습니다. */
@Mod.EventBusSubscriber(modid = FlareMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("flare.screenshots");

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

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setYRot(0);
			player.setXRot(0);
			player.getInventory().clearContent();
		});
		// 손에 든 모습(1인칭)
		hold(Registrations.FLARE_GUN.get());
		shot(16, "fp_gun");
		hold(Registrations.DRONE_CALLER.get());
		shot(16, "fp_caller");
		// 손에 든 모습(3인칭)
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		hold(Registrations.FLARE_GUN.get());
		shot(8, "tp_gun");
		hold(Registrations.DRONE_CALLER.get());
		shot(8, "tp_caller");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		// 표식이 남은 소(빛나고 소리가 나며 불꽃이 튄다)
		server(4, player -> {
			player.getInventory().clearContent();
			Kit.give(player);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.FLARE_GUN.get()));
			var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
			cow.setPos(player.getX(), player.getY(), player.getZ() + 4);
			cow.setNoAi(true);
			player.serverLevel().addFreshEntity(cow);
			Marks.mark(cow, player.getUUID(), player.serverLevel());
		});
		shot(12, "mark_glow");
		// 드론을 불러 주인 앞에 띄운다(방패 자세)
		// 표식이 없을 때: 드론은 주인 앞에서 방패가 된다(소는 치워서 쫓지 않게 함)
		server(2, player -> {
			player.setYRot(0);
			player.setXRot(0);
			player.serverLevel().getEntitiesOfClass(Cow.class, player.getBoundingBox().inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
			Drone.summon(player);
		});
		shot(14, "drone_shield");
		// 새 표식이 생기면 드론이 그쪽으로 날아간다
		server(2, player -> {
			var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
			cow.setPos(player.getX(), player.getY(), player.getZ() + 7);
			cow.setNoAi(true);
			player.serverLevel().addFreshEntity(cow);
			Marks.mark(cow, player.getUUID(), player.serverLevel());
		});
		shot(8, "drone_chase");
		// 인벤토리 속 모습
		server(5, player -> {
			player.getInventory().clearContent();
			Kit.give(player);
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
