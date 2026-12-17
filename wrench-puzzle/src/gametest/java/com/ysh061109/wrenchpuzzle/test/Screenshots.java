package com.ysh061109.wrenchpuzzle.test;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.ysh061109.wrenchpuzzle.DemolishSession;
import com.ysh061109.wrenchpuzzle.Ghost;
import com.ysh061109.wrenchpuzzle.PipeSession;
import com.ysh061109.wrenchpuzzle.PuzzleType;
import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.Size;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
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

/** CI only: opens a flat world, plays each puzzle and takes pictures. */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("wrenchpuzzle.screenshots");

	private record Step(int delay, Runnable action) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static boolean created;
	private static int next, wait = 60;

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

	private static void server(int delay, java.util.function.Consumer<ServerPlayer> action) {
		step(delay, () -> {
			var server = Minecraft.getInstance().getSingleplayerServer();
			server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
		});
	}

	private static void begin(PuzzleType type, Size size) {
		server(20, player -> {
			Puzzles.resetCooldown(player);
			boolean started = Puzzles.start(player, type, size);
			if (started)
				Puzzles.session(player).ticksLeft = 100000;
			System.out.println("START " + type + " " + started);
		});
	}

	/** 선택 창의 n번째 버튼 한가운데를 실제로 클릭합니다(창 크기에서 위치를 다시 계산). */
	private static void clickMenu(int index) {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.screen instanceof com.ysh061109.wrenchpuzzle.client.ChargeMenuScreen screen)) {
			System.out.println("MENU click " + index + ": the menu is not open (" + mc.screen + ")");
			return;
		}
		int left = screen.width / 2 - 107, top = screen.height / 2 - 49;
		double x = left + 13 + index * 98 + 45, y = top + 36 + 23;
		System.out.println("MENU click " + index + " at " + x + "," + y);
		screen.mouseClicked(x, y, 0);
	}

	private static void script() {
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item("create:wrench"));
			player.getInventory().setItem(1, Ghost.item("create:gearbox"));
			player.getInventory().setItem(2, Ghost.item("create:shaft"));
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0f, 0f);
			var cow = EntityType.COW.spawn(player.serverLevel(), player.blockPosition().south(9), MobSpawnType.COMMAND);
			cow.setNoAi(true);
		});

		begin(PuzzleType.PIPES, Size.SMALL);
		shot(30, "pipes_start");
		server(2, player -> { // all but one piece of the way
			PipeSession session = (PipeSession) Puzzles.session(player);
			for (int i = 0; i < session.pipes.path.size() - 1; i++) {
				int cell = session.pipes.path.get(i);
				while (Puzzles.session(player) != null && session.pipes.turns[cell] != session.pipes.solution[cell])
					Aim.cell(player, cell);
			}
		});
		shot(20, "pipes_almost");
		server(2, player -> {
			PipeSession session = (PipeSession) Puzzles.session(player);
			if (session == null)
				return;
			int cell = session.pipes.path.get(session.pipes.path.size() - 1);
			while (Puzzles.session(player) != null && session.pipes.turns[cell] != session.pipes.solution[cell])
				Aim.cell(player, cell);
		});
		shot(7, "pipes_flying");
		shot(30, "pipes_hit");
		shot(30, "cooldown");

		// 풀면 바로 저장되고, 우클릭 선택 창의 반출 버튼으로 방출합니다(실제 마우스 클릭으로 확인)
		server(2, player -> {
			System.out.println("MENU solved: charges=" + Puzzles.charges(player));
			Puzzles.openMenu(player);
		});
		shot(15, "menu_stored");
		step(2, () -> clickMenu(1)); // 반출
		server(2, player -> System.out.println("MENU after RELEASE: charges=" + Puzzles.charges(player)));
		shot(8, "menu_windup");
		shot(25, "menu_fired");
		server(30, player -> {
			for (var cow : player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
				player.getBoundingBox().inflate(30)))
				System.out.println("MENU cow health " + cow.getHealth() + "/" + cow.getMaxHealth());
			Puzzles.resetCooldown(player);
			Puzzles.openMenu(player);
		});
		shot(15, "menu_empty");
		step(2, () -> clickMenu(0)); // 저장 = 퍼즐 시작
		server(15, player -> {
			System.out.println("MENU after STORE click: puzzle running=" + (Puzzles.session(player) != null));
			Puzzles.fail(player);
		});

		begin(PuzzleType.PIPES, Size.LARGE);
		shot(30, "pipes_large");
		server(2, Puzzles::fail);

		begin(PuzzleType.DEMOLISH, Size.LARGE);
		shot(30, "demolish");
		server(2, player -> {
			DemolishSession session = (DemolishSession) Puzzles.session(player);
			for (int i = 0; i < 4; i++)
				Aim.click(player, session.machines.get(i).u, session.machines.get(i).v, true);
		});
		shot(20, "demolish_some");
		server(2, Puzzles::fail);

		begin(PuzzleType.SPEED, Size.MEDIUM);
		shot(30, "speed");
		// grabbing the controller opens the value panel on the client
		server(2, player -> {
			Puzzles.session(player).ticksLeft = 4000;
			Aim.click(player, 0, 0, false);
		});
		shot(30, "speed_panel");
		step(2, () -> Minecraft.getInstance().options.keyUse.setDown(false));
		shot(10, "speed_released");
		step(40, () -> Minecraft.getInstance().stop());
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || mc.getOverlay() != null)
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
		if (mc.level == null || mc.player == null
			|| (mc.screen != null && !(mc.screen instanceof com.ysh061109.wrenchpuzzle.client.ChargeMenuScreen)) || next >= STEPS.size())
			return;
		if (--wait <= 0) {
			STEPS.get(next++).action.run();
			if (next < STEPS.size())
				wait = STEPS.get(next).delay;
		}
	}
}
