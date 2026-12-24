package com.ysh061109.foreman.test;

import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.ysh061109.foreman.ForemanConfig;
import com.ysh061109.foreman.ForemanMod;
import com.ysh061109.foreman.Ghost;
import com.ysh061109.foreman.Kit;
import com.ysh061109.foreman.Skill;
import com.ysh061109.foreman.Skills;
import com.ysh061109.foreman.Tools;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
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
		double floor = cow.getY(), before = cow.getZ();
		helper.runAfterDelay(18, () -> {
			helper.assertTrue(cow.getY() > floor + 1.5, "적이 뜨지 않았습니다: " + (cow.getY() - floor));
			helper.assertTrue(cow.getZ() > before + 4, "앞으로 던져지지 않았습니다: " + (cow.getZ() - before));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "foreman10", timeoutTicks = 100)
	public static void sneakingDoesNotTriggerTheEjector(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "sneak");
		click(player, Tools.EJECTOR, false);
		Cow cow = cow(helper, 3, 1);
		cow.setShiftKeyDown(true);
		double before = cow.getZ();
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(Math.abs(cow.getZ() - before) < 0.5, "웅크렸는데 던져졌습니다");
			helper.succeed();
		});
	}

	/** Create의 규칙: 1틱에 RPM/480칸, 비켜 선 대상은 가운데로 모입니다. */
	@GameTest(template = "empty", batch = "foreman11", timeoutTicks = 100)
	public static void beltMovesAtCreateSpeed(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "speed");
		Cow cow = cow(helper, 3, 4);
		cow.setPos(cow.getX() + 0.5, cow.getY(), cow.getZ());
		click(player, Tools.BELT, false);
		double[] z = new double[1];
		helper.runAfterDelay(5, () -> z[0] = cow.getZ());
		helper.runAfterDelay(15, () -> {
			double moved = cow.getZ() - z[0], expected = 10 * ForemanConfig.BELT_RPM.get() / 480.0;
			helper.assertTrue(Math.abs(moved - expected) < 0.5, "속도가 다릅니다: " + moved + " / " + expected);
			helper.assertTrue(Math.abs(cow.getX() - player.getX()) < 0.15, "가운데로 모이지 않습니다: " + (cow.getX() - player.getX()));
			helper.succeed();
		});
	}

	/** 두 휠은 반대로 돌고, 둘 다 윗면이 가운데(틈)를 향해 움직여야 합니다. */
	@GameTest(template = "empty", batch = "foreman12", timeoutTicks = 100)
	public static void wheelsRollInward(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "roll");
		player.setXRot(11.5f);
		click(player, Tools.WHEEL, false);
		var before = new java.util.HashMap<Integer, Quaternionf>();
		helper.runAfterDelay(12, () -> wheels(helper, player).forEach(w -> before.put(w.getId(), rotation(w))));
		helper.runAfterDelay(13, () -> {
			var wheels = wheels(helper, player);
			helper.assertTrue(wheels.size() == 2, "휠이 둘이 아닙니다: " + wheels.size());
			double centre = player.getX();
			for (var wheel : wheels) {
				Quaternionf turn = rotation(wheel).mul(before.get(wheel.getId()).conjugate());
				if (turn.w < 0)
					turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
				Vector3f top = new Vector3f(turn.x, turn.y, turn.z).cross(0, 1, 0); // 윗점의 속도
				double x = wheel.getX() + wheel.saveWithoutId(new CompoundTag()).getCompound("transformation")
					.getList("translation", 5).getFloat(0);
				helper.assertTrue(top.x * (centre - x) > 0, "윗면이 바깥으로 돕니다: " + top.x + " at " + (x - centre));
				helper.assertTrue(Math.abs(Math.abs(x - centre) - 1) < 0.05, "축 간격이 2칸이 아닙니다: " + (x - centre));
			}
			helper.succeed();
		});
	}

	private static java.util.List<? extends Display.ItemDisplay> wheels(GameTestHelper helper, ServerPlayer player) {
		return helper.getLevel().getEntities(EntityType.ITEM_DISPLAY,
			e -> e.distanceToSqr(player) < 100 && e.saveWithoutId(new CompoundTag()).getCompound("item")
				.getString("id").equals("create:crushing_wheel"));
	}

	private static Quaternionf rotation(Display.ItemDisplay display) {
		var list = display.saveWithoutId(new CompoundTag()).getCompound("transformation").getList("left_rotation", 5);
		return new Quaternionf(list.getFloat(0), list.getFloat(1), list.getFloat(2), list.getFloat(3));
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
