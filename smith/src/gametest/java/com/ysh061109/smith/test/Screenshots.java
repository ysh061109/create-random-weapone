package com.ysh061109.smith.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.ysh061109.smith.SmithMod;
import com.ysh061109.smith.Registrations;
import com.ysh061109.smith.Forge;
import com.ysh061109.smith.Weapon;
import com.ysh061109.smith.Kit;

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

/** CI 전용: 대장장이 무기 모델, 휴대용 제작대로 무기를 벼리는 장면, 전투와 부서져 재료를 돌려받는 장면을 찍습니다. */
@Mod.EventBusSubscriber(modid = SmithMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("smith.screenshots");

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

	private static void hold(Weapon weapon) {
		server(25, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.WEAPONS.get(weapon).get())));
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
		for (Weapon w : Weapon.values()) {
			hold(w);
			shot(16, "fp_" + w.key);
		}
		server(25, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.BENCH.get())));
		shot(16, "fp_bench");
		// 손에 든 모습(옆에서): 안 보이는 받침대로 카메라를 옮겨 옆모습을 찍는다
		server(2, player -> {
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(player.serverLevel(), player.getX() + 3.2, player.getY(), player.getZ());
			stand.setInvisible(true);
			stand.setNoGravity(true);
			stand.setYRot(90f);
			stand.setYHeadRot(90f);
			stand.setYBodyRot(90f);
			stand.setXRot(8f);
			player.serverLevel().addFreshEntity(stand);
		});
		step(4, () -> {
			Minecraft mc = Minecraft.getInstance();
			for (var e : mc.level.entitiesForRendering())
				if (e instanceof net.minecraft.world.entity.decoration.ArmorStand)
					mc.setCameraEntity(e);
		});
		for (Weapon w : Weapon.values()) {
			hold(w);
			shot(10, "side_" + w.key);
		}
		server(25, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.BENCH.get())));
		shot(10, "side_bench");
		step(1, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player));
		// 손에 든 모습(3인칭)
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		for (Weapon w : Weapon.values()) {
			hold(w);
			shot(6, "tp_" + w.key);
		}
		server(25, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.BENCH.get())));
		shot(6, "tp_bench");
		// 가방 속 모습
		server(5, player -> {
			player.getInventory().clearContent();
			player.getInventory().add(new ItemStack(Registrations.BENCH.get()));
			for (Weapon w : Weapon.values())
				player.getInventory().add(new ItemStack(Registrations.WEAPONS.get(w).get()));
		});
		step(5, () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)));
		shot(10, "inventory");
		step(2, () -> Minecraft.getInstance().setScreen(null));
		// 전투 도중 무기 벼리기: 재료를 받고 제작대로 계속 벼린다
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(10, player -> {
			player.getInventory().clearContent();
			Kit.give(player);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.BENCH.get()));
			for (int i = 0; i < 4; i++) {
				var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
				cow.setPos(player.getX() - 3 + i * 2, player.getY(), player.getZ() + 3);
				cow.setNoAi(true);
				player.serverLevel().addFreshEntity(cow);
			}
		});
		shot(10, "bench_ready");
		server(2, player -> Forge.craft(player, Weapon.SWORD));
		shot(3, "forge_a");
		shot(6, "forge_b");
		server(8, player -> {
			player.getCooldowns().removeCooldown(Registrations.BENCH.get());
			Forge.craft(player, Weapon.AXE);
		});
		shot(3, "forge_c");
		// 벼린 검으로 싸운다: 한 방에 쓰러지고, 마지막 내구도를 쓰면 부서지며 재료가 돌아온다
		server(12, player -> {
			ItemStack sword = player.getInventory().getItem(1).is(Registrations.WEAPONS.get(Weapon.SWORD).get()) ? player.getInventory().getItem(1) : ItemStack.EMPTY;
			for (int i = 0; i < player.getInventory().getContainerSize(); i++)
				if (player.getInventory().getItem(i).is(Registrations.WEAPONS.get(Weapon.SWORD).get()))
					sword = player.getInventory().getItem(i);
			player.setItemInHand(InteractionHand.MAIN_HAND, sword);
			player.setXRot(18);
		});
		shot(10, "fight_ready");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server(2, player -> {
			var cow = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, player.getBoundingBox().inflate(8)).stream().findFirst().orElse(null);
			if (cow != null) {
				cow.setPos(player.getX(), player.getY(), player.getZ() + 1.8);
				player.resetAttackStrengthTicker();
				for (int i = 0; i < 20; i++) player.tick();
				player.attack(cow);
				player.swing(InteractionHand.MAIN_HAND, true);
			}
		});
		shot(4, "hit_a");
		shot(8, "hit_b");
		server(2, player -> {
			ItemStack held = player.getMainHandItem();
			held.setDamageValue(held.getMaxDamage() - 1);
			var cow = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, player.getBoundingBox().inflate(8), c -> c.isAlive()).stream().findFirst().orElse(null);
			if (cow != null) {
				cow.setPos(player.getX(), player.getY(), player.getZ() + 1.8);
				player.resetAttackStrengthTicker();
				for (int i = 0; i < 20; i++) player.tick();
				player.attack(cow);
				player.swing(InteractionHand.MAIN_HAND, true);
			}
		});
		shot(3, "break_a");
		shot(10, "break_b");
		// 타격 연출: 망치로 휘두를 때 손의 움직임
		server(2, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.WEAPONS.get(Weapon.HAMMER).get())));
		step(1, () -> com.ysh061109.smith.client.Feel.attack(Weapon.HAMMER, true));
		shot(3, "swing_a");
		shot(4, "swing_b");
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
