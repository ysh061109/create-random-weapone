package com.ysh061109.conductor.test;

import com.ysh061109.conductor.Conductor;
import com.ysh061109.conductor.Registrations;
import com.ysh061109.conductor.rail.RailLayer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.Create;
import com.ysh061109.conductor.rail.TrainSpawner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.common.util.FakePlayerFactory;
import java.util.UUID;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Conductor.ID)
@PrefixGameTestTemplate(false)
public class RailTests {
	/** 돌로 된 바닥을 깔아 레일이 받침 위에 놓이게 합니다. */
	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 12; x++)
			for (int z = 0; z <= 3; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
	}

	@GameTest(template = "empty", batch = "conductor")
	public static void layingRunsUpToAGap(GameTestHelper helper) {
		floor(helper);
		helper.setBlock(new BlockPos(4, 1, 1), Blocks.AIR); // 구멍: 여기서 레일이 멈춰야 합니다
		var tiles = RailLayer.plan(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), Direction.EAST, 8);
		if (tiles.size() != 3)
			helper.fail("expected 3 tiles before the gap, got " + tiles.size());
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "conductor")
	public static void layingRunsTheFullLengthOnSolidGround(GameTestHelper helper) {
		floor(helper);
		var tiles = RailLayer.plan(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), Direction.EAST, 8);
		if (tiles.size() != 8)
			helper.fail("expected 8 tiles on solid ground, got " + tiles.size());
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "conductor")
	public static void theHatIsAHelmet(GameTestHelper helper) {
		if (((ArmorItem) Registrations.CONDUCTOR_HAT.get()).getType() != ArmorItem.Type.HELMET)
			helper.fail("the conductor hat is not a helmet");
		helper.succeed();
	}

	private static void build(GameTestHelper helper, boolean cabAhead) {
		BlockPos feet = helper.absolutePos(new BlockPos(3, 2, 1)).offset(cabAhead ? 0 : 40, 0, 0);
		var level = helper.getLevel();
		for (int x = -8; x <= 8; x++)
			for (int z = -10; z <= 130; z++)
				level.setBlock(feet.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
		ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "conductor-test"));
		player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		if (!TrainSpawner.start(player, Direction.SOUTH, cabAhead))
			helper.fail("the train could not be started (structure missing?)");
		helper.runAfterDelay(300, () -> {
			boolean found = Create.RAILWAYS.trains.values().stream().anyMatch(t -> player.getUUID().equals(t.owner));
			if (!found)
				helper.fail("no train was assembled; trains: " + Create.RAILWAYS.trains.size() + " diag: " + TrainSpawner.DIAG.get(player.getUUID()));
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "conductor", timeoutTicks = 500)
	public static void trainWithTheCabAhead(GameTestHelper helper) {
		build(helper, true);
	}

	@GameTest(template = "empty", batch = "conductor", timeoutTicks = 500)
	public static void trainWithTheCabBehind(GameTestHelper helper) {
		build(helper, false);
	}
}
