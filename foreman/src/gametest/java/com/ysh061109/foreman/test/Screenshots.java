package com.ysh061109.foreman.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.ysh061109.foreman.ForemanMod;
import com.ysh061109.foreman.Kit;
import com.ysh061109.foreman.Ghost;
import com.ysh061109.foreman.Skill;
import com.ysh061109.foreman.Skills;
import com.ysh061109.foreman.Tools;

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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** CI 전용: HUD와 다섯 스킬의 가상 장치를 찍습니다. */
@Mod.EventBusSubscriber(modid = ForemanMod.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("foreman.screenshots");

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
			player.setXRot(skill == Skill.PRESS || skill == Skill.WHEELS ? 11.5f : 6);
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

	private static void look(float pitch) {
		step(1, () -> {
			var player = Minecraft.getInstance().player;
			player.setYRot(0);
			player.setXRot(pitch);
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
		hold(Tools.GRIP);
		shot(20, "hud_grip");
		cows(1, 9);
		use(Skill.GRIP);
		shot(5, "fp_grip");
		clearCows();
		sideCamera();
		server(40, player -> {});
		cows(1, 10);
		use(Skill.GRIP);
		shot(5, "grip1");
		shot(4, "grip2");
		clearCows();
		server(30, player -> {});
		// 압착기·벨트·휠·투척기는 쓰는 사람의 눈으로 찍어야 머리·흐름·회전·뚜껑이 보입니다
		playerCamera();
		cows(2, 8);
		look(8);
		use(Skill.PRESS);
		shot(10, "press1");
		shot(8, "press2");
		shot(3, "press3");
		clearCows();
		server(40, player -> {});
		cows(1, 5);
		look(28);
		use(Skill.BELT);
		shot(14, "belt1");
		shot(12, "belt2");
		clearCows();
		server(140, player -> {});
		cows(1, 8);
		look(10);
		use(Skill.WHEELS);
		shot(14, "wheels1");
		shot(1, "wheels2");
		shot(20, "wheels3");
		clearCows();
		server(60, player -> {});
		sideCamera();
		Vec3[] pad = new Vec3[1];
		server(2, player -> pad[0] = player.position());
		use(Skill.EJECTOR);
		server(30, player -> { // 장전된 뒤에 올라선 적
			var cow = net.minecraft.world.entity.EntityType.COW.create(player.serverLevel());
			cow.setPos(pad[0]);
			cow.setInvulnerable(true);
			player.serverLevel().addFreshEntity(cow);
		});
		shot(2, "eject1");
		shot(6, "eject2");
		clearCows();
		playerCamera();
		step(20, () -> Minecraft.getInstance().setScreen(com.ysh061109.foreman.client.YaclScreen.create(null)));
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
