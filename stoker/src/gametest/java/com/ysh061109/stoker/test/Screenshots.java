package com.ysh061109.stoker.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.stoker.StokerMod;
import com.ysh061109.stoker.Kit;
import com.ysh061109.stoker.Skill;
import com.ysh061109.stoker.Skills;
import com.ysh061109.stoker.Tools;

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

/** CI 전용: 등 장비와 다섯 스킬을 찍습니다. */
@Mod.EventBusSubscriber(modid = StokerMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("stoker.screenshots");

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

	/** 튼튼한 골렘을 대상으로 씁니다. 물리(들려 올라감·날아감)는 그대로 두고 판단만 멈춥니다. */
	private static void golems(double right, double ahead) {
		server(2, player -> {
			var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(player.serverLevel());
			golem.setPos(player.getX() - right, player.getY(), player.getZ() + ahead);
			golem.goalSelector.removeAllGoals(g -> true);
			golem.targetSelector.removeAllGoals(g -> true);
			golem.setInvulnerable(true);
			golem.setYRot(180);
			golem.yBodyRot = golem.yHeadRot = 180;
			player.serverLevel().addFreshEntity(golem);
		});
	}

	private static void clearGolems() {
		server(2, player -> player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class,
			player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard));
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

	private static void use(Skill skill) {
		hold(skill.held);
		server(3, player -> {
			player.setYRot(Minecraft.getInstance().player.getYRot());
			player.setXRot(Minecraft.getInstance().player.getXRot());
			Skills.resetCooldowns();
			Skills.use(player, skill);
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
		look(0, 0);
		// 등 장비: 뒤 옆, 앞에서
		camera(-2.2, 0.4, -2.4, 42, 8);
		shot(40, "pack_back");
		camera(2.6, 0.2, 2.2, -130, 6);
		shot(20, "pack_front");
		// 화염구: 옆에서
		golems(0, 9);
		camera(-7, 1.0, 3.5, 90, 10);
		use(Skill.VOLLEY);
		shot(6, "volley1");
		shot(4, "volley2");
		// 화염구: 내 눈으로
		playerCamera();
		look(0, 4);
		use(Skill.VOLLEY);
		shot(6, "volley_fp");
		clearGolems();
		server(30, player -> {});
		golems(0, 5);
		camera(-6, 0.8, 3.0, 90, 8);
		use(Skill.BREATH);
		shot(10, "breath1");
		playerCamera();
		shot(6, "breath_fp");
		clearGolems();
		server(40, player -> {});
		golems(1, 9);
		look(6, 4);
		camera(-10, 2.5, 5, 90, 10);
		use(Skill.THROW);
		shot(9, "throw1");
		shot(8, "throw2");
		shot(8, "throw3");
		shot(8, "throw4");
		clearGolems();
		server(50, player -> {});
		playerCamera();
		look(0, 16);
		golems(-4, 11);
		use(Skill.TURRET);
		shot(26, "turret1");
		camera(-6, 1.2, 3.0, 75, 8);
		shot(22, "turret2");
		playerCamera();
		server(220, player -> {});
		clearGolems();
		golems(0, 9);
		look(0, 4);
		camera(-2.4, 0.5, -2.2, 46, 8);
		use(Skill.CAKE);
		shot(10, "cake1");
		shot(16, "cake2");
		camera(-7, 1.0, 3.5, 90, 10);
		use(Skill.VOLLEY);
		shot(8, "blue1");
		use(Skill.BREATH);
		shot(14, "blue2");
		playerCamera();
		hold(Tools.BURNER);
		shot(20, "hud");
		// 화염 도약
		clearGolems();
		server(80, player -> {});
		look(0, -10);
		camera(-9, 2.0, 6, 90, 6);
		use(Skill.LEAP);
		shot(5, "leap1");
		shot(6, "leap2");
		// 자동 요격: 화살을 낚아채 되던집니다
		playerCamera();
		server(50, player -> {});
		golems(0, 10);
		look(0, 0);
		camera(-3.5, 1.0, 3.0, 62, 10);
		server(20, player -> {
			player.setInvulnerable(false);
			var shooter = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class,
				player.getBoundingBox().inflate(30)).get(0);
			var arrow = new net.minecraft.world.entity.projectile.Arrow(player.serverLevel(), shooter);
			arrow.setPos(player.getX(), player.getY() + 1.3, player.getZ() + 4);
			arrow.shoot(0, 0.03, -1, 1.6f, 0);
			player.serverLevel().addFreshEntity(arrow);
		});
		shot(3, "catch1");
		shot(3, "catch2");
		server(20, player -> player.setInvulnerable(true));
		step(20, () -> Minecraft.getInstance().setScreen(com.ysh061109.stoker.client.YaclScreen.create(null)));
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
