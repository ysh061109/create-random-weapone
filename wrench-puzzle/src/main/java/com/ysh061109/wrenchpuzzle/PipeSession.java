package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class PipeSession extends Session {
	private static final int POWERED = 0x40FF60, START = 0xFFD030, END = 0xFF4040;

	public final Pipes pipes;
	public final float cell;
	private final Ghost[][] pieces;
	private final Ghost end, motor;
	/** The RPM readout that floats above the creative motor and sets itself. */
	private final Ghost readout;
	private int autoTicks;
	private static final int AUTO_TICKS = 16;
	/** The creative motor has to be set to the size's speed before the clock starts. */
	private boolean waiting = true;
	private int rpm;
	/** 0 clockwise, 1 counter-clockwise. */
	private final int direction;
	private float spin;

	public PipeSession(Player player, Size size, Plane plane) {
		super(player, size, plane, PuzzleType.PIPES);
		direction = player.getRandom().nextInt(2);
		pipes = Pipes.generate(size.grid, player.getRandom());
		cell = size.grid == 5 ? 0.4f : size.grid == 4 ? 0.45f : 0.52f;
		pieces = new Ghost[pipes.size * pipes.size][];
		for (int i = 0; i < pieces.length; i++) {
			List<Part> parts = parts(i);
			pieces[i] = new Ghost[parts.size()];
			for (int p = 0; p < parts.size(); p++) {
				Part part = parts.get(p);
				pieces[i][p] = ghost(position(i), part.item(), part.offset(), part.rotation(), part.scale());
			}
		}
		// a motor drives in from the left, a cogwheel waits on the right
		motor = ghost(plane.at(u(-1), v(pipes.startRow)), "create:creative_motor", new Vector3f(),
			plane.rotation(0).rotateY((float) Math.PI / 2), cube(cell * 0.85f));
		motor.glow(START);
		end = ghost(plane.at(u(pipes.size), v(pipes.endRow)), "create:cogwheel", new Vector3f(),
			plane.rotation(0).rotateZ((float) Math.PI / 2), cube(cell * 0.85f));
		end.glow(END);
		readout = track(Ghost.label(level, plane.at(u(-1), v(pipes.startRow)).add(0, cell * 0.85, 0), readoutJson(0, false), 1.6f));
		light();
	}

	private String readoutJson(int shown, boolean locked) {
		String arrow = direction == 0 ? "\u21bb" : "\u21ba";
		String color = locked ? "#40FF60" : "#FFD030";
		return "{\"text\":\"" + shown + " RPM " + arrow + (locked ? " \\u2713" : "") + "\",\"color\":\"" + color + "\",\"bold\":true}";
	}

	@Override
	public PuzzleType type() {
		return PuzzleType.PIPES;
	}

	private double u(int column) {
		return (column - (pipes.size - 1) / 2.0) * cell;
	}

	private double v(int row) {
		return ((pipes.size - 1) / 2.0 - row) * cell;
	}

	private Vec3 position(int i) {
		return plane.at(u(i % pipes.size), v(i / pipes.size));
	}

	/** The turning angle of a piece: only pieces the motor drives spin, at the motor's speed. */
	private float spinOf(int i) {
		return !waiting && pipes.powered().contains(i) ? spin : 0f;
	}

	/** A shaft is one rod; a gearbox is a real gearbox with a shaft out of each side it joins. */
	private List<Part> parts(int i) {
		int turns = pipes.turns[i];
		float angle = spinOf(i);
		List<Part> parts = new ArrayList<>();
		if (!pipes.gearbox[i]) {
			// the shaft model stands upright
			parts.add(new Part("create:shaft", new Vector3f(), plane.rotation(turns + 1).rotateY(angle), cube(cell)));
			return parts;
		}
		// A gearbox whose axis points at the player, so that its four holes are the four sides of the sheet: the
		// "vertical gearbox", which is what joins an up-down shaft to a side-to-side one.
		float box = cell * 0.62f;
		parts.add(new Part("block:create:gearbox[axis=z]", new Vector3f(), plane.rotation(0), cube(box)));
		boolean[] joined = new boolean[4];
		for (int side : new int[] {Pipes.UP, Pipes.RIGHT}) {
			int to = (side + turns) % 4;
			joined[to] = true;
			Vector3f offset = plane.rotation(to).transform(new Vector3f(0, cell * 0.4f, 0));
			parts.add(new Part("create:shaft", offset, plane.rotation(to).rotateY(angle),
				new Vector3f(cell, cell * 0.3f, cell)));
		}
		for (int to = 0; to < 4; to++) { // no hole where no shaft comes out: a plate of casing closes it
			if (joined[to])
				continue;
			Vector3f offset = plane.rotation(to).transform(new Vector3f(0, box * 0.5f + cell * 0.004f, 0));
			parts.add(new Part("block:create:andesite_casing", offset, plane.rotation(to),
				new Vector3f(box * 0.78f, cell * 0.02f, box * 0.78f)));
		}
		return parts;
	}

	private void light() {
		List<Integer> powered = waiting ? List.of() : pipes.powered();
		for (int i = 0; i < pieces.length; i++)
			for (Ghost ghost : pieces[i])
				ghost.glow(powered.contains(i) ? POWERED : 0);
		end.glow(!waiting && pipes.solved() ? POWERED : END);
		motor.glow(waiting ? START : POWERED);
	}

	private void redraw(int i) {
		List<Part> parts = parts(i);
		for (int p = 0; p < parts.size(); p++) {
			Part part = parts.get(p);
			pieces[i][p].move(part.offset(), part.rotation(), part.scale(), 3);
		}
		light();
	}

	@Override
	public boolean click(double u, double v, boolean sneaking) {
		if (waiting) // the motor sets its own speed first
			return false;
		int column = (int) Math.floor(u / cell + pipes.size / 2.0);
		int row = (int) Math.floor(pipes.size / 2.0 - v / cell);
		if (column < 0 || row < 0 || column >= pipes.size || row >= pipes.size)
			return false;
		turnCell(row * pipes.size + column);
		return true;
	}

	@Override
	public int direction() {
		return direction;
	}

	@Override
	public boolean waiting() {
		return waiting;
	}

	@Override
	public int target() {
		return waiting ? size.motorRpm() : 0;
	}

	@Override
	public void tick() {
		if (waiting) { // the readout counts up to the motor's speed by itself, then the clock starts
			autoTicks++;
			int target = size.motorRpm();
			int shown = Math.min(target, Math.round(target * autoTicks / (float) AUTO_TICKS));
			readout.setText(readoutJson(shown, false));
			if (autoTicks >= AUTO_TICKS) {
				waiting = false;
				rpm = target;
				readout.setText(readoutJson(rpm, true));
				sound(Sounds.HIT_OK.get(), 1.1f);
				Particles.burst(level, Particles.SPARK.get(), plane.at(u(-1), v(pipes.startRow)), 12, 0.2, 0.2);
				for (int i = 0; i < pieces.length; i++)
					redraw(i);
			}
			return;
		}
		if (ticksLeft % 2 != 0)
			return;
		spin += (direction == 0 ? 1 : -1) * rpm * 0.6f * (float) Math.PI / 180f; // degrees per two ticks at this many revolutions per minute
		List<Integer> powered = pipes.powered();
		for (int i : powered) {
			List<Part> parts = parts(i);
			for (int p = 0; p < parts.size(); p++) {
				Part part = parts.get(p);
				pieces[i][p].move(part.offset(), part.rotation(), part.scale(), 2);
			}
		}
		if (pipes.solved())
			end.move(new Vector3f(), plane.rotation(0).rotateZ((float) Math.PI / 2).rotateY(spin), cube(cell * 0.85f), 2);
	}

	public void turnCell(int i) {
		int before = pipes.powered().size();
		pipes.turn(i);
		redraw(i);
		int after = pipes.powered().size();
		sound(Sounds.TURN.get(), 0.9f + player.getRandom().nextFloat() * 0.2f);
		if (after > before) { // the rotation reached one more piece: a chime that climbs with the chain
			sound(Sounds.LINK.get(), Math.min(2f, 0.75f + 0.07f * after));
			Vec3 at = position(i);
			Particles.burst(level, Particles.SPARK.get(), at, 12, 0.08, 0.12);
		}
	}

	@Override
	public boolean solved() {
		return !waiting && pipes.solved();
	}

	@Override
	public void disturb(RandomSource random) {
		redraw(pipes.disturb(random));
	}

	@Override
	public List<Part> contraption() {
		List<Part> all = new ArrayList<>();
		for (int i : pipes.powered())
			for (Part part : parts(i)) {
				Vector3f offset = new Vector3f(part.offset()).add(position(i).subtract(plane.center()).toVector3f());
				all.add(new Part(part.item(), offset, new Quaternionf(part.rotation()), part.scale()));
			}
		return all;
	}
}
