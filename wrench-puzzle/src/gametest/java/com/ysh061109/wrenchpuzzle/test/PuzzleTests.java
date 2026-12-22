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
	public static void theMotorSetsItselfAndTheClockWaits(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.PIPES, Size.MEDIUM), "did not start");
		PipeSession session = (PipeSession) Puzzles.session(player);
		check(helper, session.waiting(), "should start in the motor's set-up");
		int left = session.ticksLeft;
		int[] before = session.pipes.turns.clone();
		Aim.click(player, 0, 0, false); // nothing can be turned while the motor sets its speed
		check(helper, Arrays.equals(before, session.pipes.turns), "a cell turned while waiting");
		for (int i = 0; i < 8; i++)
			Puzzles.tick(player);
		check(helper, session.waiting() && session.ticksLeft == left, "the clock ran while the motor was not set");
		for (int i = 0; i < 20; i++)
			Puzzles.tick(player);
		check(helper, !session.waiting(), "the motor did not set itself");
		for (int i = 0; i < 20; i++)
			Puzzles.tick(player);
		check(helper, session.ticksLeft < left, "the clock did not start");
		Puzzles.fail(player);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void streakAddsASmallBonus(GameTestHelper helper) {
		check(helper, Puzzles.streakBonus(1) == 0, "first win has a bonus");
		check(helper, Math.abs(Puzzles.streakBonus(2) - 0.04) < 1e-9, "second win bonus");
		check(helper, Math.abs(Puzzles.streakBonus(50) - 0.20) < 1e-9, "bonus not capped");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "effects")
	public static void everyPuzzleHasItsOwnAftermath(GameTestHelper helper) {
		Player owner = engineer(helper);
		Player target = helper.makeMockSurvivalPlayer();
		var forward = new net.minecraft.world.phys.Vec3(0, 0, 1);
		com.ysh061109.wrenchpuzzle.Aftermath.hit(owner, target, PuzzleType.PIPES, 0, forward);
		check(helper, target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "no stun");
		com.ysh061109.wrenchpuzzle.Aftermath.hit(owner, target, PuzzleType.DEMOLISH, 0, forward);
		check(helper, target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).getModifiers().size() == 1,
			"armor not broken");
		target = helper.makeMockSurvivalPlayer(); // the stun already holds the first one at zero speed
		double speed = target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		com.ysh061109.wrenchpuzzle.Aftermath.hit(owner, target, PuzzleType.SPEED, 128, forward);
		check(helper, target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < speed, "not slowed");
		double mine = owner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		com.ysh061109.wrenchpuzzle.Aftermath.missed(owner, PuzzleType.SPEED, 128);
		check(helper, owner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > mine, "no speed boost on a miss");
		double pipes = owner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		com.ysh061109.wrenchpuzzle.Aftermath.missed(owner, PuzzleType.PIPES, 0);
		check(helper, owner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == pipes, "a pipes miss changed speed");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "effects")
	public static void holdingTheClickClearsTheBoard(GameTestHelper helper) {
		Player player = engineer(helper);
		check(helper, Puzzles.start(player, PuzzleType.DEMOLISH, Size.SMALL), "did not start");
		DemolishSession session = (DemolishSession) Puzzles.session(player);
		for (int i = 0; i < Size.SMALL.machines; i++)
			Aim.click(player, 5, 5, true); // aimed at nothing: the nearest machine still goes
		check(helper, Puzzles.session(player) == null, "holding did not clear the board");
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
		check(helper, Puzzles.cooldownTicks(player) == 0, "there is still a cooldown");
		check(helper, Puzzles.start(player), "could not start again right away");
		Puzzles.fail(player);
		check(helper, Puzzles.charges(player) == 1, "the solve was not banked");
		check(helper, cow.getHealth() == cow.getMaxHealth(), "the cow took damage before release");
		check(helper, Puzzles.releaseBanked(player), "the banked attack did not release");
		check(helper, Puzzles.charges(player) == 0, "the charge was not consumed");
		int wait = 40;
		helper.runAfterDelay(wait, () -> {
			check(helper, cow.getHealth() <= cow.getMaxHealth() - 7, "cow health " + cow.getHealth());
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
		int wait = 40;
		helper.runAfterDelay(wait, () -> {
			check(helper, cow.getHealth() < cow.getMaxHealth(), "first release did not fire");
			check(helper, Puzzles.releaseBanked(player), "did not release the last charge");
			check(helper, Puzzles.charges(player) == 0, "a charge remained");
			check(helper, !Puzzles.releaseBanked(player), "released with nothing left");
			// the first hit knocks the cow out of the second shot's straight line, so this only checks that
			// the second charge launches at all, the same way demolishNeedsTheSneakingWrench does
			helper.runAfterDelay(1, () -> {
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
		helper.runAfterDelay(1, () -> {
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
		check(helper, Puzzles.cooldownTicks(player) == 0, "there is still a cooldown");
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

	private static void giveTools(Player player) {
		player.getInventory().setItem(3, item("create:mechanical_drill"));
		player.getInventory().setItem(4, item("create:mechanical_saw"));
	}

	@GameTest(template = "empty", batch = "tools")
	public static void drillThrustHurtsAndPushes(GameTestHelper helper) {
		Player player = engineer(helper);
		com.ysh061109.wrenchpuzzle.ToolSkills.resetCooldown(player);
		check(helper, !com.ysh061109.wrenchpuzzle.ToolSkills.use(player, com.ysh061109.wrenchpuzzle.net.MenuPacket.DRILL), "used without a drill");
		giveTools(player);
		var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 3));
		check(helper, com.ysh061109.wrenchpuzzle.ToolSkills.use(player, com.ysh061109.wrenchpuzzle.net.MenuPacket.DRILL), "did not start");
		check(helper, !com.ysh061109.wrenchpuzzle.ToolSkills.use(player, com.ysh061109.wrenchpuzzle.net.MenuPacket.SAW), "no cooldown between skills");
		helper.runAfterDelay(40, () -> {
			check(helper, cow.getHealth() < cow.getMaxHealth() || !cow.isAlive(), "the drill did not hurt the cow");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "tools2")
	public static void sawBladesCutNearby(GameTestHelper helper) {
		Player player = engineer(helper);
		com.ysh061109.wrenchpuzzle.ToolSkills.resetCooldown(player);
		giveTools(player);
		for (int x = 0; x < 6; x++)
			for (int z = 0; z < 8; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); // the empty template has no floor
		var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 1));
		check(helper, com.ysh061109.wrenchpuzzle.ToolSkills.use(player, com.ysh061109.wrenchpuzzle.net.MenuPacket.SAW), "did not start");
		helper.runAfterDelay(60, () -> {
			check(helper, cow.getHealth() < cow.getMaxHealth() || !cow.isAlive(), "the saw did not hurt the cow");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "tools3")
	public static void bulldozerLevelsTheGroundAhead(GameTestHelper helper) {
		Player player = engineer(helper);
		com.ysh061109.wrenchpuzzle.ToolSkills.resetCooldown(player);
		giveTools(player);
		BlockPos wall = new BlockPos(1, 2, 4), chest = new BlockPos(1, 2, 5), floor = new BlockPos(1, 1, 4);
		for (int x = 0; x < 6; x++)
			for (int z = 0; z < 8; z++)
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); // the empty template has no floor
		helper.setBlock(wall, Blocks.STONE);
		helper.setBlock(chest, Blocks.CHEST);
		check(helper, com.ysh061109.wrenchpuzzle.ToolSkills.use(player, com.ysh061109.wrenchpuzzle.net.MenuPacket.BULLDOZE), "did not start");
		helper.runAfterDelay(50, () -> {
			helper.assertBlockPresent(Blocks.AIR, wall);
			helper.assertBlockPresent(Blocks.CHEST, chest);
			check(helper, !helper.getBlockState(floor).isAir(), "the floor was dug up");
			helper.succeed();
		});
	}
}
