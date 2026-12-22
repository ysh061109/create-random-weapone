package com.ysh061109.driller.test;

import java.util.UUID;

import com.ysh061109.driller.DrillerMod;
import com.ysh061109.driller.Kit;
import com.ysh061109.driller.Registrations;
import com.ysh061109.driller.Skills;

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

	/** 바닥(y=1)을 돌로 깔고 그 위(y=2)에 선 가짜 플레이어. 'empty' 템플릿에는 바닥이 없습니다. */
	private static ServerPlayer worker(GameTestHelper helper, String name) {
		for (int x = 0; x < 14; x++)
			for (int z = 0; z < 24; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		var pos = helper.absolutePos(new BlockPos(2, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0); // 남쪽(+z)을 봅니다
		player.setXRot(0);
		player.getInventory().clearContent();
		return player;
	}

	private static void use(ServerPlayer player, net.minecraft.world.item.Item item, boolean sneak) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		player.setShiftKeyDown(sneak);
		player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
	}

	/** 드릴 찌르기는 앞의 소를 다치게 하고 뒤로 민다. */
	@GameTest(template = "empty", batch = "driller1", timeoutTicks = 80)
	public static void drillStabHurtsAndPushes(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "stab");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
		double z0 = cow.getZ();
		use(player, Registrations.DRILL.get(), false);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "소가 피해를 입지 않았습니다");
			helper.assertTrue(cow.getZ() > z0 + 0.2, "소가 뒤로 밀리지 않았습니다: " + (cow.getZ() - z0));
			helper.succeed();
		});
	}

	/** 톱날은 몸 둘레의 소를 벤다. */
	@GameTest(template = "empty", batch = "driller2", timeoutTicks = 80)
	public static void sawBladesCutNearby(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "saw");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 1));
		use(player, Registrations.SAW.get(), false);
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "소가 베이지 않았습니다");
			helper.succeed();
		});
	}

	/** 웅크리고 쓰면 불도저: 앞의 돌벽은 사라지고 바닥은 남는다. */
	@GameTest(template = "empty", batch = "driller3", timeoutTicks = 120)
	public static void bulldozerLevelsTheGroundAhead(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "doze");
		for (int y = 2; y <= 4; y++)
			for (int x = 1; x <= 3; x++)
				helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
		helper.setBlock(new BlockPos(2, 2, 9), Blocks.CHEST);
		use(player, Registrations.DRILL.get(), true);
		helper.runAfterDelay(70, () -> {
			for (int y = 2; y <= 4; y++)
				for (int x = 1; x <= 3; x++)
					helper.assertBlock(new BlockPos(x, y, 6), b -> b == Blocks.AIR, "벽이 남아 있습니다: " + x + "," + y);
			helper.assertBlock(new BlockPos(2, 1, 6), b -> b == Blocks.STONE, "바닥까지 부서졌습니다");
			helper.assertBlock(new BlockPos(2, 2, 9), b -> b == Blocks.CHEST, "상자가 부서졌습니다");
			helper.succeed();
		});
	}

	/** 웅크리지 않으면 블록을 부수지 않는다(찌르기일 뿐). */
	@GameTest(template = "empty", batch = "driller4", timeoutTicks = 100)
	public static void stabDoesNotBreakBlocks(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "nodig");
		helper.setBlock(new BlockPos(2, 2, 3), Blocks.STONE);
		use(player, Registrations.DRILL.get(), false);
		helper.runAfterDelay(40, () -> {
			helper.assertBlock(new BlockPos(2, 2, 3), b -> b == Blocks.STONE, "찌르기가 블록을 부쉈습니다");
			helper.succeed();
		});
	}

	/** 쓰고 나면 같은 공구는 대기시간에 들어간다. */
	@GameTest(template = "empty", batch = "driller5")
	public static void usingStartsTheCooldown(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "cool");
		use(player, Registrations.SAW.get(), false);
		helper.assertTrue(player.getCooldowns().isOnCooldown(Registrations.SAW.get()), "톱 대기시간이 시작되지 않았습니다");
		helper.assertTrue(Skills.active() > 0, "스킬이 시작되지 않았습니다");
		helper.succeed();
	}

	/** 드릴과 톱을 받는다. 이미 있으면 또 주지 않는다. */
	@GameTest(template = "empty", batch = "driller6")
	public static void kitGivesBothToolsOnce(GameTestHelper helper) {
		ServerPlayer player = worker(helper, "kit");
		Kit.give(player);
		Kit.give(player);
		int drills = 0, saws = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.is(Registrations.DRILL.get())) drills++;
			if (s.is(Registrations.SAW.get())) saws++;
		}
		helper.assertTrue(drills == 1 && saws == 1, "드릴 " + drills + "개, 톱 " + saws + "개");
		helper.succeed();
	}
}
