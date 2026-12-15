package com.ysh061109.turret.test;

import com.ysh061109.turret.Config;
import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.Turret;
import com.ysh061109.turret.TurretKind;
import com.ysh061109.turret.Turrets;
import com.ysh061109.turret.block.TurretBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Turret.ID)
@PrefixGameTestTemplate(false)
public class TurretTests {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition)
			helper.fail(message);
	}

	private static Player engineer(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		return player;
	}

	/** A stone floor under the whole test area, so mobs stand still instead of falling out of the world. */
	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 6; x++)
			for (int z = 0; z <= 7; z++)
				helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
	}

	private static int count(Player player, net.minecraft.world.item.Item item) {
		return player.getInventory().countItem(item);
	}

	@GameTest(template = "empty", batch = "turret")
	public static void placingUsesOneTurretFromTheInventory(GameTestHelper helper) {
		Player player = engineer(helper);
		player.getInventory().add(new ItemStack(Registrations.GATLING_TURRET.get(), 2));
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		check(helper, Turrets.place(player, level, pos, TurretKind.GATLING), "did not place");
		check(helper, level.getBlockState(pos).is(Registrations.GATLING_TURRET_BLOCK.get()), "no gatling turret was placed");
		check(helper, count(player, Registrations.GATLING_TURRET.get()) == 1, "turret item not used up: " + count(player, Registrations.GATLING_TURRET.get()));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "turret")
	public static void placingNeedsTheTurretItem(GameTestHelper helper) {
		Player player = engineer(helper);
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		check(helper, !Turrets.place(player, level, pos, TurretKind.MLRS), "placed without an item");
		check(helper, level.getBlockState(pos).isAir(), "a block appeared anyway");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "turret")
	public static void loadingTakesAmmoFromTheInventory(GameTestHelper helper) {
		Player player = engineer(helper);
		player.getInventory().add(new ItemStack(Registrations.GATLING_TURRET.get(), 1));
		player.getInventory().add(new ItemStack(Registrations.GATLING_ROUND.get(), 40));
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		check(helper, Turrets.place(player, level, pos, TurretKind.GATLING), "did not place");
		TurretBlockEntity turret = (TurretBlockEntity) level.getBlockEntity(pos);
		int moved = turret.loadFrom(player);
		check(helper, moved == Math.min(40, Math.min(Config.AMMO_PER_LOAD.get(), Config.MAX_AMMO.get())), "moved " + moved);
		check(helper, turret.ammo() == moved, "ammo " + turret.ammo());
		check(helper, count(player, Registrations.GATLING_ROUND.get()) == 40 - moved, "rounds left " + count(player, Registrations.GATLING_ROUND.get()));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "turret")
	public static void gatlingTurretShootsAHostileMob(GameTestHelper helper) {
		floor(helper);
		Player player = engineer(helper);
		player.getInventory().add(new ItemStack(Registrations.GATLING_TURRET.get(), 1));
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		check(helper, Turrets.place(player, level, pos, TurretKind.GATLING), "did not place");
		TurretBlockEntity turret = (TurretBlockEntity) level.getBlockEntity(pos);
		turret.addAmmo(5);
		var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 5));
		helper.runAfterDelay(60, () -> {
			check(helper, turret.ammo() < 5, "the gatling turret never fired at the zombie: ammo " + turret.ammo()
				+ " zombie alive " + zombie.isAlive() + " at " + zombie.position());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "turret")
	public static void mlrsRocketHurtsAMobInTheBlast(GameTestHelper helper) {
		floor(helper);
		Player player = engineer(helper);
		player.getInventory().add(new ItemStack(Registrations.MLRS_TURRET.get(), 1));
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		check(helper, Turrets.place(player, level, pos, TurretKind.MLRS), "did not place");
		TurretBlockEntity turret = (TurretBlockEntity) level.getBlockEntity(pos);
		turret.addAmmo(3);
		var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 5));
		helper.runAfterDelay(80, () -> {
			boolean hurt = !zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth();
			check(helper, hurt, "the MLRS never hit the zombie: ammo " + turret.ammo() + " zombie alive " + zombie.isAlive()
				+ " at " + zombie.position());
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "turret")
	public static void placedTurretsAreCappedPerPlayer(GameTestHelper helper) {
		Player player = engineer(helper);
		int cap = Config.MAX_TURRETS.get();
		player.getInventory().add(new ItemStack(Registrations.GATLING_TURRET.get(), cap + 1));
		ServerLevel level = helper.getLevel();
		BlockPos first = helper.absolutePos(new BlockPos(1, 2, 1));
		for (int i = 0; i <= cap; i++) {
			BlockPos pos = helper.absolutePos(new BlockPos(1 + i % 6, 2, 1 + i / 6));
			check(helper, Turrets.place(player, level, pos, TurretKind.GATLING), "did not place " + i);
		}
		check(helper, !level.getBlockState(first).is(Registrations.GATLING_TURRET_BLOCK.get()), "the oldest turret was not removed");
		int standing = 0;
		for (int i = 0; i <= cap; i++)
			if (level.getBlockState(helper.absolutePos(new BlockPos(1 + i % 6, 2, 1 + i / 6))).is(Registrations.GATLING_TURRET_BLOCK.get()))
				standing++;
		check(helper, standing == cap, "standing turrets " + standing + " != cap " + cap);
		helper.succeed();
	}
}
