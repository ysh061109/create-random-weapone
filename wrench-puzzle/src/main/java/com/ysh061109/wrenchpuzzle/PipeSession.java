package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class PipeSession extends Session {
	private static final int POWERED = 0x40FF60, START = 0xFFD030, END = 0xFF4040;

	public final Pipes pipes;
	public final float cell;
	private final Ghost[][] pieces;
	private final Ghost end;

	public PipeSession(Player player, Size size, Plane plane) {
		super(player, size, plane, PuzzleType.PIPES);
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
		Ghost start = ghost(plane.at(u(-1), v(pipes.startRow)), "create:creative_motor", new Vector3f(),
			plane.rotation(0).rotateY((float) Math.PI / 2), cube(cell * 0.85f));
		start.glow(START);
		end = ghost(plane.at(u(pipes.size), v(pipes.endRow)), "create:cogwheel", new Vector3f(),
			plane.rotation(0).rotateZ((float) Math.PI / 2), cube(cell * 0.85f));
		end.glow(END);
		light();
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

	/**
	 * A shaft is one rod; a gearbox is a casing with a stub towards each side it joins. (The gearbox item has stubs of
	 * its own on two sides, which would look like connections.)
	 */
	private List<Part> parts(int i) {
		int turns = pipes.turns[i];
		List<Part> parts = new ArrayList<>();
		if (!pipes.gearbox[i]) {
			// the shaft model stands upright
			parts.add(new Part("create:shaft", new Vector3f(), plane.rotation(turns + 1), cube(cell)));
			return parts;
		}
		parts.add(new Part("create:andesite_casing", new Vector3f(), plane.rotation(0), cube(cell * 0.46f)));
		for (int side : new int[] {Pipes.UP, Pipes.RIGHT}) {
			int to = (side + turns) % 4;
			Vector3f offset = plane.rotation(to).transform(new Vector3f(0, cell * 0.36f, 0));
			parts.add(new Part("create:shaft", offset, plane.rotation(to),
				new Vector3f(cell, cell * 0.28f, cell)));
		}
		return parts;
	}

	private void light() {
		List<Integer> powered = pipes.powered();
		for (int i = 0; i < pieces.length; i++)
			for (Ghost ghost : pieces[i])
				ghost.glow(powered.contains(i) ? POWERED : 0);
		end.glow(pipes.solved() ? POWERED : END);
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
		int column = (int) Math.floor(u / cell + pipes.size / 2.0);
		int row = (int) Math.floor(pipes.size / 2.0 - v / cell);
		if (column < 0 || row < 0 || column >= pipes.size || row >= pipes.size)
			return false;
		turnCell(row * pipes.size + column);
		return true;
	}

	public void turnCell(int i) {
		int before = pipes.powered().size();
		pipes.turn(i);
		redraw(i);
		int after = pipes.powered().size();
		sound(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 0.9f);
		if (after > before) { // the rotation reached one more piece: a chime that climbs with the chain
			sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f + 0.06f * after);
			Vec3 at = position(i);
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.05);
		}
	}

	@Override
	public boolean solved() {
		return pipes.solved();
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
