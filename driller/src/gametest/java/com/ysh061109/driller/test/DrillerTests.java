package com.ysh061109.driller.test;

import java.util.UUID;

import com.ysh061109.driller.DrillerMod;
import com.ysh061109.driller.Ghost;
import com.ysh061109.driller.Kit;
import com.ysh061109.driller.Skill;
import com.ysh061109.driller.Skills;
import com.ysh061109.driller.Tools;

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

@GameTestHolder(DrillerMod.ID)
@PrefixGameTestTemplate(false)
public class DrillerTests {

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

	private static void hurtSoon(GameTestHelper helper, Cow cow, int ticks) {
		helper.runAfterDelay(ticks, () -> {
			helper.assertTrue(cow.getLastHurtByMob() != null, "소가 다치지 않았습니다" + why(helper, cow));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "driller1", timeoutTicks = 100)
	public static void pistonFlattensTheGround(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "flat");
		for (int y = 2; y <= 4; y++)
			for (int x = 1; x <= 5; x++)
				helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 9), Blocks.CHEST);
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 8));
		click(player, Tools.DRILL, true);
		helper.runAfterDelay(50, () -> {
			for (int y = 2; y <= 4; y++)
				for (int x = 1; x <= 5; x++)
					helper.assertBlock(new BlockPos(x, y, 6), b -> b == Blocks.AIR, "벽이 남아 있습니다");
			helper.assertBlock(new BlockPos(3, 1, 6), b -> b == Blocks.STONE, "바닥까지 부서졌습니다");
			helper.assertBlock(new BlockPos(3, 2, 9), b -> b == Blocks.CHEST, "상자가 부서졌습니다");
			helper.assertTrue(cow.getLastHurtByMob() != null, "소가 다치지 않았습니다" + why(helper, cow));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "driller2", timeoutTicks = 80)
	public static void drillDashHits(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "dash");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 4));
		click(player, Tools.DRILL, false);
		hurtSoon(helper, cow, 20);
	}

	@GameTest(template = "empty", batch = "driller3", timeoutTicks = 100)
	public static void spinningSawCutsFourBlocksAway(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "spin");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 1));
		click(player, Tools.SAW, true);
		hurtSoon(helper, cow, 40);
	}

	@GameTest(template = "empty", batch = "driller4", timeoutTicks = 100)
	public static void sawWaveTakesTheWholeTreeAndHits(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "wave");
		for (int y = 2; y <= 8; y++)
			helper.setBlock(new BlockPos(3, y, 7), Blocks.OAK_LOG);
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 12));
		click(player, Tools.SAW, false);
		helper.runAfterDelay(40, () -> {
			for (int y = 2; y <= 8; y++)
				helper.assertBlock(new BlockPos(3, y, 7), b -> b == Blocks.AIR, "나무가 남아 있습니다: " + y);
			helper.assertTrue(cow.getLastHurtByMob() != null, "소가 다치지 않았습니다" + why(helper, cow));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "driller5", timeoutTicks = 100)
	public static void floorSawsAppearWhereAimed(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "floor");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 9));
		hold(player, Tools.WRENCH);
		player.getInventory().setItem(7, Ghost.item(Tools.SAW));
		player.setXRot(11.5f); // 8칸 앞 바닥
		net.minecraftforge.common.ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
		hurtSoon(helper, cow, 30);
	}

	/** 렌치를 지녀야 하고, 드릴·톱이 설치되지 않으며, 쓰고 나면 대기시간이 있다. */
	@GameTest(template = "empty", batch = "driller6")
	public static void needsWrenchAndHasCooldown(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "need");
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Tools.SAW));
		helper.assertTrue(Tools.skillFor(player) == null, "렌치 없이 발동합니다");
		player.getInventory().setItem(5, Ghost.item(Tools.WRENCH));
		helper.assertTrue(Tools.skillFor(player) == Skill.WAVE, "벌목 톱이 아닙니다");
		player.setShiftKeyDown(true);
		helper.assertTrue(Tools.skillFor(player) == Skill.SPIN, "회전 톱이 아닙니다");
		helper.assertTrue(!Skills.use(player, Skill.DASH), "드릴을 들지 않고 돌진이 나갑니다");
		helper.assertTrue(Skills.use(player, Skill.SPIN), "톱 스킬이 나가지 않습니다");
		helper.assertTrue(!Skills.use(player, Skill.SPIN), "대기시간이 없습니다");
		player.setShiftKeyDown(false);
		helper.succeed();
	}

	/** 벽 뒤의 대상은 톱에 맞지 않는다. */
	@GameTest(template = "empty", batch = "driller7", timeoutTicks = 100)
	public static void wallsBlockTheSpinningSaw(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "wall");
		for (int y = 2; y <= 5; y++)
			for (int z = 0; z <= 3; z++)
				helper.setBlock(new BlockPos(5, y, z), Blocks.GLASS);
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 1));
		click(player, Tools.SAW, true);
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "벽 너머의 소가 맞았습니다" + why(helper, cow));
			for (int y = 2; y <= 5; y++)
				for (int z = 0; z <= 3; z++)
					helper.setBlock(new BlockPos(5, y, z), Blocks.AIR);
			helper.succeed();
		});
	}

	/** 아군 공격이 꺼진 팀원은 맞지 않는다. */
	@GameTest(template = "empty", batch = "driller8", timeoutTicks = 100)
	public static void teammatesAreSpared(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "team");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 1));
		var board = helper.getLevel().getScoreboard();
		var team = board.addPlayerTeam("driller_test");
		team.setAllowFriendlyFire(false);
		board.addPlayerToTeam(player.getScoreboardName(), team);
		board.addPlayerToTeam(cow.getScoreboardName(), team);
		click(player, Tools.SAW, true);
		helper.runAfterDelay(50, () -> {
			boolean spared = cow.getHealth() == cow.getMaxHealth();
			board.removePlayerTeam(team);
			helper.assertTrue(spared, "팀원이 맞았습니다" + why(helper, cow));
			helper.succeed();
		});
	}

	/** 회전 톱은 한 대상에게 정해진 횟수(6 × 3)까지만 피해를 준다. */
	@GameTest(template = "empty", batch = "driller9", timeoutTicks = 140)
	public static void spinningSawDamageIsCapped(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "cap");
		var golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(6, 2, 1));
		click(player, Tools.SAW, true);
		helper.runAfterDelay(100, () -> {
			float lost = golem.getMaxHealth() - golem.getHealth();
			helper.assertTrue(lost > 0 && lost <= 18.01f, "피해 " + lost);
			helper.succeed();
		});
	}

	private static String why(GameTestHelper helper, Cow cow) {
		var source = cow.getLastDamageSource();
		return " 체력 " + cow.getHealth() + " 원인 " + (source == null ? "없음" : source.getMsgId() + " " + source.getEntity())
			+ " 위치 " + cow.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
	}

	/** 톱으로 나무를 우클릭하면 나무 공장: 나무째 베고 그 자리에 묘목을 심는다. */
	@GameTest(template = "empty", batch = "driller10", timeoutTicks = 220)
	public static void treeFarmFellsAndReplants(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "farm");
		helper.setBlock(new BlockPos(3, 1, 6), Blocks.DIRT);
		helper.setBlock(new BlockPos(6, 1, 2), Blocks.DIRT);
		for (int y = 2; y <= 7; y++) {
			helper.setBlock(new BlockPos(3, y, 6), Blocks.OAK_LOG);
			helper.setBlock(new BlockPos(6, y, 2), Blocks.BIRCH_LOG);
			helper.setBlock(new BlockPos(1, y, 4), Blocks.OAK_LOG); // 돌 위의 원목(건축물)
		}
		hold(player, Tools.SAW);
		BlockPos tree = helper.absolutePos(new BlockPos(3, 2, 6));
		net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, tree,
			new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(tree),
				net.minecraft.core.Direction.NORTH, tree, false));
		helper.runAfterDelay(140, () -> {
			for (int y = 3; y <= 7; y++) {
				helper.assertBlock(new BlockPos(3, y, 6), b -> b == Blocks.AIR, "참나무가 남아 있습니다");
				helper.assertBlock(new BlockPos(6, y, 2), b -> b == Blocks.AIR, "자작나무가 남아 있습니다");
			}
			helper.assertBlock(new BlockPos(3, 2, 6), b -> b == Blocks.OAK_SAPLING, "참나무 묘목이 없습니다");
			helper.assertBlock(new BlockPos(6, 2, 2), b -> b == Blocks.BIRCH_SAPLING, "자작나무 묘목이 없습니다");
			helper.assertBlock(new BlockPos(1, 4, 4), b -> b == Blocks.OAK_LOG, "건축물을 베었습니다");
			helper.succeed();
		});
	}
}
