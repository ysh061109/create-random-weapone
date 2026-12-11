package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.joml.Vector3f;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DemolishSession extends Session {
	private static final String[] MACHINES = {"create:mechanical_press", "create:mechanical_mixer",
		"create:millstone", "create:mechanical_saw", "create:mechanical_drill", "create:deployer",
		"create:encased_fan", "create:mechanical_crafter", "create:mechanical_piston", "create:mechanical_arm"};
	private static final float SIZE = 0.36f, REACH = 0.27f;

	public static final class Machine {
		public final String item;
		public double u, v;
		Ghost ghost;

		Machine(String item, double u, double v) {
			this.item = item;
			this.u = u;
			this.v = v;
		}

		public boolean standing() {
			return ghost != null;
		}
	}

	public final List<Machine> machines = new ArrayList<>();

	public DemolishSession(Player player, Size size, Plane plane) {
		super(player, size, plane, PuzzleType.DEMOLISH);
		RandomSource random = player.getRandom();
		List<double[]> spots = new ArrayList<>();
		for (int column = 0; column < 4; column++)
			for (int row = 0; row < 3; row++)
				spots.add(new double[] {(column - 1.5) * 0.62, (1 - row) * 0.58});
		for (int i = spots.size() - 1; i > 0; i--)
			Collections.swap(spots, i, random.nextInt(i + 1));
		for (int i = 0; i < size.machines; i++) {
			Machine machine = new Machine(MACHINES[random.nextInt(MACHINES.length)], spots.get(i)[0], spots.get(i)[1]);
			build(machine);
			machines.add(machine);
		}
	}

	@Override
	public PuzzleType type() {
		return PuzzleType.DEMOLISH;
	}

	private void build(Machine machine) {
		machine.ghost = ghost(plane.at(machine.u, machine.v), machine.item, new Vector3f(),
			plane.rotation(0).rotateY(0.6f), cube(SIZE));
	}

	@Override
	public boolean click(double u, double v, boolean sneaking) {
		if (!sneaking)
			return false;
		for (Machine machine : machines) {
			if (!machine.standing() || Math.abs(u - machine.u) > REACH || Math.abs(v - machine.v) > REACH)
				continue;
			Vec3 at = plane.at(machine.u, machine.v);
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Ghost.item(machine.item)), at.x, at.y, at.z,
				14, 0.1, 0.1, 0.1, 0.05);
			discard(machine.ghost);
			machine.ghost = null;
			sound(SoundEvents.ITEM_PICKUP, 0.7f);
			sound(SoundEvents.COPPER_BREAK, 1.3f);
			return true;
		}
		return false;
	}

	@Override
	public boolean solved() {
		return machines.stream().noneMatch(Machine::standing);
	}

	/** One dismantled machine comes back; with none down yet, two swap places. */
	@Override
	public void disturb(RandomSource random) {
		List<Machine> down = machines.stream().filter(m -> !m.standing()).toList();
		if (!down.isEmpty()) {
			build(down.get(random.nextInt(down.size())));
			return;
		}
		Machine a = machines.get(0), b = machines.get(1 + random.nextInt(machines.size() - 1));
		double u = a.u, v = a.v;
		a.u = b.u;
		a.v = b.v;
		b.u = u;
		b.v = v;
		for (Machine machine : List.of(a, b)) {
			discard(machine.ghost);
			build(machine);
		}
	}

	@Override
	public List<Part> contraption() {
		RandomSource random = player.getRandom();
		List<Part> all = new ArrayList<>();
		for (Machine machine : machines) {
			Vector3f offset = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f,
				random.nextFloat() - 0.5f).mul(0.7f);
			all.add(new Part(machine.item, offset, plane.rotation(random.nextInt(4)), cube(SIZE)));
		}
		return all;
	}
}
