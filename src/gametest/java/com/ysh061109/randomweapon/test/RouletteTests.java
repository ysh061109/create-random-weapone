package com.ysh061109.randomweapon.test;

import java.util.List;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import com.ysh061109.randomweapon.AmmoDrops;
import com.ysh061109.randomweapon.EnchantRoll;
import com.ysh061109.randomweapon.Magazine;
import com.ysh061109.randomweapon.RandomWeapon;
import com.ysh061109.randomweapon.Roulette;


import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(RandomWeapon.ID)
@PrefixGameTestTemplate(false)
public class RouletteTests {

	private static ItemStack cannon() {
		return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("create", "potato_cannon")));
	}

	private static Player playerWithCannon(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setItemInHand(InteractionHand.MAIN_HAND, cannon());
		return player;
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition)
			helper.fail(message);
	}

	@GameTest(template = "empty")
	public static void poolContainsAllCannonAmmo(GameTestHelper helper) {
		List<String> pool = Roulette.pool(playerWithCannon(helper)).stream().map(ResourceLocation::toString).toList();
		System.out.println("AMMOPOOL " + pool.size() + " " + pool);
		for (String id : List.of("minecraft:enchanted_golden_apple", "create:chocolate_glazed_berries",
			"farmersdelight:cabbage", "farmersdelight:tomato", "minecraft:melon", "minecraft:pumpkin",
			"minecraft:pumpkin_pie", "minecraft:salmon", "minecraft:suspicious_stew", "create:blaze_cake"))
			check(helper, pool.contains(id), id + " missing from " + pool);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void nextRollReplacesTheLoadedGoldenApple(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		for (String id : List.of("golden_apple", "enchanted_golden_apple", "carrot")) {
			Roulette.apply(player, new Roulette.Result(new ResourceLocation(id)));
			ItemStack loaded = player.getProjectile(player.getMainHandItem());
			check(helper, BuiltInRegistries.ITEM.getKey(loaded.getItem()).getPath().equals(id), "loaded " + loaded);
		}
		// loaded into the cannon only: no apple ever lands in the inventory
		check(helper, player.getInventory().countItem(Items.GOLDEN_APPLE) == 0
			&& player.getInventory().countItem(Items.ENCHANTED_GOLDEN_APPLE) == 0, "apple handed out");
		helper.succeed();
	}

	private static void fire(GameTestHelper helper, Player player) {
		ItemStack cannon = player.getMainHandItem();
		player.getCooldowns().removeCooldown(cannon.getItem());
		cannon.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
	}

	@GameTest(template = "empty")
	public static void magazineHoldsThirtyShotsAndRefillsOnANewRoll(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		player.setXRot(-60);
		Roulette.Result roll = new Roulette.Result(new ResourceLocation("sweet_berries")); // splits into several
		Roulette.apply(player, roll);
		ItemStack cannon = player.getMainHandItem();
		check(helper, Magazine.shots(cannon) == 30, "loaded " + Magazine.shots(cannon));
		helper.runAfterDelay(1, () -> {
			fire(helper, player);
			check(helper, Magazine.shots(cannon) == 29, "one pull should cost one shot: " + Magazine.shots(cannon));
			Roulette.apply(player, roll);
			check(helper, Magazine.shots(cannon) == 29, "the same roll refilled");
			cannon.getTag().putInt(Magazine.SHOTS_KEY, 0);
			check(helper, player.getProjectile(cannon).isEmpty(), "empty magazine still supplies ammo");
			Roulette.apply(player, new Roulette.Result(new ResourceLocation("sweet_berries")));
			check(helper, Magazine.shots(player.getMainHandItem()) == 30, "no refill on a new roll");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", batch = "magnet")
	public static void magnetBringsBackRecoveredAmmo(GameTestHelper helper) {
		for (int x = 0; x < 3; x++)
			for (int z = 0; z < 3; z++)
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
		Player player = playerWithCannon(helper);
		player.setXRot(90);
		ItemStack cannon = player.getMainHandItem();
		cannon.enchant(com.simibubi.create.AllEnchantments.POTATO_RECOVERY.get(), 100); // always recovers
		Roulette.apply(player, new Roulette.Result(new ResourceLocation("golden_apple")));
		fire(helper, player);
		BlockPos away = helper.absolutePos(new BlockPos(1, 2, 1));
		helper.runAfterDelay(10, () -> {
			player.setPos(away.getX() + 0.5, away.getY() + 4, away.getZ() + 0.5);
			var found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(away).inflate(8),
				e -> e.getPersistentData().hasUUID(AmmoDrops.OWNER) && e.getItem().is(Items.GOLDEN_APPLE));
			check(helper, found.size() == 1, "dropped ammo: " + found.size());
			ItemEntity item = found.get(0);
			double before = item.distanceTo(player);
			for (int i = 0; i < 3; i++)
				AmmoDrops.pull(player);
			check(helper, item.distanceTo(player) < 1 && before > 3, "not pulled: " + before + " -> " + item.distanceTo(player));
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void chipEnchantsUntilEverythingIsMaxed(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		ItemStack cannon = player.getMainHandItem();
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(com.ysh061109.randomweapon.Items.ENCHANT_CHIP.get(), 16));
		for (int i = 0; i < 40 && !EnchantRoll.available(cannon).isEmpty(); i++) {
			ItemStack chips = player.getOffhandItem();
			if (chips.isEmpty())
				player.setItemInHand(InteractionHand.OFF_HAND, chips = new ItemStack(com.ysh061109.randomweapon.Items.ENCHANT_CHIP.get(), 16));
			int before = chips.getCount();
			chips.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
			check(helper, chips.getCount() == before - 1, "chip not used up");
		}
		for (EnchantRoll.Option option : EnchantRoll.ALL)
			check(helper, cannon.getEnchantmentLevel(option.get()) == option.get().getMaxLevel(),
				option.enchantment() + " not maxed");
		ItemStack spare = new ItemStack(com.ysh061109.randomweapon.Items.ENCHANT_CHIP.get(), 3);
		player.setItemInHand(InteractionHand.OFF_HAND, spare);
		spare.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
		check(helper, spare.getCount() == 3, "chip wasted on a maxed cannon");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void chipReachesTheCannonInsideAWrench(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		Roulette.apply(player, new Roulette.Result(Roulette.WRENCH_ID));
		ItemStack chip = new ItemStack(com.ysh061109.randomweapon.Items.ENCHANT_CHIP.get());
		player.setItemInHand(InteractionHand.OFF_HAND, chip);
		chip.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
		Roulette.apply(player, new Roulette.Result(new ResourceLocation("carrot")));
		check(helper, !player.getMainHandItem().getEnchantmentTags().isEmpty(), "enchantment lost");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void multishotFiresThree(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		player.setXRot(-60); // into the open sky: the neighbouring tests must not be in the way
		ItemStack cannon = player.getMainHandItem();
		cannon.enchant(Enchantments.MULTISHOT, 1);
		Roulette.apply(player, new Roulette.Result(new ResourceLocation("carrot")));
		cannon.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		AABB around = new AABB(player.blockPosition()).inflate(40);
		System.out.println("MULTISHOT at spawn " + helper.getLevel()
			.getEntitiesOfClass(PotatoProjectileEntity.class, around, p -> p.getOwner() == player).size());
		helper.runAfterDelay(1, () -> { // before they can hit anything
			var shots = helper.getLevel()
				.getEntitiesOfClass(PotatoProjectileEntity.class, around, p -> p.getOwner() == player);
			shots.forEach(p -> System.out.println("MULTISHOT " + p.position() + " " + p.getDeltaMovement()));
			check(helper, shots.size() == 3, "projectiles: " + shots.size());
			check(helper, shots.stream().map(p -> Math.round(p.getDeltaMovement().x * 100)).distinct().count() == 3,
				"projectiles do not spread");
			helper.succeed();
		});
	}

	/** Fires a melon block straight down onto stone and reports whether a melon appeared. */
	private static void melonShot(GameTestHelper helper, boolean free) {
		for (int x = 0; x < 3; x++)
			for (int z = 0; z < 3; z++)
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
		Player player = playerWithCannon(helper);
		player.setXRot(90);
		if (free)
			Roulette.apply(player, new Roulette.Result(new ResourceLocation("melon")));
		else
			player.getInventory().setItem(1, new ItemStack(Items.MELON, 4));
		player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.runAfterDelay(30, () -> {
			boolean placed = BlockPos.betweenClosedStream(new BlockPos(0, 0, 0), new BlockPos(2, 3, 2))
				.anyMatch(pos -> helper.getBlockState(pos).is(Blocks.MELON));
			check(helper, placed != free, "melon placed: " + placed + ", free: " + free);
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void freeMelonPlacesNothing(GameTestHelper helper) {
		melonShot(helper, true);
	}

	@GameTest(template = "empty", batch = "paid")
	public static void paidMelonStillPlaces(GameTestHelper helper) {
		melonShot(helper, false);
	}

	@GameTest(template = "empty")
	public static void timerRollsWithinTheSpinTime(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		Roulette.forget(player.getUUID());
		for (int i = 0; i < Roulette.SPIN_TICKS - 1; i++)
			Roulette.tick(player);
		ItemStack before = player.getMainHandItem();
		check(helper, !before.getOrCreateTag().contains(Roulette.AMMO_KEY), "applied before the reels stopped");
		Roulette.tick(player);
		ItemStack after = player.getMainHandItem();
		check(helper, after.getOrCreateTag().contains(Roulette.AMMO_KEY) || Roulette.isRouletteWrench(after),
			"nothing rolled: " + after);
		Roulette.forget(player.getUUID());
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void wrenchAndBackKeepsTheCannon(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		ItemStack original = player.getMainHandItem();
		original.enchant(Enchantments.POWER_ARROWS, 3);
		original.setHoverName(Component.literal("mine"));
		original.setDamageValue(7);

		Roulette.apply(player, new Roulette.Result(Roulette.WRENCH_ID));
		Roulette.apply(player, new Roulette.Result(Roulette.WRENCH_ID));
		ItemStack wrench = player.getMainHandItem();
		check(helper, Roulette.isRouletteWrench(wrench), "not a wrench: " + wrench);
		check(helper, wrench.getEnchantmentLevel(Enchantments.SHARPNESS) == 5, "no Sharpness V");

		Roulette.apply(player, new Roulette.Result(new ResourceLocation("carrot")));
		ItemStack back = player.getMainHandItem();
		check(helper, back.getItem() == cannon().getItem(), "not a cannon: " + back);
		check(helper, back.getEnchantmentLevel(Enchantments.POWER_ARROWS) == 3, "lost enchantment");
		check(helper, back.getHoverName().getString().equals("mine"), "lost name");
		check(helper, back.getDamageValue() == 7, "lost durability");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void ordinaryWrenchIsLeftAlone(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		ItemStack plain = new ItemStack(BuiltInRegistries.ITEM.get(Roulette.WRENCH_ID));
		player.getInventory().setItem(5, plain);
		Roulette.apply(player, new Roulette.Result(new ResourceLocation("carrot")));
		check(helper, player.getInventory().getItem(5) == plain && !plain.hasTag(), "plain wrench changed");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void cannonFiresRolledAmmoWithoutHavingIt(GameTestHelper helper) {
		Player player = playerWithCannon(helper);
		Roulette.apply(player, new Roulette.Result(new ResourceLocation("create", "blaze_cake")));
		ItemStack held = player.getMainHandItem();
		ItemStack ammo = player.getProjectile(held);
		check(helper, BuiltInRegistries.ITEM.getKey(ammo.getItem()).getPath().equals("blaze_cake"), "ammo " + ammo);
		for (int i = 0; i < 2; i++) { // twice: the ammo never runs out
			player.getCooldowns().removeCooldown(held.getItem());
			held.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		}
		int shots = helper.getLevel().getEntitiesOfClass(PotatoProjectileEntity.class,
			new AABB(player.blockPosition()).inflate(3),
			p -> p.getOwner() == player && p.getItem().is(ammo.getItem())).size();
		check(helper, shots == 2, "projectiles: " + shots);
		check(helper, !player.getInventory().contains(new ItemStack(Items.ARROW)), "inventory changed");
		helper.succeed();
	}
}
