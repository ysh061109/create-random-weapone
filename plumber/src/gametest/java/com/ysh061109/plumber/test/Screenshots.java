package com.ysh061109.plumber.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.plumber.PlumberMod;
import com.ysh061109.plumber.Kit;
import com.ysh061109.plumber.Ghost;
import com.ysh061109.plumber.Skill;
import com.ysh061109.plumber.Skills;
import com.ysh061109.plumber.Tools;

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
@Mod.EventBusSubscriber(modid = PlumberMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("plumber.screenshots");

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
			if (skill != Skill.TURRET)
				player.setXRot(skill == Skill.LEAP ? 0 : 6);
			player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(skill.held));
			Skills.resetCooldowns();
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
			player.getInventory().setItem(8, Ghost.item(Tools.WRENCH)); // 손의 칸을 바꿔 들어도 렌치는 남게
			Kit.give(player);
			player.getInventory().selected = 0;
		});
		hold(Tools.PUMP);
		shot(20, "hud_pump");
		// 1인칭
		cows(3, 7);
		use(Skill.HOSE);
		shot(12, "fp_hose");
		server(40, player -> {});
		use(Skill.LAVA);
		shot(14, "fp_lava");
		clearCows();
		// 옆에서
		sideCamera();
		server(60, player -> {});
		cows(2, 7);
		use(Skill.HOSE);
		shot(8, "hose1");
		shot(10, "hose2");
		server(30, player -> {});
		use(Skill.LAVA);
		shot(10, "lava1");
		shot(12, "lava2");
		clearCows();
		server(40, player -> {});
		cows(3, 9);
		use(Skill.TANK);
		shot(4, "tank1");
		shot(4, "tank2");
		shot(3, "tank3");
		shot(3, "tank4");
		clearCows();
		server(30, player -> {});
		cows(2, 11);
		server(2, player -> player.setXRot(16f));
		use(Skill.TURRET);
		shot(14, "turret1");
		shot(9, "turret2");
		shot(14, "turret3");
		clearCows();
		server(150, player -> {});
		use(Skill.LEAP);
		shot(4, "leap1");
		shot(5, "leap2");
		// 젖음과 증기 폭발
		server(60, player -> player.setXRot(6));
		server(2, player -> {
			for (int i = 0; i < 2; i++) {
				var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
				cow.setPos(player.getX() + i * 1.6 - 0.8, player.getY(), player.getZ() + 5);
				cow.setNoAi(true);
				player.serverLevel().addFreshEntity(cow);
				Skills.soak(cow);
			}
		});
		shot(12, "soaked");
		use(Skill.LAVA);
		shot(5, "steam1");
		shot(6, "steam2");
		clearCows();
		server(60, player -> player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
			com.ysh061109.plumber.Registrations.SOAKED.get(), 120, 0, false, false, true)));
		shot(20, "fp_soaked");
		playerCamera();
		step(20, () -> Minecraft.getInstance().setScreen(com.ysh061109.plumber.client.YaclScreen.create(null)));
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
