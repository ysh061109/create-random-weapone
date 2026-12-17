package com.ysh061109.cola.test;

import com.ysh061109.cola.ColaMod;
import com.ysh061109.cola.Geyser;
import com.ysh061109.cola.Registrations;
import com.ysh061109.cola.Spray;
import com.ysh061109.cola.ThrownCola;
import com.ysh061109.cola.item.MintItem;

import net.minecraft.core.BlockPos;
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

@GameTestHolder(ColaMod.ID)
@PrefixGameTestTemplate(false)
public class ColaTests {

	private static ServerPlayer fighter(GameTestHelper helper, String name) {
		ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0); // 남쪽(+z)을 봅니다
		player.setXRot(0);
		return player;
	}

	@GameTest(template = "empty", batch = "cola")
	public static void itemsExist(GameTestHelper helper) {
		if (Registrations.COLA.get() == null || Registrations.MINT_ROLL.get() == null)
			helper.fail("아이템이 등록되지 않았습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "cola")
	public static void shakeFillsGauge(GameTestHelper helper) {
		ServerPlayer player = fighter(helper, "shaker");
		float before = Spray.gauge(player);
		for (int i = 0; i < 10; i++)
			Spray.addShake(player, 40);
		float after = Spray.gauge(player);
		if (!(after > before + 0.5f))
			helper.fail("흔들어도 게이지가 차지 않습니다: " + before + " -> " + after);
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "cola2", timeoutTicks = 200)
	public static void sprayHurtsCow(GameTestHelper helper) {
		ServerPlayer player = fighter(helper, "sprayer");
		ItemStack bottle = new ItemStack(Registrations.COLA.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, bottle);
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 4.0));
		cow.setNoAi(true);
		float hp = cow.getHealth();
		for (int i = 0; i < 10; i++)
			Spray.addShake(player, 50);
		if (!Spray.release(player, bottle))
			helper.fail("게이지가 찼는데 분사가 시작되지 않았습니다");
		if (!bottle.getOrCreateTag().getBoolean("Open"))
			helper.fail("뚜껑이 열린 상태 표시가 없습니다");
		helper.runAfterDelay(40, () -> {
			if (!(cow.getHealth() < hp))
				helper.fail("콜라 거품이 소에게 피해를 주지 못했습니다: " + cow.getHealth());
			helper.succeed();
		});
		for (int t = 1; t <= 40; t++)
			helper.runAfterDelay(t, () -> Spray.tick(player));
	}

	@GameTest(template = "empty", batch = "cola3")
	public static void weakShakeDoesNothing(GameTestHelper helper) {
		ServerPlayer player = fighter(helper, "weak");
		ItemStack bottle = new ItemStack(Registrations.COLA.get());
		Spray.addShake(player, 5);
		if (Spray.release(player, bottle))
			helper.fail("게이지가 모자란데 분사가 시작됐습니다");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "cola4", timeoutTicks = 200)
	public static void thrownColaExplodes(GameTestHelper helper) {
		ServerPlayer player = fighter(helper, "thrower");
		player.setXRot(10);
		Cow cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 5.0));
		cow.setNoAi(true);
		float hp = cow.getHealth();
		ThrownCola cola = MintItem.throwCola(player);
		helper.runAfterDelay(100, () -> {
			if (!cola.isRemoved())
				helper.fail("던진 병이 어디에도 닿지 않았습니다");
			if (!(cow.getHealth() < hp))
				helper.fail("폭발이 소에게 피해를 주지 못했습니다: " + cow.getHealth() + " 간헐천=" + Geyser.active());
			helper.succeed();
		});
	}
}
