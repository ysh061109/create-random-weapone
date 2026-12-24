package com.ysh061109.foreman.test;

import java.util.UUID;

import com.ysh061109.foreman.ForemanMod;
import com.ysh061109.foreman.Ghost;
import com.ysh061109.foreman.Kit;
import com.ysh061109.foreman.Skill;
import com.ysh061109.foreman.Skills;
import com.ysh061109.foreman.Tools;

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

@GameTestHolder(ForemanMod.ID)
@PrefixGameTestTemplate(false)
public class ForemanTests {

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

	@GameTest(template = "empty", batch = "foreman1", timeoutTicks = 100)
	public static void gripPullsTheTarget(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "grip");
		Cow cow = cow(helper, 3, 10);
		double before = cow.getZ();
		player.setXRot(6);
		click(player, Tools.GRIP, false);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(cow.getLastHurtByMob() != null, "집게가 닿지 않았습니다");
			helper.assertTrue(cow.getZ() < before - 2, "끌려오지 않았습니다: " + (before - cow.getZ()));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman2", timeoutTicks = 100)
	public static void gripGrapplesWalls(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "grapple");
		glassWall(helper, 9);
		click(player, Tools.GRIP, false);
		helper.runAfterDelay(7, () -> {
			helper.assertTrue(player.getDeltaMovement().z > 0.5, "벽으로 끌려가지 않습니다: " + player.getDeltaMovement());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman3", timeoutTicks = 100)
	public static void pressFlattens(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "press");
		// 소는 프레스 한 방에 죽으므로 골렘으로 확인합니다
		var cow = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(3, 2, 9));
		player.setXRot(11.5f);
		click(player, Tools.PRESS, false);
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "프레스에 맞지 않았습니다");
			helper.assertTrue(Skills.isSquashed(cow), "납작해지지 않았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman4", timeoutTicks = 100)
	public static void beltCarriesAway(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "belt");
		Cow cow = cow(helper, 3, 4);
		double before = cow.getZ();
		click(player, Tools.BELT, false);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(cow.getZ() > before + 3, "실려 가지 않았습니다: " + (cow.getZ() - before));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman5", timeoutTicks = 100)
	public static void sneakingReversesTheBelt(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "reverse");
		Cow cow = cow(helper, 3, 9);
		double before = cow.getZ();
		click(player, Tools.BELT, true);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(cow.getZ() < before - 3, "끌려오지 않았습니다: " + (before - cow.getZ()));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman6", timeoutTicks = 140)
	public static void wheelsPullAndGrind(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "wheels");
		Cow cow = cow(helper, 5, 9);
		player.setXRot(11.5f);
		click(player, Tools.WHEEL, false);
		helper.runAfterDelay(70, () -> {
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "갈리지 않았습니다: " + cow.position()
				.subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO))));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman7", timeoutTicks = 100)
	public static void ejectorLaunchesBoth(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "eject");
		click(player, Tools.EJECTOR, false);
		helper.assertTrue(player.getDeltaMovement().y > 0.8, "튀어 오르지 않습니다");
		Cow cow = cow(helper, 3, 1);
		double floor = cow.getY();
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(cow.getY() > floor + 3, "적이 날아가지 않았습니다: " + (cow.getY() - floor));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman8", timeoutTicks = 100)
	public static void teammatesAreSpared(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "team");
		Cow cow = cow(helper, 3, 9);
		var board = helper.getLevel().getScoreboard();
		var team = board.addPlayerTeam("foreman_test");
		team.setAllowFriendlyFire(false);
		board.addPlayerToTeam(player.getScoreboardName(), team);
		board.addPlayerToTeam(cow.getScoreboardName(), team);
		player.setXRot(11.5f);
		click(player, Tools.PRESS, false);
		helper.runAfterDelay(30, () -> {
			boolean spared = cow.getHealth() == cow.getMaxHealth() && !Skills.isSquashed(cow);
			board.removePlayerTeam(team);
			helper.assertTrue(spared, "팀원이 맞았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman9")
	public static void needsWrenchAndHasCooldown(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "need");
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Tools.PRESS));
		helper.assertTrue(Tools.skillFor(player) == null, "렌치 없이 발동합니다");
		player.getInventory().setItem(5, Ghost.item(Tools.WRENCH));
		helper.assertTrue(Tools.skillFor(player) == Skill.PRESS, "프레스가 아닙니다");
		player.setShiftKeyDown(true);
		helper.assertTrue(Tools.skillFor(player) == null, "웅크려도 설치할 수 없습니다");
		player.setShiftKeyDown(false);
		helper.assertTrue(Skills.use(player, Skill.PRESS), "프레스가 나가지 않습니다");
		helper.assertTrue(!Skills.use(player, Skill.PRESS), "대기시간이 없습니다");
		helper.succeed();
	}
}
