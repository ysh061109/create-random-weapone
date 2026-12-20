package com.ysh061109.launcher.test;

import java.util.UUID;

import com.ysh061109.launcher.LauncherMod;
import com.ysh061109.launcher.Lock;
import com.ysh061109.launcher.Registrations;
import com.ysh061109.launcher.entity.MissileShot;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(LauncherMod.ID)
@PrefixGameTestTemplate(false)
public class LauncherTests {

	private static ServerPlayer shooter(GameTestHelper helper, String name) {
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		player.getInventory().clearContent();
		return player;
	}

	/** 미사일이 터지면 반경 안의 소가 피해를 입는다. */
	@GameTest(template = "empty", batch = "launcher1")
	public static void missileDamagesNearbyCow(GameTestHelper helper) {
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new net.minecraft.core.BlockPos(2, 2, 3));
		MissileShot m = new MissileShot(helper.getLevel(), shooter(helper, "a"));
		m.setPos(helper.absoluteVec(new Vec3(2.5, 2.5, 3.5)));
		helper.getLevel().addFreshEntity(m);
		m.detonate();
		helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "소가 피해를 입지 않았습니다");
		helper.succeed();
	}

	/** 미사일이 없으면 런처는 발사되지 않는다. */
	@GameTest(template = "empty", batch = "launcher2")
	public static void launcherNeedsMissile(GameTestHelper helper) {
		ServerPlayer p = shooter(helper, "b");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.LAUNCHER.get()));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(MissileShot.class, p.getBoundingBox().inflate(10)).isEmpty(), "미사일 없이 발사되었습니다");
		helper.succeed();
	}

	/** 미사일을 가지고 있으면 하나를 소모하고 발사한다. */
	@GameTest(template = "empty", batch = "launcher3")
	public static void launcherFiresAndConsumes(GameTestHelper helper) {
		ServerPlayer p = shooter(helper, "c");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.LAUNCHER.get()));
		p.getInventory().add(new ItemStack(Registrations.MISSILE.get(), 3));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getInventory().countItem(Registrations.MISSILE.get()) == 2, "미사일이 소모되지 않았습니다");
		helper.assertFalse(helper.getLevel().getEntitiesOfClass(MissileShot.class, p.getBoundingBox().inflate(10)).isEmpty(), "미사일이 나가지 않았습니다");
		helper.succeed();
	}

	/** 다른 손에 핵미사일을 들면 핵미사일이 나가고 하나 소모된다. */
	@GameTest(template = "empty", batch = "launcher4")
	public static void launcherFiresNuke(GameTestHelper helper) {
		ServerPlayer p = shooter(helper, "d");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registrations.LAUNCHER.get()));
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Registrations.NUKE.get()));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		var shots = helper.getLevel().getEntitiesOfClass(MissileShot.class, p.getBoundingBox().inflate(10));
		helper.assertTrue(shots.size() == 1 && shots.get(0).isNuke(), "핵미사일이 나가지 않았습니다");
		helper.assertTrue(p.getOffhandItem().isEmpty(), "핵미사일이 소모되지 않았습니다");
		helper.succeed();
	}

	/** 핵미사일은 먼 곳의 소까지 피해를 주지만 블록은 부수지 않는다. */
	@GameTest(template = "empty", batch = "launcher5")
	public static void nukeHitsFarButKeepsBlocks(GameTestHelper helper) {
		var blockPos = new net.minecraft.core.BlockPos(5, 2, 5);
		helper.setBlock(blockPos, net.minecraft.world.level.block.Blocks.STONE);
		Cow far = helper.spawnWithNoFreeWill(EntityType.COW, new net.minecraft.core.BlockPos(1, 2, 14));
		MissileShot m = new MissileShot(helper.getLevel(), shooter(helper, "e"));
		m.setItem(new ItemStack(Registrations.NUKE.get()));
		m.setPos(helper.absoluteVec(new Vec3(1.5, 2.5, 1.5)));
		helper.getLevel().addFreshEntity(m);
		m.detonate();
		helper.assertTrue(far.getHealth() < far.getMaxHealth(), "먼 소가 피해를 입지 않았습니다");
		helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, blockPos);
		helper.succeed();
	}

	/** 십자선 앞에 있는 소는 락온 대상으로 잡힌다. */
	@GameTest(template = "empty", batch = "launcher6")
	public static void lockFindsCowAhead(GameTestHelper helper) {
		ServerPlayer p = shooter(helper, "f");
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new net.minecraft.core.BlockPos(1, 2, 6));
		p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, cow.position().add(0, cow.getBbHeight() * 0.5, 0));
		var to = cow.position().add(0, cow.getBbHeight() * 0.5, 0).subtract(p.getEyePosition());
		helper.assertTrue(Lock.find(p) == cow, "락온 대상을 찾지 못했습니다: 거리 " + to.length() + " 내적 "
			+ to.normalize().dot(p.getLookAngle()) + " 시야 " + p.hasLineOfSight(cow) + " 소 " + cow.isAlive());
		helper.succeed();
	}
}
