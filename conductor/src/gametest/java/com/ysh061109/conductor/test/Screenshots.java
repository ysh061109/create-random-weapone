package com.ysh061109.conductor.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.ysh061109.conductor.Conductor;
import com.ysh061109.conductor.Registrations;
import com.ysh061109.conductor.rail.TrainSpawner;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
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

/** CI 전용: 평평한 월드에서 모자를 쓰고 조종기를 든 채 열차를 세우고 레일을 깔고 달리는 장면을 찍습니다. */
@Mod.EventBusSubscriber(modid = Conductor.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("conductor.screenshots");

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

	@SubscribeEvent
	public static void onVillagerDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
		if (event.getEntity() instanceof net.minecraft.world.entity.npc.Villager v)
			com.ysh061109.conductor.Conductor.LOGGER.info("CHASESTATE villager died at {} by {}", v.position(), event.getSource().getLocalizedDeathMessage(v).getString());
	}

	private static void report(String label) {
		server(1, player -> {
			var train = com.ysh061109.conductor.rail.Boarding.ownTrain(player);
			var villagers = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, player.getBoundingBox().inflate(200));
			String where = "none";
			if (train != null)
				for (var c : train.carriages)
					if (c.anyAvailableEntity() != null)
						where = c.anyAvailableEntity().position().toString();
			com.ysh061109.conductor.Conductor.LOGGER.info("CHASESTATE {} player={} riding={} train={} speed={} villagers={} feeding={} laid={}", label,
				player.position(), player.isPassenger(), where, train == null ? -1 : train.speed,
				villagers.stream().map(v -> v.position() + (v.isAlive() ? " alive hp=" + v.getHealth() : " DEAD")).toList(),
				com.ysh061109.conductor.rail.RailFeeder.isFeeding(player.getUUID()), com.ysh061109.conductor.rail.RailFeeder.laid(player.getUUID()));
		});
	}

	private static void script() {
		step(0, () -> {
			com.ysh061109.conductor.Config.AUTO_RUN.set(true); // 촬영에는 키를 누를 수 없으니 자동으로 달리게 합니다
			com.ysh061109.conductor.Config.RAIL_MODE.set(com.ysh061109.conductor.Config.RailMode.valueOf(System.getProperty("conductor.mode", "AHEAD")));
			com.ysh061109.conductor.Config.LIFETIME_SECONDS.set(0); // 폭발은 아래에서 직접 일으킵니다
			Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setYRot(90); // 서쪽을 보고 있어도 남쪽에 있는 주민을 향해 레일이 깔려야 합니다
			player.setXRot(0);
			var villager = new net.minecraft.world.entity.npc.Villager(net.minecraft.world.entity.EntityType.VILLAGER, player.serverLevel());
			villager.setPos(player.getX(), player.getY(), player.getZ() + 55);
			villager.setNoAi(true);
			villager.setPersistenceRequired();
			boolean added = player.serverLevel().addFreshEntity(villager);
			com.ysh061109.conductor.Conductor.LOGGER.info("CHASESTATE villager added={} at {} player={}", added, villager.position(), player.position());
			var cap = com.ysh061109.conductor.RedCap.find();
			if (cap != null)
				player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(cap));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.controls()));
		});
		shot(30, "hat");
		server(5, player -> TrainSpawner.start(player, com.ysh061109.conductor.rail.Chase.aim(player, player.getDirection()), com.ysh061109.conductor.rail.TrainType.valueOf(System.getProperty("conductor.train", "TWO_LINE"))));
		step(2, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		report("built");
		shot(40, "building");
		shot(60, "rails");
		report("rails");
		report("start");
		shot(120, "riding");
		report("riding");
		shot(60, "chase_a");
		report("chase_a");
		shot(40, "chase_b");
		shot(40, "chase_c");
		report("chase_c");
		shot(60, "riding2");
		server(2, player -> {
			var train = com.ysh061109.conductor.rail.Boarding.ownTrain(player);
			if (train != null)
				com.ysh061109.conductor.rail.Demolition.explode(train, player);
		});
		shot(3, "boom_a");
		shot(6, "boom_b");
		shot(8, "boom_c");
		shot(14, "boom_d");
		shot(70, "clean_a");
		shot(90, "clean_b");
		step(200, () -> Minecraft.getInstance().stop());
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
