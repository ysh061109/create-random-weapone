package com.ysh061109.randomweapon.test;

import java.util.List;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import com.ysh061109.randomweapon.Config;
import com.ysh061109.randomweapon.RandomWeapon;
import com.ysh061109.randomweapon.Roulette;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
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
	public static void poolContainsEveryInstalledAmmo(GameTestHelper helper) {
		List<ResourceLocation> pool = Roulette.pool(playerWithCannon(helper));
		List<String> expected = Config.AMMO.get().stream().map(String::valueOf)
			.filter(s -> !s.startsWith("farmersdelight:")).toList();
		check(helper, pool.stream().map(ResourceLocation::toString).toList().equals(expected),
			"pool " + pool + " expected " + expected);
		helper.succeed();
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
