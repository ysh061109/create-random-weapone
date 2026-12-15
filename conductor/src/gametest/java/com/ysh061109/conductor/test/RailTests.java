package com.ysh061109.conductor.test;

import com.ysh061109.conductor.Conductor;
import com.ysh061109.conductor.Registrations;
import com.ysh061109.conductor.rail.RailLayer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ArmorItem;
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
}
