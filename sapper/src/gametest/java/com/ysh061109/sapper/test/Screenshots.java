package com.ysh061109.sapper.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.sapper.SapperMod;
import com.ysh061109.sapper.Kit;
import com.ysh061109.sapper.Skill;
import com.ysh061109.sapper.Field;
import com.ysh061109.sapper.Tools;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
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

/** CI 전용: 던지기와 지뢰 네 종류, 연쇄 폭발을 찍습니다. */
@Mod.EventBusSubscriber(modid = SapperMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("sapper.screenshots");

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

	private static void golem(double right, double ahead) {
		server(1, player -> {
			var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(player.serverLevel());
			golem.setPos(player.getX() - right, player.getY(), player.getZ() + ahead);
			golem.goalSelector.removeAllGoals(g -> true);
			golem.targetSelector.removeAllGoals(g -> true);
			golem.addTag("shot");
			golem.setYRot(180);
			golem.yBodyRot = golem.yHeadRot = 180;
			player.serverLevel().addFreshEntity(golem);
		});
	}

	/** 골렘이 그 자리로 걸어가는 것처럼 조금씩 옮깁니다. */
	private static void walk(double right, double ahead, int ticks) {
		for (int i = 0; i < ticks; i++) {
			int left = ticks - i;
			server(1, player -> player.serverLevel()
				.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, player.getBoundingBox().inflate(60))
				.forEach(g -> g.teleportTo(g.getX() + (player.getX() - right - g.getX()) / left, g.getY(),
					g.getZ() + (player.getZ() + ahead - g.getZ()) / left)));
		}
	}

	/** 골렘과 지뢰를 치우고 개수를 채웁니다. */
	private static void clear() {
		server(2, player -> {
			player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class,
				player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
			Field.reset();
		});
	}

	private static void hold(String id) {
		server(2, player -> {
			var inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++)
				if (Tools.is(inventory.getItem(i), id)) {
					var held = inventory.getItem(0);
					inventory.setItem(0, inventory.getItem(i));
					inventory.setItem(i, held);
					return;
				}
		});
	}

	/** 내 화면의 시선대로 던지거나 기폭합니다. */
	private static void use(Skill skill) {
		hold(skill.held);
		server(3, player -> {
			player.setYRot(Minecraft.getInstance().player.getYRot());
			player.setXRot(Minecraft.getInstance().player.getXRot());
			Field.use(player, skill);
		});
	}

	private static void look(float yaw, float pitch) {
		step(1, () -> {
			var player = Minecraft.getInstance().player;
			player.setYRot(yaw);
			player.yRotO = yaw;
			player.yBodyRot = player.yBodyRotO = yaw;
			player.yHeadRot = player.yHeadRotO = yaw;
			player.setXRot(pitch);
		});
	}

	/** 화면 전용 거치대를 카메라로 씁니다. side·front는 플레이어 기준 거리. */
	private static void camera(double side, double height, double front, float yaw, float pitch) {
		step(1, () -> {
			Minecraft mc = Minecraft.getInstance();
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, mc.player.getX() - side,
				mc.player.getY() + height, mc.player.getZ() + front);
			stand.setYRot(yaw);
			stand.yRotO = yaw;
			stand.yHeadRot = stand.yHeadRotO = yaw;
			stand.setXRot(pitch);
			stand.xRotO = pitch;
			stand.setOldPosAndRot();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.hideGui = true; // 거치대 화면에는 손과 HUD를 그리지 않습니다
			mc.setCameraEntity(stand);
		});
	}

	private static void playerCamera() {
		step(1, () -> {
			Minecraft.getInstance().options.hideGui = false;
			Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player);
		});
	}

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.getInventory().clearContent();
			Kit.give(player);
			player.getInventory().selected = 0;
		});
		// 던지기: 내 눈과 옆에서
		look(0, 10.5f);
		use(Skill.BETTY);
		shot(4, "throw_fp");
		shot(30, "hud");
		clear();
		camera(-7, 1.2, 4.5, 90, 14);
		use(Skill.BETTY);
		shot(5, "throw_side");
		// 깔린 모습
		server(40, player -> {});
		camera(-2.0, 0.1, 7.3, 55, 36);
		shot(20, "betty_armed");
		// 도약 지뢰
		camera(-7, 1.2, 8.7, 90, 12);
		golem(0, 14);
		walk(0, 9.6, 24);
		shot(4, "betty1");
		shot(4, "betty2");
		shot(4, "betty3");
		shot(4, "betty4");
		clear();
		// 톱날 지뢰
		server(30, player -> {});
		use(Skill.SAW);
		server(40, player -> {});
		camera(-2.0, 0.1, 7.3, 55, 36);
		shot(10, "saw_armed");
		camera(-8, 2.5, 9.5, 90, 20);
		golem(2.5, 11.5);
		shot(9, "saw1");
		shot(7, "saw2");
		shot(9, "saw3");
		server(40, player -> {});
		clear();
		// 파편 지뢰
		server(20, player -> {});
		use(Skill.SHRAPNEL);
		server(40, player -> {});
		camera(-1.8, 0.1, 10.6, 140, 32);
		shot(10, "shrapnel_armed");
		camera(-10, 2.5, 12, 90, 16);
		golem(5, 14);
		golem(-1, 13);
		walk(0, 13.5, 1);
		shot(4, "shrapnel1");
		shot(3, "shrapnel2");
		shot(4, "shrapnel3");
		clear();
		// 속박 지뢰, 이어서 묶인 적에게 도약 지뢰
		server(20, player -> {});
		use(Skill.BIND);
		server(40, player -> {});
		camera(-2.0, 0.1, 7.3, 55, 36);
		shot(10, "bind_armed");
		camera(-6, 1.2, 8.7, 90, 12);
		golem(0, 11.5);
		walk(0, 9.2, 10);
		shot(6, "bind1");
		use(Skill.BETTY);
		shot(8, "bind2");
		shot(31, "bind_boom");
		shot(4, "bind_boom2");
		server(20, player -> {});
		clear();
		// 여러 개 깔고 한 번에
		server(30, player -> {});
		look(-14, 12);
		use(Skill.BETTY);
		look(14, 12);
		use(Skill.SHRAPNEL);
		look(0, 8);
		use(Skill.BETTY);
		look(-7, 6.5f);
		use(Skill.BIND);
		look(8, 6.5f);
		use(Skill.BETTY);
		playerCamera();
		look(0, 14);
		server(45, player -> {});
		shot(5, "field_fp");
		camera(-11, 5, 9, 90, 24);
		shot(15, "field_side");
		use(Skill.DETONATE);
		shot(8, "chain1");
		shot(3, "chain2");
		shot(3, "chain3");
		shot(5, "chain4");
		server(40, player -> {});
		playerCamera();
		step(20, () -> Minecraft.getInstance().setScreen(com.ysh061109.sapper.client.YaclScreen.create(null)));
		shot(20, "config");
		step(5, () -> Minecraft.getInstance().setScreen(null));
		step(60, () -> {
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
