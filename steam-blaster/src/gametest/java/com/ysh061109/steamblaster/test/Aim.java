package com.ysh061109.steamblaster.test;

import com.ysh061109.steamblaster.Blaster;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Clicks a mount of the floating boiler the way a player would: by looking at it. */
final class Aim {
	private Aim() {}

	static void slot(Player player, int slot) {
		Blaster.Run run = Blaster.run(player);
		double[] mount = Blaster.mount(slot);
		Vec3 to = run.plane.at(mount[0], mount[1]).subtract(player.getEyePosition());
		float yRot = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		float xRot = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
		Blaster.click(player, yRot, xRot);
	}
}
