package com.ysh061109.foreman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** 벨트 위의 내 캐릭터를 Create처럼 밀어 줍니다. 이동 키는 그대로 먹으므로 거슬러 걸을 수 있습니다. */
public final class BeltRider {
	private BeltRider() {}

	public static void ride(double x, double z, double cx, double cz) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || player.isPassenger())
			return;
		Vec3 movement = new Vec3(x, 0, z);
		if (player.input.forwardImpulse == 0 && player.input.leftImpulse == 0)
			movement = movement.add(cx, 0, cz);
		player.move(MoverType.SELF, movement);
	}
}
