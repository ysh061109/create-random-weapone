package com.ysh061109.steamblaster.test;

import java.util.List;

import com.ysh061109.steamblaster.Blast;
import com.ysh061109.steamblaster.Blaster;
import com.ysh061109.steamblaster.Config;
import com.ysh061109.steamblaster.Ghost;
import com.ysh061109.steamblaster.SteamBlaster;
import com.ysh061109.steamblaster.VirtualSolids;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SteamBlaster.ID)
@PrefixGameTestTemplate(false)
public class BlasterTests {

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition)
			helper.fail(message);
	}

	private static ItemStack item(String id) {
		return Ghost.item(id);
	}

	private static Player bomber(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, item("create:steam_engine"));
		player.getInventory().setItem(1, item("create:fluid_tank"));
		Blaster.resetCooldown(player);
		return player;
	}

	private static Cow cowNear(GameTestHelper helper, Player player, Vec3 at) {
		Cow cow = EntityType.COW.create(helper.getLevel());
		cow.setPos(at);
		cow.setNoAi(true);
		helper.getLevel().addFreshEntity(cow);
		return cow;
	}

	private static int displays(GameTestHelper helper, Player player) {
		return helper.getLevel()
			.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(player.blockPosition()).inflate(8), e -> !e.isRemoved()).size();
	}

	@GameTest(template = "empty", batch = "blaster1")
	public static void needsAnEngineAndATank(GameTestHelper helper) {
		Player player = bomber(helper);
		player.getInventory().setItem(1, ItemStack.EMPTY);
		check(helper, !Blaster.start(player), "started without a fluid tank");
		player.getInventory().setItem(1, item("create:fluid_tank"));
		player.setItemInHand(InteractionHand.MAIN_HAND, item("create:shaft"));
		check(helper, !Blaster.start(player), "started without an engine in hand");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster2")
	public static void startPlacesNothingInTheWorld(GameTestHelper helper) {
		Player player = bomber(helper);
		BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
		int before = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-8, -1, -8), centre.offset(8, 6, 8)))
			before += helper.getLevel().getBlockState(p).isAir() ? 0 : 1;
		check(helper, Blaster.start(player), "did not start");
		int after = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-8, -1, -8), centre.offset(8, 6, 8)))
			after += helper.getLevel().getBlockState(p).isAir() ? 0 : 1;
		check(helper, before == after, "blocks changed: " + before + " -> " + after);
		check(helper, displays(helper, player) == 3 + Blaster.SLOTS, "wrong number of ghosts " + displays(helper, player));
		check(helper, VirtualSolids.all().containsKey(player.getUUID()), "no solids published");
		Blaster.cancel(player);
		check(helper, displays(helper, player) == 0, "ghosts left behind");
		check(helper, !VirtualSolids.all().containsKey(player.getUUID()), "solids left behind");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster3")
	public static void clickingAMountBuildsAnEngine(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		Aim.slot(player, 2);
		Blaster.Run run = Blaster.run(player);
		check(helper, run.built[2] && run.builtCount() == 1, "slot 2 not built");
		check(helper, run.engineLevel() == 1, "level " + run.engineLevel());
		Blaster.cancel(player);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster4")
	public static void quickBuildsMakeACombo(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		Aim.slot(player, 0);
		Aim.slot(player, 1);
		Aim.slot(player, 2); // the third in a row counts double
		check(helper, Blaster.run(player).engineLevel() == 4, "level " + Blaster.run(player).engineLevel());
		Blaster.cancel(player);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster5", timeoutTicks = 100)
	public static void fullBoilerBlastsAndHurtsButChangesNoBlocks(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		Vec3 centre = Blaster.run(player).centre();
		Cow cow = cowNear(helper, player, centre.add(1, -1, 0));
		float health = cow.getHealth();
		BlockPos at = helper.absolutePos(new BlockPos(1, 1, 3));
		var state = helper.getLevel().getBlockState(at);
		for (int i = 0; i < Blaster.SLOTS; i++)
			Aim.slot(player, i);
		check(helper, Blaster.run(player) == null, "still running after all were built");
		check(helper, cow.getHealth() < health, "the cow was not hurt");
		check(helper, helper.getLevel().getBlockState(at) == state, "a block changed");
		check(helper, displays(helper, player) == 0, "ghosts left behind");
		check(helper, Blaster.cooldownTicks(player) > 0, "no cooldown");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster6")
	public static void moreLevelMeansMoreDamageAndRange(GameTestHelper helper) {
		check(helper, Blast.damage(10) > Blast.damage(2), "damage does not grow");
		check(helper, Blast.radius(10) > Blast.radius(2), "radius does not grow");
		check(helper, Blast.radius(10_000) <= Config.MAX_RADIUS.get(), "radius not capped");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster7", timeoutTicks = 400)
	public static void timeRunningOutBlastsWithWhatWasBuilt(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		helper.onEachTick(() -> Blaster.tick(player)); // mock players are not ticked by the game
		Cow cow = cowNear(helper, player, Blaster.run(player).centre().add(1, -1, 0));
		float health = cow.getHealth();
		Aim.slot(player, 0);
		Aim.slot(player, 5);
		helper.runAfterDelay(Config.TIME_SECONDS.get() * 20 + 10, () -> {
			check(helper, Blaster.run(player) == null, "still running");
			check(helper, cow.getHealth() < health, "the cow was not hurt");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "blaster8", timeoutTicks = 400)
	public static void buildingNothingFizzles(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		helper.onEachTick(() -> Blaster.tick(player)); // mock players are not ticked by the game
		Cow cow = cowNear(helper, player, Blaster.run(player).centre().add(1, -1, 0));
		float health = cow.getHealth();
		helper.runAfterDelay(Config.TIME_SECONDS.get() * 20 + 10, () -> {
			check(helper, Blaster.run(player) == null, "still running");
			check(helper, cow.getHealth() == health, "a dud hurt the cow");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "blaster9")
	public static void enoughHitsKnockAnEngineOff(GameTestHelper helper) {
		Player player = bomber(helper);
		Blaster.start(player);
		Aim.slot(player, 3);
		for (int i = 0; i < Config.HITS_TO_DISTURB.get(); i++)
			Blaster.hit(player);
		Blaster.Run run = Blaster.run(player);
		check(helper, run.builtCount() == 0, "the engine stayed");
		Blaster.cancel(player);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "blaster10")
	public static void solidsStopAndCarryPlayers(GameTestHelper helper) {
		Player owner = bomber(helper);
		Blaster.start(owner);
		Vec3 middle = Blaster.run(owner).centre();
		Player other = helper.makeMockSurvivalPlayer();
		// inside the side of the boiler: pushed out, not left inside
		other.setPos(middle.x, middle.y - 0.2, middle.z - 0.1);
		VirtualSolids.resolve(other);
		check(helper, VirtualSolids.all().values().stream().flatMap(List::stream)
			.noneMatch(box -> box.intersects(other.getBoundingBox().deflate(0.01))), "still inside a box");
		// standing on top of the boiler
		double top = middle.y + 1.05;
		other.setPos(middle.x, top - 0.3, middle.z);
		other.setDeltaMovement(0, -0.1, 0);
		VirtualSolids.resolve(other);
		check(helper, other.getY() >= top - 0.01 && other.onGround(), "did not land on top: " + other.getY());
		Blaster.cancel(owner);
		helper.succeed();
	}
}
