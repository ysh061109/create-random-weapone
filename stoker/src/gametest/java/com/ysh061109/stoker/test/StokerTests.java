package com.ysh061109.stoker.test;

import java.util.UUID;

import com.ysh061109.stoker.Ghost;
import com.ysh061109.stoker.Kit;
import com.ysh061109.stoker.Pack;
import com.ysh061109.stoker.Registrations;
import com.ysh061109.stoker.Skill;
import com.ysh061109.stoker.Skills;
import com.ysh061109.stoker.StokerMod;
import com.ysh061109.stoker.Tools;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** 골렘은 튼튼해서 여러 발을 맞아도 살아 있으므로 피해를 확인하기 좋습니다. */
@GameTestHolder(StokerMod.ID)
@PrefixGameTestTemplate(false)
public class StokerTests {

	/** 바닥(y=1)을 돌로 깔고 그 위에 선 가짜 플레이어(남쪽을 봄). 'empty' 템플릿에는 바닥이 없습니다. */
	private static ServerPlayer stoker(GameTestHelper helper, String name) {
		Skills.stopAll(); // 앞 시험의 장치가 옆 시험의 대상을 때리지 않게
		Pack.removeAll();
		Skills.resetCooldowns();
		for (int x = 0; x < 9; x++)
			for (int z = 0; z < 20; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
		for (int x = 0; x < 9; x++) // 앞 시험이 남긴 블록을 치웁니다(질식 피해 방지)
			for (int y = 2; y < 10; y++)
				for (int z = 0; z < 20; z++)
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		var pos = helper.absolutePos(new BlockPos(3, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.yBodyRot = 0;
		player.setXRot(0);
		player.getInventory().clearContent();
		Kit.give(player);
		player.getInventory().selected = 0;
		player.setShiftKeyDown(false);
		return player;
	}

	/** 가짜 플레이어는 틱이 돌지 않으므로 등 장비를 대신 움직여 줍니다. */
	private static void wearFor(GameTestHelper helper, ServerPlayer player, int ticks) {
		for (int i = 1; i <= ticks; i++)
			helper.runAfterDelay(i, () -> Pack.update(player));
	}

	/** 실제 우클릭 이벤트를 거쳐 발동합니다. */
	private static void click(ServerPlayer player, String id, boolean sneak) {
		player.getInventory().selected = 0;
		var inventory = player.getInventory();
		if (!Tools.is(inventory.getItem(0), id)) { // 손에 든 칸과 맞바꿔 장비를 잃지 않게
			for (int i = 1; i < inventory.getContainerSize(); i++)
				if (Tools.is(inventory.getItem(i), id)) {
					var held = inventory.getItem(0);
					inventory.setItem(0, inventory.getItem(i));
					inventory.setItem(i, held);
					break;
				}
		}
		player.setShiftKeyDown(sneak);
		net.minecraftforge.common.ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	private static IronGolem golem(GameTestHelper helper, int x, int z) {
		return helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(x, 2, z));
	}

	@GameTest(template = "empty", batch = "stoker1", timeoutTicks = 100)
	public static void packRidesTheStoker(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "pack");
		wearFor(helper, player, 10);
		helper.runAfterDelay(12, () -> {
			helper.assertTrue(player.getPassengers().size() == 20, "등 장비 부품 수: " + player.getPassengers().size());
			player.getInventory().clearContent();
			Pack.update(player);
			helper.assertTrue(player.getPassengers().isEmpty(), "장비를 버려도 남아 있습니다: " + player.getPassengers().size());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker2", timeoutTicks = 100)
	public static void volleyHitsAndScorches(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "volley");
		IronGolem golem = golem(helper, 3, 9);
		player.setXRot(3);
		wearFor(helper, player, 30);
		helper.runAfterDelay(2, () -> click(player, Tools.BURNER, false));
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(golem.getHealth() <= golem.getMaxHealth() - 11, "화염구 세 발이 다 맞지 않았습니다: " + golem.getHealth());
			helper.assertTrue(golem.hasEffect(Registrations.SCORCHED.get()), "그을리지 않았습니다");
			helper.assertTrue(!golem.isOnFire(), "바닐라 불이 붙었습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker3", timeoutTicks = 100)
	public static void breathBurnsTheCone(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "breath");
		IronGolem near = golem(helper, 3, 5), far = golem(helper, 3, 15);
		player.setXRot(5);
		click(player, Tools.BURNER, true);
		wearFor(helper, player, 45);
		helper.runAfterDelay(45, () -> {
			helper.assertTrue(near.getHealth() < near.getMaxHealth() - 8, "화염 방사에 타지 않았습니다: " + near.getHealth());
			helper.assertTrue(far.getHealth() == far.getMaxHealth(), "사거리 밖이 탔습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker4", timeoutTicks = 140)
	public static void armGrabsLiftsAndThrows(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "throw");
		var cow = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(3, 2, 8));
		double floor = cow.getY(), z = cow.getZ();
		player.setXRot(2);
		click(player, Tools.ARM, false);
		double[] top = new double[1];
		for (int i = 1; i < 34; i++)
			helper.runAfterDelay(i, () -> top[0] = Math.max(top[0], cow.getY() - floor));
		helper.runAfterDelay(90, () -> {
			helper.assertTrue(top[0] > 2, "들어 올리지 못했습니다: " + top[0]);
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "던진 피해가 없습니다");
			helper.assertTrue(cow.getZ() > z + 2, "던져지지 않았습니다: " + (cow.getZ() - z));
			helper.assertTrue(Skills.active() == 0, "장치가 남았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker5")
	public static void throwNeedsATarget(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "nobody");
		player.setXRot(-60);
		click(player, Tools.ARM, false);
		helper.assertTrue(Skills.active() == 0, "대상 없이 팔이 나왔습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "stoker6", timeoutTicks = 260)
	public static void turretShootsOnItsOwn(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "turret");
		IronGolem golem = golem(helper, 6, 12);
		player.setXRot(20);
		click(player, Tools.ARM, true);
		player.setXRot(-60);
		helper.runAfterDelay(60, () -> helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "포탑이 쏘지 않았습니다"));
		helper.runAfterDelay(215, () -> {
			helper.assertTrue(Skills.active() == 0, "포탑이 사라지지 않았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker7", timeoutTicks = 100)
	public static void cakeMakesItSeethe(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "cake");
		wearFor(helper, player, 30);
		helper.runAfterDelay(2, () -> {
			click(player, Tools.CAKE, false);
			helper.assertTrue(!Pack.seething(player), "먹이기도 전에 초가열입니다");
		});
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(Pack.seething(player), "케이크를 넣어도 초가열이 되지 않습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker8", timeoutTicks = 100)
	public static void teammatesAreSpared(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "team");
		IronGolem golem = golem(helper, 3, 9);
		var board = helper.getLevel().getScoreboard();
		var team = board.addPlayerTeam("stoker_test");
		team.setAllowFriendlyFire(false);
		board.addPlayerToTeam(player.getScoreboardName(), team);
		board.addPlayerToTeam(golem.getScoreboardName(), team);
		player.setXRot(3);
		click(player, Tools.BURNER, false);
		helper.runAfterDelay(30, () -> {
			boolean spared = golem.getHealth() == golem.getMaxHealth();
			board.removePlayerTeam(team);
			helper.assertTrue(spared, "팀원이 맞았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker9")
	public static void needsAllTheGearAndHasCooldown(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "need");
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, Ghost.item(Tools.BURNER));
		helper.assertTrue(Tools.skillFor(player) == null, "렌치 없이 발동합니다");
		player.getInventory().setItem(5, Ghost.item(Tools.WRENCH));
		helper.assertTrue(Tools.skillFor(player) == null, "기계팔 없이 발동합니다");
		player.getInventory().setItem(6, Ghost.item(Tools.ARM));
		helper.assertTrue(Tools.skillFor(player) == Skill.VOLLEY, "화염구가 아닙니다");
		player.setShiftKeyDown(true);
		helper.assertTrue(Tools.skillFor(player) == Skill.BREATH, "웅크리면 화염 방사여야 합니다");
		player.setShiftKeyDown(false);
		helper.assertTrue(Skills.use(player, Skill.VOLLEY), "화염구가 나가지 않습니다");
		helper.assertTrue(!Skills.use(player, Skill.VOLLEY), "대기시간이 없습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "stoker10", timeoutTicks = 100)
	public static void leapLaunchesAndScorchesTheSpot(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "leap");
		IronGolem golem = golem(helper, 4, 2);
		click(player, Tools.CAKE, true);
		helper.assertTrue(player.getDeltaMovement().z > 1 && player.getDeltaMovement().y > 0.4, "튀어 나가지 않습니다: " + player.getDeltaMovement());
		helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "뛰어오른 자리에 불이 터지지 않았습니다");
		helper.assertTrue(!Pack.seething(player), "도약이 케이크를 먹였습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "stoker11", timeoutTicks = 100)
	public static void armCatchesArrowsAndThrowsThemBack(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "catch");
		IronGolem golem = golem(helper, 3, 10);
		Pack.update(player);
		var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), golem);
		arrow.setPos(player.getX(), player.getY() + 1, player.getZ() + 1);
		helper.getLevel().addFreshEntity(arrow);
		var source = helper.getLevel().damageSources().arrow(arrow, golem);
		helper.assertTrue(!net.minecraftforge.common.ForgeHooks.onPlayerAttack(player, source, 6), "화살을 막지 못했습니다");
		helper.assertTrue(net.minecraftforge.common.ForgeHooks.onPlayerAttack(player, source, 6), "재충전 없이 또 막았습니다");
		helper.runAfterDelay(1, () -> {
			helper.assertTrue(arrow.getOwner() == player && arrow.getDeltaMovement().z > 1, "되던지지 않았습니다: " + arrow.getDeltaMovement());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker12", timeoutTicks = 100)
	public static void turretCanBeBroken(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "owner");
		player.setXRot(20);
		click(player, Tools.ARM, true);
		ServerPlayer enemy = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes("enemy".getBytes()), "enemy"));
		enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(200);
		helper.runAfterDelay(20, () -> {
			var boxes = helper.getLevel().getEntities(EntityType.INTERACTION, e -> e.distanceToSqr(player) < 200);
			helper.assertTrue(boxes.size() == 1, "포탑 몸통: " + boxes.size());
			net.minecraftforge.common.ForgeHooks.onPlayerAttackTarget(enemy, boxes.get(0));
		});
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(Skills.active() == 0, "포탑이 부서지지 않았습니다");
			helper.assertTrue(helper.getLevel().getEntities(EntityType.INTERACTION, e -> e.distanceToSqr(player) < 200).isEmpty(), "몸통이 남았습니다");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "stoker13", timeoutTicks = 140)
	public static void throwingAScorchedTargetExplodesHarder(GameTestHelper helper) {
		ServerPlayer player = stoker(helper, "combo");
		var golem = golem(helper, 3, 8);
		golem.addEffect(new net.minecraft.world.effect.MobEffectInstance(Registrations.SCORCHED.get(), 40));
		player.setXRot(2);
		click(player, Tools.ARM, false);
		helper.runAfterDelay(90, () -> {
			// 그을림 피해(최대 4)를 빼고도 일반 던지기(8)보다 세게 맞아야 합니다
			float lost = golem.getMaxHealth() - golem.getHealth();
			helper.assertTrue(lost >= 14, "콤보 피해가 없습니다: " + lost);
			helper.succeed();
		});
	}
}
