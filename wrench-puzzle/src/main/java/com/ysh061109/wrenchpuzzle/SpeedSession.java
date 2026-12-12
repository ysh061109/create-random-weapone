package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

public final class SpeedSession extends Session {
	private static final float SIZE = 0.6f, COG = 0.5f, REACH = 0.45f;

	private int done;
	private int target;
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

	/** The gauge sweeps from 0 to 256 and back while the key is held. */
	public static int gauge(int heldTicks, int rate) {
		int phase = Math.floorMod(heldTicks * rate, 512);
		return phase <= 256 ? phase : 512 - phase;
	}

	private int newTarget(RandomSource random) {
		return 32 + random.nextInt(209);
	}

	@Override
	public PuzzleType type() {
		return PuzzleType.SPEED;
	}

	@Override
	public void tick() {
		if (ticksLeft % 2 != 0)
			return;
		angle += 0.25f;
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

	@Override
	public boolean release(int heldTicks) {
		if (grabbed < 0 || done >= size.targets)
			return false;
		// the client counts the ticks it showed; it cannot have held longer than the server saw (plus lag)
		boolean plausible = heldTicks >= 0 && heldTicks <= level.getGameTime() - grabbed + 20;
		grabbed = -1;
		if (plausible && Math.abs(gauge(heldTicks, size.rate) - target) <= size.tolerance) {
			done++;
			sound(Sounds.HIT_OK.get(), 0.9f + 0.12f * done);
			Particles.burst(level, Particles.STAR.get(), plane.center(), 14, 0.2, 0.15);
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
