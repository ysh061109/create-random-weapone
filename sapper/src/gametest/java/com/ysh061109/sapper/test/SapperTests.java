package com.ysh061109.sapper.test;

import java.util.UUID;

import com.ysh061109.sapper.Field;
import com.ysh061109.sapper.Ghost;
import com.ysh061109.sapper.Kit;
import com.ysh061109.sapper.Mine;
import com.ysh061109.sapper.Registrations;
import com.ysh061109.sapper.SapperMod;
import com.ysh061109.sapper.Skill;
import com.ysh061109.sapper.Tools;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** 골렘은 튼튼해서 지뢰를 맞아도 살아 있으므로 피해를 확인하기 좋습니다. 배치마다 하나씩 돌아 서로 섞이지 않습니다. */
@GameTestHolder(SapperMod.ID)
@PrefixGameTestTemplate(false)
public class SapperTests {

	/** 바닥(y=1)을 돌로 깔고 그 위에 선 가짜 플레이어(남쪽을 봄). 'empty' 템플릿에는 바닥이 없습니다. */
	private static ServerPlayer sapper(GameTestHelper helper, String name) {
		Field.reset();
		for (int x = 0; x < 9; x++)
			for (int z = 0; z < 20; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
		for (int x = 0; x < 9; x++)
			for (int y = 2; y < 10; y++)
				for (int z = 0; z < 20; z++)
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
		// 앞 시험이 남긴 대상을 치웁니다
		var area = new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(4, 3, 10))).inflate(24);
		helper.getLevel().getEntitiesOfClass(IronGolem.class, area).forEach(net.minecraft.world.entity.Entity::discard);
		ServerPlayer player = player(helper, name);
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

	private static ServerPlayer player(GameTestHelper helper, String name) {
		return FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
	}

	/** 바닥의 (x, z) 칸을 겨누게 합니다. */
	private static void lookAt(GameTestHelper helper, ServerPlayer player, int x, int z) {
		Vec3 point = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, 2, z)));
		Vec3 way = point.subtract(player.getEyePosition());
		player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z))));
	}

	/** 그 지뢰 부품을 들고 실제 우클릭 이벤트를 거칩니다. */
	private static void click(ServerPlayer player, Skill skill, boolean sneak) {
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(skill.held));
		if (!Tools.carries(player, Tools.WRENCH))
			player.getInventory().setItem(8, Ghost.item(Tools.WRENCH));
		player.setShiftKeyDown(sneak);
		ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	private static IronGolem golem(GameTestHelper helper, int x, int z) {
		return helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(x, 2, z));
	}

	@GameTest(template = "empty", batch = "s1", timeoutTicks = 100)
	public static void thrownMineLandsWhereAimedAndArms(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "throw");
		lookAt(helper, player, 3, 10);
		click(player, Skill.BETTY, false);
		helper.runAfterDelay(45, () -> {
			helper.assertTrue(Field.mines().size() == 1, "지뢰 수: " + Field.mines().size());
			Mine mine = Field.mines().get(0);
			helper.assertTrue(mine.armed(), "장전되지 않았습니다: " + mine.state());
			Vec3 want = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 10)));
			helper.assertTrue(mine.position().distanceTo(want) < 1, "엉뚱한 곳: " + mine.position().subtract(want));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s2", timeoutTicks = 100)
	public static void bettyExplodes(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "betty");
		lookAt(helper, player, 3, 9);
		click(player, Skill.BETTY, false);
		IronGolem[] golem = new IronGolem[1];
		helper.runAfterDelay(45, () -> golem[0] = golem(helper, 3, 9));
		helper.runAfterDelay(75, () -> {
			helper.assertTrue(golem[0].getHealth() <= golem[0].getMaxHealth() - 14, "도약 지뢰 피해: " + golem[0].getHealth());
			helper.assertTrue(Field.mines().isEmpty(), "지뢰가 남았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s3", timeoutTicks = 160)
	public static void sawChasesAndCuts(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "saw");
		lookAt(helper, player, 3, 8);
		click(player, Skill.SAW, false);
		IronGolem[] golem = new IronGolem[1];
		helper.runAfterDelay(45, () -> golem[0] = golem(helper, 6, 10));
		helper.runAfterDelay(120, () -> {
			helper.assertTrue(golem[0].getHealth() <= golem[0].getMaxHealth() - 20, "톱날 피해: " + golem[0].getHealth());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s4", timeoutTicks = 100)
	public static void shrapnelHitsOnlyTheFront(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "shrapnel");
		lookAt(helper, player, 3, 8);
		click(player, Skill.SHRAPNEL, false);
		IronGolem[] golems = new IronGolem[2];
		helper.runAfterDelay(45, () -> {
			golems[1] = golem(helper, 3, 5); // 뒤쪽
			golems[0] = golem(helper, 3, 12); // 앞쪽
		});
		helper.runAfterDelay(70, () -> {
			helper.assertTrue(golems[0].getHealth() < golems[0].getMaxHealth() - 10, "앞의 적이 안 맞았습니다: " + golems[0].getHealth());
			helper.assertTrue(golems[1].getHealth() == golems[1].getMaxHealth(), "뒤의 적이 맞았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s5", timeoutTicks = 160)
	public static void bindRootsAndAmplifies(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "bind");
		lookAt(helper, player, 3, 9);
		click(player, Skill.BIND, false);
		IronGolem[] golem = new IronGolem[1];
		float[] after = new float[1];
		helper.runAfterDelay(45, () -> golem[0] = golem(helper, 3, 9));
		helper.runAfterDelay(52, () -> {
			helper.assertTrue(golem[0].hasEffect(Registrations.BOUND.get()), "묶이지 않았습니다");
			after[0] = golem[0].getHealth();
		});
		helper.runAfterDelay(53, () -> {
			Field.reset();
			lookAt(helper, player, 3, 9);
			click(player, Skill.BETTY, false);
		});
		helper.runAfterDelay(110, () -> {
			float lost = after[0] - golem[0].getHealth();
			helper.assertTrue(lost >= 22, "묶인 적에게 1.5배가 아닙니다: " + lost);
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s6", timeoutTicks = 120)
	public static void leverDetonatesEverything(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "lever");
		lookAt(helper, player, 2, 8);
		click(player, Skill.BETTY, false);
		lookAt(helper, player, 5, 14);
		click(player, Skill.BETTY, false);
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(Field.mines().size() == 2, "지뢰 수: " + Field.mines().size());
			click(player, Skill.DETONATE, false);
		});
		helper.runAfterDelay(95, () -> {
			helper.assertTrue(Field.mines().isEmpty(), "안 터진 지뢰: " + Field.mines().size());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s7", timeoutTicks = 100)
	public static void teammatesDoNotTrigger(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "team");
		var board = helper.getLevel().getScoreboard();
		var team = board.addPlayerTeam("sapper_test");
		team.setAllowFriendlyFire(false);
		board.addPlayerToTeam(player.getScoreboardName(), team);
		lookAt(helper, player, 3, 9);
		click(player, Skill.BETTY, false);
		helper.runAfterDelay(45, () -> {
			IronGolem golem = golem(helper, 3, 9);
			board.addPlayerToTeam(golem.getScoreboardName(), team);
		});
		helper.runAfterDelay(80, () -> {
			boolean waiting = Field.mines().size() == 1 && Field.mines().get(0).armed();
			board.removePlayerTeam(team);
			helper.assertTrue(waiting, "팀원에게 반응했습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s8")
	public static void chargesRunOut(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "stock");
		lookAt(helper, player, 3, 10);
		for (int i = 0; i < 3; i++)
			click(player, Skill.BETTY, false);
		helper.assertTrue(Field.charges(player, Skill.BETTY) == 0, "남은 개수: " + Field.charges(player, Skill.BETTY));
		click(player, Skill.BETTY, false);
		helper.assertTrue(Field.mines().size() == 3, "빈 채로 던졌습니다: " + Field.mines().size());
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Skill.SAW.held));
		helper.assertTrue(Tools.skillFor(player) == null, "렌치 없이 발동합니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "s9", timeoutTicks = 100)
	public static void wrenchDefusesAndFistDetonates(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "defuse");
		ServerPlayer enemy = player(helper, "defuser");
		lookAt(helper, player, 2, 8);
		click(player, Skill.BETTY, false);
		lookAt(helper, player, 5, 14);
		click(player, Skill.BETTY, false);
		helper.runAfterDelay(45, () -> {
			var boxes = helper.getLevel().getEntities(EntityType.INTERACTION, e -> e.distanceToSqr(player) < 400);
			helper.assertTrue(boxes.size() == 2, "몸통 수: " + boxes.size());
			enemy.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Tools.WRENCH));
			ForgeHooks.onPlayerAttackTarget(enemy, boxes.get(0));
			helper.assertTrue(Field.mines().stream().filter(Mine::armed).count() == 1, "렌치로 해체되지 않았습니다");
			enemy.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			ForgeHooks.onPlayerAttackTarget(enemy, boxes.get(1));
		});
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(Field.mines().stream().anyMatch(m -> m.state() == Mine.State.FIRING), "맨손에 터지지 않았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "s10", timeoutTicks = 120)
	public static void explosionsChain(GameTestHelper helper) {
		ServerPlayer player = sapper(helper, "chain");
		lookAt(helper, player, 3, 9);
		click(player, Skill.BETTY, false);
		lookAt(helper, player, 3, 12);
		click(player, Skill.BETTY, false);
		helper.runAfterDelay(45, () -> golem(helper, 3, 8));
		helper.runAfterDelay(90, () -> {
			helper.assertTrue(Field.mines().isEmpty(), "연쇄되지 않았습니다: " + Field.mines().size());
			helper.succeed();
		});
	}
}
