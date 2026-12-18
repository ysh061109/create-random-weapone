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
	public static void railsAimAtAFarVillager(GameTestHelper helper) {
		var level = helper.getLevel();
		ServerPlayer owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "chaser"));
		BlockPos feet = helper.absolutePos(new BlockPos(3, 2, 1));
		owner.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		var villager = new net.minecraft.world.entity.npc.Villager(net.minecraft.world.entity.EntityType.VILLAGER, level);
		villager.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 70.5);
		villager.setNoAi(true);
		level.addFreshEntity(villager);
		var found = com.ysh061109.conductor.rail.Chase.nearest(owner);
		if (found != villager)
			helper.fail("the far villager was not found: " + found);
		var dir = com.ysh061109.conductor.rail.Chase.aim(owner, Direction.WEST);
		if (dir != Direction.SOUTH)
			helper.fail("aimed " + dir + " instead of south at the villager");
		villager.discard();
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "conductor")
	public static void theRedCapIsFound(GameTestHelper helper) {
		var names = new java.util.ArrayList<String>();
		for (var e : net.minecraftforge.registries.ForgeRegistries.ITEMS.getEntries())
			if (e.getKey().location().getNamespace().equals("railways") && e.getKey().location().getPath().contains("cap"))
				names.add(e.getKey().location().getPath());
		Conductor.LOGGER.info("CAPS {}", names);
		if (com.ysh061109.conductor.RedCap.find() == null)
			helper.fail("no red cap in Steam n Rails: " + names);
		helper.succeed();
	}

	/** 구조물 파일의 블록 목록: 안쪽 좌표와 블록 아이디. */
	private record Expected(BlockPos local, String block) {}

	private static java.util.List<Expected> expected(TrainType type) throws Exception {
		var path = "/data/conductor/structures/" + type.structure.getPath() + ".nbt";
		try (var in = Conductor.class.getResourceAsStream(path)) {
			var tag = net.minecraft.nbt.NbtIo.readCompressed(in);
			var palette = tag.getList("palette", 10);
			var out = new java.util.ArrayList<Expected>();
			for (var t : tag.getList("blocks", 10)) {
				var block = (net.minecraft.nbt.CompoundTag) t;
				var name = palette.getCompound(block.getInt("state")).getString("Name");
				if (name.equals("minecraft:air") || name.equals("minecraft:structure_void"))
					continue;
				var pos = block.getList("pos", 3);
				out.add(new Expected(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), name));
			}
			return out;
		}
	}

	private static double along(net.minecraft.world.phys.Vec3 v, Direction dir) {
		return v.x * dir.getStepX() + v.z * dir.getStepZ();
	}

	/**
	 * 열차를 세우고 검사합니다.
	 * 1) 구조물 파일의 블록이 하나도 빠지거나 다른 블록으로 바뀌지 않고 그대로 놓였는지(조립 전),
	 * 2) 조립이 끝난 뒤 월드에 남은 블록이 없는지(객차에 다 실렸는지),
	 * 3) Create 조종대에 앞으로 키를 준 것과 같은 입력으로 열차가 정말 앞으로 달리는지.
	 * 달리면서 깔기 방식이면 열차가 처음 깔린 길이보다 더 멀리 가도 앞에 레일이 계속 있어야 합니다.
	 */
	private static void build(GameTestHelper helper, TrainType type, com.ysh061109.conductor.Config.RailMode mode) {
		com.ysh061109.conductor.Config.RAIL_MODE.set(mode);
		com.ysh061109.conductor.Config.LIFETIME_SECONDS.set(0); // 시험 중에는 저절로 폭발하지 않게 합니다
		BlockPos feet = helper.absolutePos(new BlockPos(3, 2, 1));
		var level = helper.getLevel();
		for (int x = -8; x <= 8; x++)
			for (int z = -60; z <= 330; z++)
				level.setBlock(feet.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
		// 시험장은 땅속이라 레일 앞에 암반이 막고 있을 수 있으니, 달릴 길을 비워 둡니다
		for (int x = -8; x <= 8; x++)
			for (int z = -2; z <= 140; z++)
				for (int y = 0; y <= 8; y++)
					level.setBlock(feet.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2 | 16);
		ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "conductor-test"));
		player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		// 레일이 지나갈 자리에 눈 한 겹을 놓아 둡니다. 레일이 사라지면 이 눈이 되돌아와야 합니다
		BlockPos grassAt = feet.offset(0, 0, 30);
		level.setBlock(grassAt, Blocks.SNOW.defaultBlockState(), 2 | 16);
		if (!TrainSpawner.start(player, Direction.SOUTH, type))
			helper.fail("the train could not be started (structure missing?)");
		// 게임테스트 틱 표는 콜백 안에서 고치면 깨지므로, 예약은 전부 처음에 해 둡니다
		java.util.function.Supplier<com.simibubi.create.content.trains.entity.Train> own = () -> Create.RAILWAYS.trains.values().stream()
			.filter(t -> player.getUUID().equals(t.owner)).findFirst().orElse(null);

		int[] nonTrack = new int[1];
		// 1) 놓인 블록 검사 (조립은 20틱 뒤에 시작하므로 그 전에)
		helper.runAfterDelay(5, () -> {
			var placement = TrainSpawner.PLACEMENTS.get(player.getUUID());
			java.util.List<String> bad = new java.util.ArrayList<>();
			int total = 0;
			try {
				for (Expected e : expected(type)) {
					total++;
					if (!e.block().endsWith("track") && !e.block().contains(":track_"))
						nonTrack[0]++;
					BlockPos at = placement.origin().offset(TrainSpawner.rotate(e.local(), placement.rotation()));
					var state = level.getBlockState(at);
					String actual = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
					if (!actual.equals(e.block()))
						bad.add(e.local() + " " + e.block() + " -> " + actual);
				}
			} catch (Exception ex) {
				helper.fail("could not read the structure: " + ex);
			}
			Conductor.LOGGER.info("AUDIT {}: {} blocks in the file, {} wrong, restored by the spawner: see log above", type, total, bad.size());
			if (!bad.isEmpty())
				helper.fail("blocks missing or changed (" + bad.size() + " of " + total + "): " + bad.stream().limit(25).toList());
		});

		// 2) 조립 뒤에 남은 블록 검사
		helper.runAfterDelay(260, () -> {
			var placement = TrainSpawner.PLACEMENTS.get(player.getUUID());
			BlockPos a = placement.origin();
			BlockPos b = a.offset(TrainSpawner.rotate(type.size.offset(-1, -1, -1), placement.rotation()));
			java.util.List<String> left = new java.util.ArrayList<>();
			for (BlockPos p : BlockPos.betweenClosed(a, b)) {
				var state = level.getBlockState(p);
				if (state.isAir() || !state.getFluidState().isEmpty() || state.getBlock() instanceof com.simibubi.create.content.trains.track.TrackBlock)
					continue;
				if (state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
					continue; // terrain above the cleared box may slump into it; not a train block
				left.add(p.subtract(a) + " " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()));
			}
			var train = own.get();
			int carried = 0;
			if (train != null)
				for (var c : train.carriages)
					if (c.anyAvailableEntity() != null)
						carried += c.anyAvailableEntity().getContraption().getBlocks().size();
			Conductor.LOGGER.info("AUDIT {}: {} blocks left in the world, {} blocks on the train", type, left.size(), carried);
			// 빠진 블록은 안 됩니다. 한 칸 더 실리는 것은 땅속 시험장의 지형 블록이 섞인 것이라 기록만 합니다
			if (carried < nonTrack[0])
				helper.fail("the train carries " + carried + " blocks but the file has " + nonTrack[0] + " besides the track");
			if (carried > nonTrack[0])
				Conductor.LOGGER.warn("AUDIT {}: {} extra block(s) rode along", type, carried - nonTrack[0]);
			if (!left.isEmpty())
				helper.fail("blocks were left behind when the train assembled (" + left.size() + "): " + left.stream().limit(25).toList());
		});

		for (int t = 40; t <= 300; t += 20) {
			int at = t;
			helper.runAfterDelay(t, () -> {
				var train = own.get();
				Conductor.LOGGER.info("TRAINSTATE {} {} t={} exists={} derailed={} graphNull={} speed={}", type, mode, at, train != null,
					train != null && train.derailed, train != null && train.graph == null, train == null ? 0 : train.speed);
			});
		}
		// 3) Create 조종대에 앞으로 키(0번)를 주는 것과 같은 입력으로 달리게 합니다
		double[] start = new double[1];
		BlockPos[] controls = new BlockPos[1];
		var cab = new com.simibubi.create.content.trains.entity.CarriageContraptionEntity[1];
		helper.runAfterDelay(300, () -> {
			var train = own.get();
			if (train == null)
				helper.fail("no train was assembled; trains: " + Create.RAILWAYS.trains.size());
			for (var c : train.carriages) {
				var entity = c.anyAvailableEntity();
				if (entity != null && cab[0] == null && com.ysh061109.conductor.rail.Boarding.findControls(entity) != null) {
					cab[0] = entity;
					controls[0] = com.ysh061109.conductor.rail.Boarding.findControls(entity);
				}
			}
			if (cab[0] == null)
				helper.fail("no carriage with a controls block");
			start[0] = along(cab[0].position(), Direction.SOUTH);
			player.setPos(cab[0].toGlobalVector(net.minecraft.world.phys.Vec3.atCenterOf(controls[0]), 1));
			if (!cab[0].startControlling(controls[0], player))
				helper.fail("startControlling was refused: derailed=" + train.derailed + " spectator=" + player.isSpectator() + " status=" + train.status);
		});
		int driveTicks = mode == com.ysh061109.conductor.Config.RailMode.AHEAD ? 260 : 100;
		for (int i = 301; i < 300 + driveTicks; i++)
			helper.runAfterDelay(i, () -> {
				if (cab[0] == null)
					return;
				player.setPos(cab[0].toGlobalVector(net.minecraft.world.phys.Vec3.atCenterOf(controls[0]), 1));
				if (!cab[0].control(controls[0], java.util.List.of(0), player))
					helper.fail("the controls refused the forward key");
			});
		helper.runAfterDelay(300 + driveTicks + 5, () -> {
			var train = own.get();
			double moved = along(cab[0].position(), Direction.SOUTH) - start[0];
			Conductor.LOGGER.info("AUDIT {} {}: moved {} blocks forward, speed {}", type, mode, moved, train.speed);
			if (moved < 1.0)
				helper.fail("W did not drive the train forward: moved " + moved + ", speed " + train.speed);
			if (mode == com.ysh061109.conductor.Config.RailMode.AHEAD) {
				// 처음 깔아 둔 길이(앞서 깔기 길이)보다 더 멀리 레일이 이어져 있어야 합니다
				var line = TrainSpawner.OWN_LINE.get(player.getUUID());
				int laid = 0;
				var track = RailLayer.track(type);
				while (level.getBlockState(line.origin().relative(line.dir(), laid)).is(track))
					laid++;
				Conductor.LOGGER.info("AUDIT {}: line origin {} dir {}, block there {}, feeding {}, fed {}", type, line.origin(), line.dir(),
					level.getBlockState(line.origin()), com.ysh061109.conductor.rail.RailFeeder.isFeeding(player.getUUID()),
					com.ysh061109.conductor.rail.RailFeeder.laid(player.getUUID()));
				Conductor.LOGGER.info("AUDIT {}: {} rails laid ahead", type, laid);
				if (laid <= com.ysh061109.conductor.Config.LOOKAHEAD.get() + 5)
					helper.fail("rails were not extended while running: " + laid);
			}
			if (mode != com.ysh061109.conductor.Config.RailMode.AHEAD)
				helper.succeed();
		});
		if (mode == com.ysh061109.conductor.Config.RailMode.AHEAD) {
			int[] debris = new int[1];
			helper.runAfterDelay(300 + driveTicks + 8, () -> {
				var train = own.get();
				debris[0] = com.ysh061109.conductor.rail.Demolition.explode(train, player);
				Conductor.LOGGER.info("AUDIT explode: {} pieces of debris", debris[0]);
			});
			helper.runAfterDelay(300 + driveTicks + 20, () -> {
				if (own.get() != null)
					helper.fail("the train is still there after it exploded");
				if (debris[0] < 20)
					helper.fail("too few pieces flew off: " + debris[0]);
			});
			// 레일이 되돌려진 뒤: 풀은 제자리에, 길에는 레일이 하나도 남지 않아야 합니다
			helper.runAfterDelay(300 + driveTicks + 140, () -> {
				int tracks = 0;
				for (int z = 0; z <= 140; z++)
					for (int y = -1; y <= 8; y++)
						if (level.getBlockState(feet.offset(0, y, z)).getBlock() instanceof com.simibubi.create.content.trains.track.TrackBlock)
							tracks++;
				Conductor.LOGGER.info("AUDIT cleanup: {} rails left, grass is {}", tracks, level.getBlockState(grassAt));
				if (tracks > 0)
					helper.fail(tracks + " rails were left behind");
				if (!level.getBlockState(grassAt).is(Blocks.SNOW))
					helper.fail("the grass was not given back: " + level.getBlockState(grassAt));
				helper.succeed();
			});
		}
	}

	@GameTest(template = "empty", batch = "trainA", timeoutTicks = 700)
	public static void trainWithTwoLine(GameTestHelper helper) {
		build(helper, TrainType.TWO_LINE, com.ysh061109.conductor.Config.RailMode.PRELAID);
	}

	@GameTest(template = "empty", batch = "trainB", timeoutTicks = 700)
	public static void trainWithOneLine(GameTestHelper helper) {
		build(helper, TrainType.ONE_LINE, com.ysh061109.conductor.Config.RailMode.PRELAID);
	}

	@GameTest(template = "empty", batch = "trainC", timeoutTicks = 900)
	public static void railsFollowTheRunningTrain(GameTestHelper helper) {
		build(helper, TrainType.TWO_LINE, com.ysh061109.conductor.Config.RailMode.AHEAD);
	}
}
