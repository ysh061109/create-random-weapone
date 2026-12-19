package com.ysh061109.flare.test;

import java.util.UUID;

import com.ysh061109.flare.FlareMod;
import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.effect.Marks;
import com.ysh061109.flare.entity.Drone;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FlareMod.ID)
@PrefixGameTestTemplate(false)
public class FlareTests {

	private static ServerPlayer pilot(GameTestHelper helper, String name) {
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.getInventory().clearContent();
		return player;
	}

	/** 조명탄이 맞힌 적은 발광 효과를 받습니다(다른 플레이어에게도 보입니다). */
	@GameTest(template = "empty", batch = "flare1")
	public static void markMakesTargetGlow(GameTestHelper helper) {
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 3.0));
		Marks.mark(cow, UUID.randomUUID(), helper.getLevel());
		helper.assertTrue(cow.hasEffect(MobEffects.GLOWING), "표식이 남은 적이 빛나지 않습니다");
		helper.succeed();
	}

	/** 주인이 아닌 자기 자신에게는 표식이 남지 않습니다. */
	@GameTest(template = "empty", batch = "flare2")
	public static void markIgnoresOwnerItself(GameTestHelper helper) {
		ServerPlayer player = pilot(helper, "owner");
		Marks.mark(player, player.getUUID(), helper.getLevel());
		helper.assertTrue(Marks.nearest(player.getUUID(), player.position(), 50) == null, "주인 자신에게 표식이 남았습니다");
		helper.succeed();
	}

	/** 드론은 맞아서 내구도가 0이 되면 그 자리에서 터지고 사라집니다. */
	@GameTest(template = "empty", batch = "flare3")
	public static void droneBlowsUpWhenDestroyed(GameTestHelper helper) {
		Drone drone = Registrations.DRONE.get().create(helper.getLevel());
		helper.assertTrue(drone != null, "드론을 만들지 못했습니다");
		drone.setPos(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
		helper.getLevel().addFreshEntity(drone);
		drone.hurt(helper.getLevel().damageSources().generic(), 100.0F);
		helper.assertFalse(drone.isAlive(), "드론이 부서지지 않았습니다");
		helper.succeed();
	}

	/** 호출기는 한 번에 드론 한 대만 띄웁니다. */
	@GameTest(template = "empty", batch = "flare4")
	public static void oneDronePerPilot(GameTestHelper helper) {
		ServerPlayer player = pilot(helper, "caller");
		helper.assertTrue(Drone.summon(player), "첫 드론을 띄우지 못했습니다");
		helper.assertFalse(Drone.summon(player), "드론이 두 대 떴습니다");
		helper.succeed();
	}
}
