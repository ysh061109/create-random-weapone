package com.ysh061109.wrenchpuzzle.test;

import java.util.Arrays;

import com.ysh061109.wrenchpuzzle.Config;
import com.ysh061109.wrenchpuzzle.DemolishSession;
import com.ysh061109.wrenchpuzzle.Flight;
import com.ysh061109.wrenchpuzzle.PipeSession;
import com.ysh061109.wrenchpuzzle.Pipes;
import com.ysh061109.wrenchpuzzle.PuzzleType;
import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.Size;
import com.ysh061109.wrenchpuzzle.SpeedSession;
import com.ysh061109.wrenchpuzzle.WrenchPuzzle;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(WrenchPuzzle.ID)
@PrefixGameTestTemplate(false)
public class PuzzleTests {

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition)
			helper.fail(message);
	}

	private static Player engineer(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, item("create:wrench"));
		player.getInventory().setItem(1, item("create:gearbox"));
		player.getInventory().setItem(2, item("create:shaft"));
		Puzzles.resetCooldown(player);
		return player;
	}

	private static ItemStack item(String id) {
		return com.ysh061109.wrenchpuzzle.Ghost.item(id);
	}

	private static int displays(GameTestHelper helper, Player player) {
		return helper.getLevel()
			.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(player.blockPosition()).inflate(4)).size();
	}

	@GameTest(template = "empty")
	public static void needsAGearboxAndAShaft(GameTestHelper helper) {
		Player player = engineer(helper);
		player.getInventory().setItem(1, ItemStack.EMPTY);
		check(helper, !Puzzles.start(player), "started without a gearbox");
		player.getInventory().setItem(1, item("create:gearbox"));
		player.getInventory().setItem(2, ItemStack.EMPTY);
		check(helper, !Puzzles.start(player), "started without a shaft");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void everyPipePuzzleStartsOpenAndCanBeSolved(GameTestHelper helper) {
		RandomSource random = RandomSource.create(7);
		for (Size size : Size.values())
			for (int i = 0; i < 400; i++) {
				Pipes pipes = Pipes.generate(size.grid, random);
				check(helper, !pipes.solved(), "solved from the start");
				for (int cell : pipes.path)
					pipes.turns[cell] = pipes.solution[cell];
				check(helper, pipes.solved(), "no solution: " + pipes.path + " " + Arrays.toString(pipes.turns));
				pipes.disturb(random);
				check(helper, !pipes.solved(), "a disturbance solved it");
			}
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "motor")
	public static void theMotorComesFirstAndTheClockWaits(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.PIPES, Size.MEDIUM), "did not start");
		PipeSession session = (PipeSession) Puzzles.session(player);
		check(helper, session.waiting() && session.target() == 64, "should wait for 64 RPM, got " + session.target());
		int left = session.ticksLeft;
		for (int i = 0; i < 20; i++)
			Puzzles.tick(player);
		check(helper, session.ticksLeft == left, "the clock ran while the motor was not set");
		int[] before = session.pipes.turns.clone();
		Aim.click(player, 0, 0, false); // the middle of the grid is not the motor
		check(helper, Arrays.equals(before, session.pipes.turns) && !session.grabbed(), "a cell turned or grabbed");
		double u = (-1 - (session.pipes.size - 1) / 2.0) * session.cell;
		double v = ((session.pipes.size - 1) / 2.0 - session.pipes.startRow) * session.cell;
		Aim.click(player, u, v, false);
		check(helper, session.grabbed(), "the motor was not grabbed");
		Puzzles.release(player, 63); // off by one: exact is the default
		check(helper, session.waiting() && !session.grabbed() && Puzzles.session(player) != null, "wrong speed accepted");
		Aim.click(player, u, v, false); // the right speed in the wrong direction is wrong too
		Puzzles.release(player, 64, 1 - session.direction());
		check(helper, session.waiting() && !session.grabbed(), "wrong direction accepted");
		Aim.click(player, u, v, false); // and again: failing costs nothing
		Puzzles.release(player, 64);
		check(helper, !session.waiting(), "the right speed did not start the puzzle");
		Aim.click(player, u, v, false); // once set, the motor cannot be set again
		check(helper, !session.grabbed(), "the motor was grabbed twice");
		for (int i = 0; i < 20; i++)
			Puzzles.tick(player);
		check(helper, session.ticksLeft < left, "the clock did not start");
		Puzzles.fail(player);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "attack")
	public static void solvedPipesFlyIntoTheEnemy(GameTestHelper helper) {
		for (int z = 0; z < 8; z++)
			helper.setBlock(new BlockPos(1, 1, z), Blocks.STONE);
		var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 6));
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.PIPES, Size.SMALL), "did not start");
		check(helper, displays(helper, player) >= 11, "virtual parts: " + displays(helper, player));
		PipeSession session = (PipeSession) Puzzles.session(player);
		for (int cell : session.pipes.path)
			for (int i = 0; i < 4 && Puzzles.session(player) != null
				&& session.pipes.turns[cell] != session.pipes.solution[cell]; i++) {
				int before = session.pipes.turns[cell];
				Aim.cell(player, cell);
				check(helper, session.pipes.turns[cell] == (before + 1) % 4, "the click missed cell " + cell);
			}
		check(helper, Puzzles.session(player) == null, "not solved");
		check(helper, Puzzles.cooldownTicks(player) > 0, "no cooldown");
		check(helper, !Puzzles.start(player), "started during the cooldown");
		check(helper, Puzzles.charges(player) == 1, "the solve was not banked");
		check(helper, cow.getHealth() == cow.getMaxHealth(), "the cow took damage before release");
		check(helper, Puzzles.releaseBanked(player), "the banked attack did not release");
		check(helper, Puzzles.charges(player) == 0, "the charge was not consumed");
		int wait = Config.RELEASE_DELAY_TICKS.get() + 10;
		helper.runAfterDelay(wait, () -> {
			check(helper, cow.getHealth() <= cow.getMaxHealth() - 7, "cow health " + cow.getHealth());
			check(helper, Flight.inFlight() == 0, "still flying");
			check(helper, displays(helper, player) == 0, "parts left behind");
			helper.succeed();
		});
	}

	/**
	 * Does not touch the config (several gametests change it, and racing writes have corrupted the shared config
	 * file before); it only exercises the FIFO queue and the release delay with the default (unlimited) cap.
	 */
	@GameTest(template = "empty", batch = "attack")
	public static void bankedChargesStackUpAndReleaseOneAtATime(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, !Puzzles.releaseBanked(player), "released with nothing banked");
		for (int i = 0; i < 2; i++) {
			check(helper, Puzzles.start(player, PuzzleType.DEMOLISH, Size.SMALL), "did not start " + i);
			DemolishSession session = (DemolishSession) Puzzles.session(player);
			for (var machine : session.machines)
				Aim.click(player, machine.u, machine.v, true);
			check(helper, Puzzles.session(player) == null, "not solved " + i);
			Puzzles.resetCooldown(player);
		}
		check(helper, Puzzles.charges(player) == 2, "both solves were not banked: " + Puzzles.charges(player));
		var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 6));
		check(helper, Puzzles.releaseBanked(player), "did not begin a release");
		check(helper, Puzzles.charges(player) == 1, "charge not popped on release");
		int wait = Config.RELEASE_DELAY_TICKS.get() + 10;
		helper.runAfterDelay(wait, () -> {
			check(helper, cow.getHealth() < cow.getMaxHealth(), "first release did not fire");
			check(helper, Puzzles.releaseBanked(player), "did not release the last charge");
			check(helper, Puzzles.charges(player) == 0, "a charge remained");
			check(helper, !Puzzles.releaseBanked(player), "released with nothing left");
			// the first hit knocks the cow out of the second shot's straight line, so this only checks that
			// the second charge launches at all, the same way demolishNeedsTheSneakingWrench does
			helper.runAfterDelay(Config.RELEASE_DELAY_TICKS.get() + 1, () -> {
				check(helper, Flight.inFlight() > 0, "second release did not launch");
				helper.succeed();
			});
		});
	}

	@GameTest(template = "empty", batch = "attack")
	public static void demolishNeedsTheSneakingWrench(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.DEMOLISH, Size.MEDIUM), "did not start");
		DemolishSession session = (DemolishSession) Puzzles.session(player);
		check(helper, session.machines.size() == 7, "machines " + session.machines.size());
		var first = session.machines.get(0);
		Aim.click(player, first.u, first.v, false);
		check(helper, first.standing(), "broke without sneaking");
		Aim.click(player, first.u, first.v, true);
		check(helper, !first.standing(), "still standing");
		session.disturb(player.getRandom());
		check(helper, first.standing(), "did not come back");
		for (var machine : session.machines)
			Aim.click(player, machine.u, machine.v, true);
		check(helper, Puzzles.session(player) == null, "not solved");
		check(helper, Puzzles.charges(player) == 1, "not banked");
		check(helper, Puzzles.releaseBanked(player), "did not release");
		// checked right as it launches, not long after: with no target it flies until it hits the test's own
		// boundary and is gone again within a couple of ticks, so a later check could easily miss the window
		helper.runAfterDelay(Config.RELEASE_DELAY_TICKS.get() + 1, () -> {
			check(helper, Flight.inFlight() > 0, "not launched");
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void speedNeedsTheRightRpm(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.SPEED, Size.SMALL), "did not start");
		SpeedSession session = (SpeedSession) Puzzles.session(player);
		Aim.click(player, 0, 0, false);
		check(helper, session.grabbed(), "not grabbed");
		int wrong = session.target() > 128 ? 40 : 230;
		Puzzles.release(player, wrong);
		check(helper, Puzzles.session(player) != null && session.round() == 0, "solved off target");
		check(helper, !session.grabbed(), "still grabbed after letting go");
		Aim.click(player, 0, 0, false);
		Puzzles.release(player, -1); // backing out is free
		check(helper, session.round() == 0 && !session.grabbed(), "backing out counted");
		Aim.click(player, 0, 0, false);
		Puzzles.release(player, session.target() + Size.SMALL.tolerance());
		check(helper, Puzzles.session(player) == null, "not solved on target");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void pickFollowsTheSettings(GameTestHelper helper) {
		// the pure pick with explicit settings: no shared config is written, so this cannot race or leak state
		var random = helper.getLevel().getRandom();
		var SPEED_MODE = com.ysh061109.wrenchpuzzle.Config.Mode.SPEED;
		var RANDOM_MODE = com.ysh061109.wrenchpuzzle.Config.Mode.RANDOM;
		for (int i = 0; i < 20; i++)
			check(helper, Puzzles.pick(random, SPEED_MODE, 1, 1, 1) == PuzzleType.SPEED, "fixed mode gave another puzzle");
		for (int i = 0; i < 20; i++)
			check(helper, Puzzles.pick(random, RANDOM_MODE, 0, 0, 5) == PuzzleType.SPEED, "weights ignored");
		boolean pipes = false;
		for (int i = 0; i < 200; i++)
			pipes |= Puzzles.pick(random, RANDOM_MODE, 5, 0, 5) == PuzzleType.PIPES;
		check(helper, pipes, "a weighted puzzle never came up");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void threeHitsFromAnotherPlayerShakeIt(GameTestHelper helper) {
		Player player = engineer(helper);
		Player other = helper.makeMockSurvivalPlayer();
		check(helper, Puzzles.start(player, PuzzleType.PIPES, Size.LARGE), "did not start");
		PipeSession session = (PipeSession) Puzzles.session(player);
		int[] before = session.pipes.turns.clone();
		for (int hit = 1; hit <= 3; hit++) {
			player.invulnerableTime = 0;
			player.hurt(helper.getLevel().damageSources().playerAttack(other), 1f);
			check(helper, session.disturbed == (hit == 3 ? 1 : 0), "after hit " + hit + ": " + session.disturbed);
		}
		check(helper, !Arrays.equals(before, session.pipes.turns), "no piece turned");
		Puzzles.fail(player);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void winsRaiseTheSizeButNotPastLarge(GameTestHelper helper) {
		com.ysh061109.wrenchpuzzle.Config.DIFFICULTY_RAMP.set(true); // off by default: a chosen size stays
		try {
			rampChecks(helper);
		} finally {
			com.ysh061109.wrenchpuzzle.Config.DIFFICULTY_RAMP.set(false);
		}
		check(helper, Puzzles.ramp(Size.SMALL, 4) == Size.SMALL, "the size changed with the ramp off");
		helper.succeed();
	}

	private static void rampChecks(GameTestHelper helper) {
		check(helper, Puzzles.ramp(Size.SMALL, 0) == Size.SMALL, "no wins, no change");
		check(helper, Puzzles.ramp(Size.SMALL, 1) == Size.SMALL, "one win, no change");
		check(helper, Puzzles.ramp(Size.SMALL, 2) == Size.MEDIUM, "two wins");
		check(helper, Puzzles.ramp(Size.SMALL, 4) == Size.LARGE, "four wins");
		check(helper, Puzzles.ramp(Size.MEDIUM, 9) == Size.LARGE, "capped");
		check(helper, Puzzles.ramp(Size.LARGE, 4) == Size.LARGE, "large stays large");
	}

	@GameTest(template = "empty")
	public static void runningOutOfTimeFails(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.DEMOLISH, Size.SMALL), "did not start");
		for (int i = 0; i < Size.SMALL.demolishSeconds * 20; i++)
			Puzzles.tick(player);
		check(helper, Puzzles.session(player) == null, "still running");
		check(helper, displays(helper, player) == 0, "parts left behind");
		check(helper, Puzzles.cooldownTicks(player) > 0, "no cooldown");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "solids")
	public static void partsAreSolidButOnlyVirtual(GameTestHelper helper) {
		for (PuzzleType type : PuzzleType.values()) {
			Player player = engineer(helper);
			Puzzles.resetCooldown(player);
			check(helper, Puzzles.start(player, type, Size.MEDIUM), "did not start " + type);
			var boxes = com.ysh061109.wrenchpuzzle.VirtualSolids.all().get(player.getUUID());
			check(helper, boxes != null && !boxes.isEmpty(), "no solids for " + type);
			// somebody standing inside a part is pushed out of it
			Player other = helper.makeMockSurvivalPlayer();
			var box = boxes.get(0);
			other.setPos(box.getCenter().x, box.minY - 0.1, box.getCenter().z);
			com.ysh061109.wrenchpuzzle.VirtualSolids.resolve(other);
			check(helper, boxes.stream().noneMatch(b -> b.intersects(other.getBoundingBox().deflate(0.01))),
				"still inside a part of " + type);
			Puzzles.fail(player);
			check(helper, !com.ysh061109.wrenchpuzzle.VirtualSolids.all().containsKey(player.getUUID()),
				"solids left after " + type);
		}
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "solids")
	public static void partsStopArrowsAndPushMobs(GameTestHelper helper) {
		Player player = engineer(helper);
		Puzzles.resetCooldown(player);
		check(helper, Puzzles.start(player, PuzzleType.values()[0], Size.MEDIUM), "did not start");
		var boxes = com.ysh061109.wrenchpuzzle.VirtualSolids.all().get(player.getUUID());
		check(helper, boxes != null && !boxes.isEmpty(), "no solids");
		var box = boxes.get(0);
		var level = helper.getLevel();
		double cy = box.getCenter().y;
		// a fast arrow that went right through the box in one tick
		var arrow = new net.minecraft.world.entity.projectile.Arrow(net.minecraft.world.entity.EntityType.ARROW, level);
		arrow.setPos(box.maxX + 3, cy, box.getCenter().z);
		arrow.xo = box.minX - 3;
		arrow.yo = cy;
		arrow.zo = box.getCenter().z;
		level.addFreshEntity(arrow);
		// a pig standing inside
		var pig = new net.minecraft.world.entity.animal.Pig(net.minecraft.world.entity.EntityType.PIG, level);
		pig.setPos(box.getCenter().x, box.minY, box.getCenter().z);
		level.addFreshEntity(pig);
		int blocked = com.ysh061109.wrenchpuzzle.VirtualSolids.blockEntities(level.getServer());
		check(helper, arrow.isRemoved(), "the arrow flew through a part");
		check(helper, !box.intersects(pig.getBoundingBox().deflate(0.01)) || pig.getY() >= box.maxY - 0.01, "the pig is still inside a part");
		com.ysh061109.wrenchpuzzle.Puzzles.fail(player);
		helper.succeed();
	}
}
