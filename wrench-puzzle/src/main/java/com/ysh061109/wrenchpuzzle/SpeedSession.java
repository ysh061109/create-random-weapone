package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

public final class SpeedSession extends Session {
	private static final float SIZE = 0.6f, COG = 0.5f, REACH = 0.45f;

	private int done, bestRpm;
	private int target, direction;
	/** Game time at which the controller was grabbed, or -1. */
	private long grabbed = -1;
	private final Ghost controller;
	private final Ghost[] cogs = new Ghost[2];
	private float angle;

	public SpeedSession(Player player, Size size, Plane plane) {
		super(player, size, plane, PuzzleType.SPEED);
		controller = ghost(plane.center(), "create:rotation_speed_controller", new Vector3f(),
			plane.rotation(0).rotateY(0.6f), cube(SIZE));
		controller.glow(0x40C0FF);
		for (int i = 0; i < cogs.length; i++)
			cogs[i] = ghost(plane.at(i == 0 ? -0.62 : 0.62, 0), "create:cogwheel", new Vector3f(),
				plane.rotation(0).rotateX((float) Math.PI / 2), cube(COG));
		target = newTarget(player.getRandom());
	}

	/** Create's controller runs up to 256 RPM; the first milestone is 16. */
	public static final int MAX_RPM = 256;

	private int newTarget(RandomSource random) {
		direction = random.nextInt(2);
		return 24 + random.nextInt(MAX_RPM - 23);
	}

	@Override
	public int direction() {
		return direction;
	}

	@Override
	public boolean grabbed() {
		return grabbed >= 0;
	}

	@Override
	public PuzzleType type() {
		return PuzzleType.SPEED;
	}

	@Override
	public void tick() {
		if (ticksLeft % 2 != 0)
			return;
		angle += direction == 0 ? 0.25f : -0.25f;
		for (int i = 0; i < cogs.length; i++)
			cogs[i].move(new Vector3f(), plane.rotation(0).rotateX((float) Math.PI / 2)
				.rotateY(i == 0 ? angle : -angle), cube(COG), 2);
	}

	@Override
	public boolean click(double u, double v, boolean sneaking) {
		if (Math.abs(u) > REACH || Math.abs(v) > REACH)
			return false;
		grabbed = level.getGameTime();
		sound(Sounds.GRAB.get(), 1f);
		return true;
	}

	/** The speed picked on the value screen; a negative value means the player backed out. */
	@Override
	public boolean release(int rpm, int row) {
		if (grabbed < 0 || done >= size.targets)
			return false;
		grabbed = -1;
		if (rpm < 0)
			return true;
		if (row == direction && Math.abs(Math.min(rpm, MAX_RPM) - target) <= size.tolerance()) {
			done++;
			bestRpm = Math.max(bestRpm, target);
			sound(Sounds.HIT_OK.get(), 0.9f + 0.12f * done);
			Particles.burst(level, Particles.SPARK.get(), plane.center(), 10, 0.2, 0.2);
			if (done < size.targets)
				target = newTarget(player.getRandom());
		} else {
			sound(Sounds.HIT_BAD.get(), 1f);
			Particles.burst(level, Particles.SMOKE.get(), plane.center(), 5, 0.2, 0.02);
		}
		return true;
	}

	@Override
	public int effectRpm() {
		return bestRpm;
	}

	@Override
	public boolean solved() {
		return done >= size.targets;
	}

	@Override
	public void disturb(RandomSource random) {
		target = newTarget(random);
		grabbed = -1;
	}

	@Override
	public int round() {
		return done;
	}

	@Override
	public int rounds() {
		return size.targets;
	}

	@Override
	public int target() {
		return target;
	}

	@Override
	public List<Part> contraption() {
		List<Part> all = new ArrayList<>();
		all.add(new Part("create:rotation_speed_controller", new Vector3f(), plane.rotation(0).rotateY(0.6f),
			cube(SIZE)));
		for (int i = 0; i < 2; i++)
			all.add(new Part("create:cogwheel", plane.right().toVector3f().mul(i == 0 ? -0.5f : 0.5f),
				plane.rotation(0).rotateX((float) Math.PI / 2), cube(COG)));
		return all;
	}
}
