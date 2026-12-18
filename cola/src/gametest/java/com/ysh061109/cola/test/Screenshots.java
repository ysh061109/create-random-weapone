package com.ysh061109.cola.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.ysh061109.cola.ColaMod;
import com.ysh061109.cola.Registrations;
import com.ysh061109.cola.Spray;
import com.ysh061109.cola.item.MintItem;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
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

/** CI 전용: 콜라를 흔들어 분사하는 장면과 사탕을 넣어 던져 터지는 장면을 찍습니다. */
@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("cola.screenshots");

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

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setYRot(0);
			player.setXRot(0);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.COLA.get()));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Registrations.MINT_ROLL.get(), 4));
			for (int i = 0; i < 3; i++) {
				Cow cow = EntityType.COW.create(player.serverLevel());
				cow.setPos(player.getX() - 2 + i * 2, player.getY(), player.getZ() + 6);
				cow.setNoAi(true);
				player.serverLevel().addFreshEntity(cow);
			}
		});
		shot(30, "hold");
		// 흔들기: 게이지가 차는 모습
		step(1, () -> Minecraft.getInstance().options.keyUse.setDown(true));
		server(1, player -> { player.startUsingItem(InteractionHand.MAIN_HAND); Spray.addShake(player, 60); });
		shot(8, "shake_a");
		server(1, player -> { for (int i = 0; i < 12; i++) Spray.addShake(player, 60); });
		shot(8, "shake_b");
		// 놓기: 뚜껑이 날아가고 거품이 뿜어진다
		step(1, () -> Minecraft.getInstance().options.keyUse.setDown(false));
		server(1, player -> { player.stopUsingItem(); Spray.release(player, player.getMainHandItem()); });
		shot(4, "spray_fp");
		// 옆에서 본 모습: 안 보이는 받침대에 카메라를 옮겨 분사 줄기를 옆에서 찍는다
		server(1, player -> {
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(player.serverLevel(), player.getX() + 5, player.getY(), player.getZ() + 3.5);
			stand.setInvisible(true);
			stand.setNoGravity(true);
			stand.setYRot(128f);
			stand.setYHeadRot(128f);
			stand.setYBodyRot(128f);
			player.serverLevel().addFreshEntity(stand);
		});
		step(3, () -> {
			Minecraft mc = Minecraft.getInstance();
			for (var e : mc.level.entitiesForRendering())
				if (e instanceof net.minecraft.world.entity.decoration.ArmorStand)
					mc.setCameraEntity(e);
		});
		shot(3, "side_a");
		shot(6, "side_b");
		shot(10, "side_c");
		step(1, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player));
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		shot(6, "cap_flies");
		step(6, () -> {});
		shot(8, "spraying");
		shot(14, "spraying2");
		shot(30, "spraying3");
		// 사탕을 넣고 던진다
		step(60, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server(1, player -> {
			player.getCooldowns().removeCooldown(Registrations.COLA.get());
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.COLA.get()));
			player.setXRot(-5);
		});
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		shot(4, "candy_a");
		step(1, () -> Minecraft.getInstance().options.keyUse.setDown(true));
		server(1, player -> player.startUsingItem(InteractionHand.OFF_HAND));
		shot(10, "candy_b");
		shot(10, "candy_c");
		step(1, () -> Minecraft.getInstance().options.keyUse.setDown(false));
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server(8, player -> {
			player.stopUsingItem();
			player.setXRot(24);
			for (int i = 0; i < 3; i++) {
				Cow cow = EntityType.COW.create(player.serverLevel());
				cow.setPos(player.getX() - 1.5 + i * 1.5, player.getY(), player.getZ() + 9);
				cow.setNoAi(true);
				player.serverLevel().addFreshEntity(cow);
			}
			MintItem.throwCola(player);
		});
		shot(4, "flying");
		shot(6, "boom_a");
		shot(5, "boom_b");
		shot(8, "boom_c");
		shot(14, "boom_d");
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
