package com.ysh061109.driller.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.driller.DrillerMod;
import com.ysh061109.driller.Kit;
import com.ysh061109.driller.Registrations;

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

/** CI 전용: 드릴과 톱의 모습(1·3인칭, 인벤토리), 드릴 찌르기, 드릴 불도저, 회전 톱날을 찍습니다. */
@Mod.EventBusSubscriber(modid = DrillerMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("driller.screenshots");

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

	private static void cows(int count, double ahead) {
		server(2, player -> {
			for (int i = 0; i < count; i++) {
				var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
				cow.setPos(player.getX() + (i - (count - 1) / 2.0) * 2.0, player.getY(), player.getZ() + ahead);
				cow.setNoAi(true);
				cow.setInvulnerable(true);
				player.serverLevel().addFreshEntity(cow);
			}
		});
	}

	private static void clearCows() {
		server(2, player -> player.serverLevel().getEntitiesOfClass(Cow.class, player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard));
	}

	private static void use(net.minecraft.world.item.Item item, boolean sneak) {
		server(2, player -> {
			player.getCooldowns().removeCooldown(item);
			player.setYRot(0);
			player.setXRot(0);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
			player.setShiftKeyDown(sneak);
			player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
			player.setShiftKeyDown(false);
		});
	}

	/** 스킬은 뒤에서 보면 몸에 가려지므로, 옆에 둔 화면 전용 거치대를 카메라로 씁니다. */
	private static void sideCamera() {
		step(1, () -> {
			Minecraft mc = Minecraft.getInstance();
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, mc.player.getX() - 7.5,
				mc.player.getY() + 0.6, mc.player.getZ() + 4.0);
			stand.setYRot(-90);
			stand.yRotO = -90;
			stand.yHeadRot = stand.yHeadRotO = -90;
			stand.setXRot(10);
			stand.xRotO = 10;
			stand.setOldPosAndRot();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.setCameraEntity(stand);
		});
	}

	private static void playerCamera() {
		step(1, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player));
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
		hold(Registrations.DRILL.get());
		shot(16, "fp_drill");
		hold(Registrations.SAW.get());
		shot(16, "fp_saw");
		hold(Registrations.BLADE.get());
		shot(16, "fp_blade");
		step(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		hold(Registrations.DRILL.get());
		shot(8, "tp_drill");
		hold(Registrations.SAW.get());
		shot(8, "tp_saw");
		sideCamera();
		// 드릴 찌르기
		cows(3, 4);
		use(Registrations.DRILL.get(), false);
		shot(5, "stab1");
		shot(6, "stab2");
		shot(10, "stab3");
		clearCows();
		// 드릴 불도저 (블록 벽을 앞에 세운다)
		server(30, player -> {
			var level = player.serverLevel();
			for (int dx = -2; dx <= 2; dx++)
				for (int dy = 0; dy < 3; dy++)
					for (int dz = 7; dz <= 8; dz++)
						level.setBlockAndUpdate(player.blockPosition().offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
		});
		cows(2, 5);
		use(Registrations.DRILL.get(), true);
		shot(8, "bulldoze1");
		shot(10, "bulldoze2");
		shot(10, "bulldoze3");
		shot(16, "bulldoze4");
		clearCows();
		// 회전 톱날
		cows(4, 2);
		use(Registrations.SAW.get(), false);
		shot(6, "saw1");
		shot(7, "saw2");
		shot(9, "saw3");
		playerCamera();
		server(40, player -> {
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
