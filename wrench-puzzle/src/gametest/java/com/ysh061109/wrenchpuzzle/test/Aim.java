package com.ysh061109.wrenchpuzzle.test;

import com.ysh061109.wrenchpuzzle.PipeSession;
import com.ysh061109.wrenchpuzzle.Puzzles;
import com.ysh061109.wrenchpuzzle.Session;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Clicks a spot of the floating puzzle the way a player would: by looking at it. */
final class Aim {
	private Aim() {}

	static void click(Player player, double u, double v, boolean sneaking) {
		Session session = Puzzles.session(player);
		Vec3 to = session.plane.at(u, v).subtract(player.getEyePosition());
		float yRot = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		float xRot = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
		Puzzles.click(player, yRot, xRot, sneaking);
	}

	static void cell(Player player, int cell) {
		PipeSession session = (PipeSession) Puzzles.session(player);
		if (session.waiting()) { // the motor has to be set first
			click(player, (-1 - (session.pipes.size - 1) / 2.0) * session.cell,
				((session.pipes.size - 1) / 2.0 - session.pipes.startRow) * session.cell, false);
			Puzzles.release(player, session.target());
		}
		int size = session.pipes.size;
		click(player, (cell % size - (size - 1) / 2.0) * session.cell, ((size - 1) / 2.0 - cell / size) * session.cell,
			false);
	}
}
