package com.ysh061109.plumber.test;

import java.util.UUID;

import com.ysh061109.plumber.PlumberMod;
import com.ysh061109.plumber.Ghost;
import com.ysh061109.plumber.Kit;
import com.ysh061109.plumber.Skill;
import com.ysh061109.plumber.Skills;
import com.ysh061109.plumber.Tools;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PlumberMod.ID)
@PrefixGameTestTemplate(false)
public class PlumberTests {

	/** 바닥(y=1)을 돌로 깔고 그 위에 선 가짜 플레이어(남쪽을 봄). 'empty' 템플릿에는 바닥이 없습니다. */
	private static ServerPlayer worker(GameTestHelper helper, String name) {
		Skills.stopAll(); // 앞 시험의 톱이 옆 시험의 대상을 때리지 않게
		for (int x = 0; x < 9; x++)
			for (int z = 0; z < 20; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
		for (int x = 0; x < 9; x++) // 앞 시험이 같은 자리에 남긴 블록을 치웁니다(질식 피해 방지)
			for (int y = 2; y < 10; y++)
				for (int z = 0; z < 20; z++)
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		var pos = helper.absolutePos(new BlockPos(3, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		player.getInventory().clearContent();
		Kit.give(player);
		player.getInventory().selected = 0;
		player.setShiftKeyDown(false);
		return player;
	}

	private static void hold(ServerPlayer player, String id) {
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(id));
		if (!Tools.carries(player, Tools.WRENCH))
			player.getInventory().setItem(8, Ghost.item(Tools.WRENCH));
	}

	/** 실제 우클릭 이벤트를 거쳐 발동합니다. */
	private static void click(ServerPlayer player, String id, boolean sneak) {
		hold(player, id);
		player.setShiftKeyDown(sneak);
		net.minecraftforge.common.ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	private static Cow cow(GameTestHelper helper, int x, int z) {
		return helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(x, 2, z));
	}

	private static void glassWall(GameTestHelper helper, int z) {
		for (int x = 0; x < 9; x++)
			for (int y = 2; y < 7; y++)
				helper.setBlock(new BlockPos(x, y, z), Blocks.GLASS);
	}

	@GameTest(template = "empty", batch = "plumber1", timeoutTicks = 100)
	public static void hoseSoaksAndHurts(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "hose");
		Cow cow = cow(helper, 3, 6);
		player.setXRot(10);
		click(player, Tools.PUMP, false);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(cow.getLastHurtByMob() != null, "물대포에 맞지 않았습니다");
			helper.assertTrue(Skills.isWet(cow), "젖지 않았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber2", timeoutTicks = 100)
	public static void lavaBurns(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "lava");
		Cow cow = cow(helper, 3, 5);
		player.setXRot(10);
		click(player, Tools.PIPE, false);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(cow.getLastHurtByMob() != null, "용암에 맞지 않았습니다");
			helper.assertTrue(Skills.isBurning(cow), "화상이 없습니다");
			helper.succeed();
		});
	}

	/** 젖은 대상에게 불: 증기 폭발(3 + 6). */
	@GameTest(template = "empty", batch = "plumber3", timeoutTicks = 100)
	public static void wetTargetsExplodeInSteam(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "steam");
		Cow cow = cow(helper, 3, 5);
		Skills.soak(cow);
		player.setXRot(10);
		click(player, Tools.PIPE, false);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(cow.getHealth() <= cow.getMaxHealth() - 8.9f, "추가 피해가 없습니다: " + cow.getHealth());
			helper.assertTrue(!Skills.isWet(cow), "아직 젖어 있습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber4", timeoutTicks = 120)
	public static void blazeTurretShoots(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "turret");
		Cow cow = cow(helper, 3, 13);
		player.setXRot(16);
		click(player, Tools.BURNER, false);
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(cow.getLastHurtByMob() != null, "포탑이 맞히지 못했습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber5", timeoutTicks = 100)
	public static void thrownTankBursts(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "tank");
		Cow cow = cow(helper, 3, 8);
		player.setXRot(12);
		click(player, Tools.TANK, false);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "탱크에 맞지 않았습니다");
			helper.assertTrue(Skills.isWet(cow), "젖지 않았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber6", timeoutTicks = 100)
	public static void wallsBlockWater(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "wall");
		glassWall(helper, 4);
		Cow cow = cow(helper, 3, 7);
		click(player, Tools.PUMP, false);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(cow.getLastHurtByMob() == null && !Skills.isWet(cow), "벽 너머에 닿았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber7", timeoutTicks = 100)
	public static void teammatesAreSpared(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "team");
		Cow cow = cow(helper, 3, 5);
		var board = helper.getLevel().getScoreboard();
		var team = board.addPlayerTeam("plumber_test");
		team.setAllowFriendlyFire(false);
		board.addPlayerToTeam(player.getScoreboardName(), team);
		board.addPlayerToTeam(cow.getScoreboardName(), team);
		player.setXRot(10);
		click(player, Tools.PIPE, false);
		helper.runAfterDelay(30, () -> {
			boolean spared = cow.getLastHurtByMob() == null;
			board.removePlayerTeam(team);
			helper.assertTrue(spared, "팀원이 맞았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "plumber8")
	public static void needsWrenchAndHasCooldown(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "need");
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Tools.PUMP));
		helper.assertTrue(Tools.skillFor(player) == null, "렌치 없이 발동합니다");
		player.getInventory().setItem(5, Ghost.item(Tools.WRENCH));
		helper.assertTrue(Tools.skillFor(player) == Skill.HOSE, "물대포가 아닙니다");
		player.setShiftKeyDown(true);
		helper.assertTrue(Tools.skillFor(player) == Skill.LEAP, "도약이 아닙니다");
		helper.assertTrue(Skills.use(player, Skill.LEAP), "도약이 나가지 않습니다");
		helper.assertTrue(player.getDeltaMovement().y > 0.5, "뛰어오르지 않습니다");
		helper.assertTrue(!Skills.use(player, Skill.LEAP), "대기시간이 없습니다");
		player.setShiftKeyDown(false);
		helper.succeed();
	}
}
