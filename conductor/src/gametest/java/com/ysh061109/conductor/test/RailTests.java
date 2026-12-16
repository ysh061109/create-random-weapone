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
import com.ysh061109.conductor.rail.TrainType;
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

	private static void build(GameTestHelper helper, TrainType type) {
		BlockPos feet = helper.absolutePos(new BlockPos(3, 2, 1));
		var level = helper.getLevel();
		for (int x = -8; x <= 8; x++)
			for (int z = -60; z <= 130; z++)
				level.setBlock(feet.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
		ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "conductor-test"));
		player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		if (!TrainSpawner.start(player, Direction.SOUTH, type))
			helper.fail("the train could not be started (structure missing?)");
		// 게임테스트 틱 표는 콜백 안에서 고치면 깨지므로, 예약은 전부 처음에 해 둡니다
		java.util.function.Supplier<com.simibubi.create.content.trains.entity.Train> own = () -> Create.RAILWAYS.trains.values().stream()
			.filter(t -> player.getUUID().equals(t.owner)).findFirst().orElse(null);
		// 운전: 탑승자가 있을 때 Driver가 하는 것과 같은 값을 매 틱 주고, 열차가 실제로 속도를 내는지 봅니다
		for (int i = 300; i < 400; i++)
			helper.runAfterDelay(i, () -> {
				var train = own.get();
				if (train != null) {
					train.targetSpeed = train.maxSpeed();
					train.manualTick = true;
				}
			});
		helper.runAfterDelay(420, () -> {
			var train = own.get();
			if (train == null)
				helper.fail("no train was assembled; trains: " + Create.RAILWAYS.trains.size());
			else if (Math.abs(train.speed) <= 0.01)
				helper.fail("the train did not move: speed=" + train.speed);
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "conductor", timeoutTicks = 700)
	public static void trainWithTwoLine(GameTestHelper helper) {
		build(helper, TrainType.TWO_LINE);
	}

	@GameTest(template = "empty", batch = "conductor", timeoutTicks = 700)
	public static void trainWithOneLine(GameTestHelper helper) {
		build(helper, TrainType.ONE_LINE);
	}
}
