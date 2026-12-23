package com.ysh061109.driller.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.driller.DrillerMod;
import com.ysh061109.driller.Kit;
import com.ysh061109.driller.Ghost;
import com.ysh061109.driller.Skill;
import com.ysh061109.driller.Skills;
import com.ysh061109.driller.Tools;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Cow;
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

/** CI 전용: HUD와 다섯 스킬의 가상 장치를 찍습니다. */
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

	private static void hold(String id) {
		server(2, player -> player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(id)));
	}

	private static void use(Skill skill) {
		server(2, player -> {
			player.setYRot(0);
			if (skill != Skill.FLOOR)
				player.setXRot(0);
			player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(skill.held));
			if (!Tools.carries(player, Tools.WRENCH) || !Tools.carries(player, Tools.SAW))
				Kit.give(player);
			Skills.use(player, skill);
		});
	}

	/** 스킬은 뒤에서 보면 몸에 가려지므로, 옆에 둔 화면 전용 거치대를 카메라로 씁니다. */
	private static void sideCamera() {
		step(1, () -> {
			Minecraft mc = Minecraft.getInstance();
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, mc.player.getX() - 9.0,
				mc.player.getY() + 0.6, mc.player.getZ() + 5.0);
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
			Kit.give(player);
			player.getInventory().selected = 0;
		});
		// 손에 든 것마다의 HUD
		server(10, player -> player.getInventory().selected = 0);
		hold(Tools.DRILL);
		shot(20, "hud_drill");
		hold(Tools.SAW);
		shot(10, "hud_saw");
		// 1인칭
		cows(3, 7);
		use(Skill.FLATTEN);
		shot(10, "fp_flatten");
		clearCows();
		// 옆에서
		sideCamera();
		server(40, player -> {
			var level = player.serverLevel();
			for (int dx = -2; dx <= 2; dx++)
				for (int dy = 0; dy < 3; dy++)
					for (int dz = 7; dz <= 9; dz++)
						level.setBlockAndUpdate(player.blockPosition().offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
		});
		server(12 * 20, player -> {});
		use(Skill.FLATTEN);
		shot(5, "flatten1");
		shot(8, "flatten2");
		shot(8, "flatten3");
		shot(10, "flatten4");
		server(20, player -> {});
		cows(2, 4);
		use(Skill.DASH);
		shot(5, "dash1");
		shot(7, "dash2");
		shot(8, "dash3");
		clearCows();
		server(30, player -> {});
		cows(2, 3);
		use(Skill.SPIN);
		shot(10, "spin1");
		shot(7, "spin2");
		shot(20, "spin3");
		clearCows();
		server(40, player -> {
			var level = player.serverLevel();
			var base = player.blockPosition().offset(0, 0, 8);
			for (int y = 0; y < 6; y++)
				level.setBlockAndUpdate(base.above(y), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
			for (int x = -2; x <= 2; x++)
				for (int z = -2; z <= 2; z++)
					for (int y = 4; y < 7; y++)
						if (x != 0 || z != 0)
							level.setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
								.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
		});
		shot(10, "tree");
		use(Skill.WAVE);
		shot(5, "wave1");
		shot(8, "wave2");
		shot(14, "wave3");
		server(30, player -> {});
		cows(3, 8);
		server(2, player -> player.setXRot(11.5f));
		use(Skill.FLOOR);
		shot(12, "floor1");
		shot(15, "floor2");
		clearCows();
		server(100, player -> {
			var level = player.serverLevel();
			var here = player.blockPosition();
			for (var pos : net.minecraft.core.BlockPos.betweenClosed(here.offset(-9, 0, -9), here.offset(9, 14, 16)))
				level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			int[][] trees = {{0, 6}, {5, 3}, {4, -4}, {-2, -6}, {2, 5}};
			for (int[] tree : trees) {
				var base = here.offset(tree[0], 0, tree[1]);
				for (int y = 0; y < 5; y++)
					level.setBlockAndUpdate(base.above(y), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
				for (var leaf : net.minecraft.core.BlockPos.betweenClosed(base.offset(-1, 4, -1), base.offset(1, 5, 1)))
					if (level.getBlockState(leaf).isAir())
						level.setBlockAndUpdate(leaf, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
							.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
			}
		});
		shot(10, "farm0");
		use(Skill.FARM);
		shot(12, "farm1");
		shot(15, "farm2");
		shot(40, "farm3");
		server(70, player -> {});
		shot(5, "farm4");
		playerCamera();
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
		// 카메라를 거치대로 옮기면 클라이언트가 위치를 보내지 않아 장치가 몸과 어긋나 찍힙니다: 직접 보냅니다
		if (mc.getCameraEntity() != mc.player)
			mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
				mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.onGround()));
		Screenshot.grab(mc.gameDirectory, String.format("frame_%05d.png", frame++), mc.getMainRenderTarget(), c -> {});
		if (--wait <= 0) {
			STEPS.get(next++).action.run();
			if (next < STEPS.size())
				wait = STEPS.get(next).delay;
		}
	}
}
