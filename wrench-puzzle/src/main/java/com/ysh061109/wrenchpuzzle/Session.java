package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** One player's running puzzle. */
public abstract class Session {
	public final Player player;
	public final ServerLevel level;
	public final Size size;
	public final Plane plane;
	public final Vec3 anchor;
	public final int ticksTotal;
	public int ticksLeft;
	public int hits;
	/** Counts the times other players have messed this puzzle up. */
	public int disturbed;
	private final List<Ghost> ghosts = new ArrayList<>();

	protected Session(Player player, Size size, Plane plane, PuzzleType type) {
		this.player = player;
		this.level = (ServerLevel) player.level();
		this.size = size;
		this.plane = plane;
		this.anchor = player.position();
		this.ticksTotal = size.seconds(type) * 20;
		this.ticksLeft = ticksTotal;
	}

	public abstract PuzzleType type();

	/** A right click aimed at {u, v} on the sheet; returns whether the puzzle changed. */
	public abstract boolean click(double u, double v, boolean sneaking);

	/** The use key was let go; for the speed puzzle the number is the RPM that was picked. */
	public boolean release(int value, int row) {
		return false;
	}

	/** Which way the power has to turn: 0 clockwise, 1 counter-clockwise. */
	public int direction() {
		return 0;
	}

	public abstract boolean solved();

	/** Whether the player is holding something that needs a value screen. */
	public boolean grabbed() {
		return false;
	}

	/** Whether the clock is held until something is set up first. */
	public boolean waiting() {
		return false;
	}

	/** Other players got their hits in. */
	public abstract void disturb(RandomSource random);

	/** What flies at the enemy. */
	public abstract List<Part> contraption();

	public void tick() {}

	public int round() {
		return 0;
	}

	public int rounds() {
		return 0;
	}

	public int target() {
		return 0;
	}

	/** The RPM the finished attack carries (only the speed puzzle has one). */
	public int effectRpm() {
		return 0;
	}

	protected Ghost track(Ghost ghost) {
		ghosts.add(ghost);
		return ghost;
	}

	protected Ghost ghost(Vec3 pos, String item, Vector3f offset, Quaternionf rotation, Vector3f scale) {
		Ghost ghost = Ghost.spawn(level, pos, item, offset, rotation, scale);
		ghosts.add(ghost);
		return ghost;
	}

	protected void discard(Ghost ghost) {
		ghost.remove();
		ghosts.remove(ghost);
	}

	public int ghostCount() {
		return ghosts.size();
	}

	/** Tells everyone where the parts are, so they cannot walk through them. Nothing is placed in the world. */
	public void publishSolids() {
		List<net.minecraft.world.phys.AABB> boxes = new ArrayList<>();
		for (Ghost ghost : ghosts) {
			net.minecraft.world.phys.AABB box = ghost.solid();
			if (box != null)
				boxes.add(box);
		}
		VirtualSolids.set(player.getUUID(), boxes);
		com.ysh061109.wrenchpuzzle.net.Network.sendSolids(level, player.getUUID(), boxes);
	}

	public void close() {
		ghosts.forEach(Ghost::remove);
		ghosts.clear();
		publishSolids();
	}

	protected void sound(SoundEvent sound, float pitch) {
		level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.9f, pitch);
	}

	protected static Vector3f cube(float size) {
		return new Vector3f(size, size, size);
	}
}
