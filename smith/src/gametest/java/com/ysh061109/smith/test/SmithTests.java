package com.ysh061109.smith.test;

import com.ysh061109.smith.Forge;
import com.ysh061109.smith.Kit;
import com.ysh061109.smith.Registrations;
import com.ysh061109.smith.SmithMod;
import com.ysh061109.smith.Weapon;
import com.ysh061109.smith.item.BenchItem;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SmithMod.ID)
@PrefixGameTestTemplate(false)
public class SmithTests {

	private static ServerPlayer smith(GameTestHelper helper, String name) {
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		player.getInventory().clearContent();
		return player;
	}

	private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
		return Forge.count(player, new Weapon.Cost(item, 1));
	}

	@GameTest(template = "empty", batch = "smith1")
	public static void kitGivesBenchAndMaterials(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "kit");
		Kit.give(player);
		if (!Kit.hasBench(player))
			helper.fail("휴대용 제작대를 받지 못했습니다");
		if (count(player, Items.IRON_INGOT) != Kit.IRON || count(player, Items.STICK) != Kit.STICKS)
			helper.fail("재료 수가 다릅니다");
		// 처음 받은 재료로 무기를 1~2개는 벼릴 수 있어야 합니다
		int made = 0;
		for (Weapon weapon : new Weapon[] {Weapon.SWORD, Weapon.AXE, Weapon.SPEAR, Weapon.HAMMER})
			if (Forge.canForge(player, weapon)) {
				Forge.craft(player, weapon);
				made++;
			}
		if (made < 1 || made > 2)
			helper.fail("처음 재료로 만들 수 있는 무기 수가 1~2개가 아닙니다: " + made);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith2")
	public static void benchForgesSelectedWeapon(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "bench");
		ItemStack bench = new ItemStack(Registrations.BENCH.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, bench);
		player.getInventory().add(new ItemStack(Items.IRON_INGOT, 10));
		player.getInventory().add(new ItemStack(Items.STICK, 10));
		// 웅크리고 우클릭 = 무기 바꾸기 (검 -> 도끼)
		player.setShiftKeyDown(true);
		bench.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
		if (BenchItem.picked(bench) != Weapon.AXE)
			helper.fail("고른 무기가 바뀌지 않았습니다: " + BenchItem.picked(bench));
		player.getCooldowns().removeCooldown(bench.getItem());
		bench.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		if (count(player, Registrations.WEAPONS.get(Weapon.AXE).get()) != 1)
			helper.fail("도끼가 만들어지지 않았습니다");
		if (count(player, Items.IRON_INGOT) != 7 || count(player, Items.STICK) != 8)
			helper.fail("재료가 알맞게 줄지 않았습니다: 철 " + count(player, Items.IRON_INGOT) + ", 막대기 " + count(player, Items.STICK));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith3")
	public static void missingMaterialsRefuse(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "poor");
		player.getInventory().add(new ItemStack(Items.IRON_INGOT, 1));
		if (Forge.craft(player, Weapon.SWORD))
			helper.fail("재료가 모자란데 무기가 만들어졌습니다");
		if (count(player, Items.IRON_INGOT) != 1)
			helper.fail("실패했는데 재료가 사라졌습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith4")
	public static void weaponsSitBetweenIronAndDiamond(GameTestHelper helper) {
		for (Weapon weapon : Weapon.values()) {
			ItemStack stack = new ItemStack(Registrations.WEAPONS.get(weapon).get());
			double damage = stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum() + 1.0;
			if (damage <= 6.0 || damage >= 7.0)
				helper.fail(weapon + " 공격력이 철 검(6)과 다이아 검(7) 사이가 아닙니다: " + damage);
			if (stack.getMaxDamage() > 8)
				helper.fail(weapon + " 내구도가 너무 높습니다: " + stack.getMaxDamage());
		}
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith5")
	public static void brokenWeaponGivesMaterialsBack(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "refund");
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 3.0));
		cow.setNoAi(true);
		ItemStack sword = new ItemStack(Registrations.WEAPONS.get(Weapon.SWORD).get());
		sword.setDamageValue(sword.getMaxDamage() - 1);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		sword.getItem().hurtEnemy(sword, cow, player);
		if (!sword.isEmpty())
			helper.fail("마지막 내구도를 쓰고도 무기가 부서지지 않았습니다");
		if (count(player, Items.IRON_INGOT) != 1 || count(player, Items.STICK) != 0)
			helper.fail("재료의 절반을 돌려받지 못했습니다: 철 " + count(player, Items.IRON_INGOT) + ", 막대기 " + count(player, Items.STICK));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith6")
	public static void forgedSwordHitsForMoreThanIron(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "fighter");
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 2.0));
		cow.setNoAi(true);
		ItemStack sword = new ItemStack(Registrations.WEAPONS.get(Weapon.SWORD).get());
		double damage = sword.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum() + 1.0;
		if (damage <= 6.0 || damage >= 7.0)
			helper.fail("벼린 검 공격력이 철 검과 다이아 검 사이가 아닙니다: " + damage);
		float before = cow.getHealth();
		cow.hurt(player.damageSources().playerAttack(player), (float) damage);
		if (before - cow.getHealth() < 6.0f)
			helper.fail("철 검보다 강하지 않습니다: 피해 " + (before - cow.getHealth()));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith7")
	public static void killingAPlayerGivesIron(GameTestHelper helper) {
		ServerPlayer killer = smith(helper, "killer");
		ServerPlayer victim = smith(helper, "victim");
		victim.setPos(killer.getX() + 2, killer.getY(), killer.getZ());
		killer.getInventory().clearContent();
		// 가짜 플레이어는 맞아도 안 죽는 경우가 있어서, 죽음 처리를 직접 부릅니다(죽음 이벤트가 같이 뜹니다)
		victim.die(killer.damageSources().playerAttack(killer));
		com.ysh061109.smith.SmithMod.LOGGER.info("KILLDEBUG dead={} dying={} killerIron={} handlers={}", victim.isDeadOrDying(), victim.isDeadOrDying(), count(killer, Items.IRON_INGOT), net.minecraftforge.common.MinecraftForge.EVENT_BUS.getListenerList().toString().length());
		if (count(killer, Items.IRON_INGOT) != 2)
			helper.fail("플레이어를 쓰러뜨렸는데 철 2개를 받지 못했습니다: " + count(killer, Items.IRON_INGOT));
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "smith8")
	public static void hammerSlamHitsWhatIsAhead(GameTestHelper helper) {
		ServerPlayer player = smith(helper, "slam");
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 4.0));
		cow.setNoAi(true);
		float before = cow.getHealth();
		com.ysh061109.smith.Skills.cast(player, Weapon.HAMMER);
		if (cow.getHealth() >= before)
			helper.fail("내려찍기가 앞의 소를 맞히지 못했습니다");
		helper.succeed();
	}
}
