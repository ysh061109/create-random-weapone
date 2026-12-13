package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.util.RandomSource;

/**
 * The connection puzzle without any Minecraft in it. Cells are numbered row by row from the top left. Rotation
 * enters from the left of row {@link #startRow} and has to leave to the right of row {@link #endRow}. A shaft
 * joins two opposite sides, a gearbox turns the corner.
 */
public final class Pipes {
	public static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3;
	private static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};

	public final int size, startRow, endRow;
	public final boolean[] gearbox;
	/** Quarter turns clockwise. A shaft at 0 lies flat; a gearbox at 0 joins up and right. */
	public final int[] turns;
	/** Turns that solve the puzzle, for the cells of the generated path (-1 elsewhere). */
	public final int[] solution;
	public final List<Integer> path;

	private Pipes(int size, int startRow, int endRow, List<Integer> path) {
		this.size = size;
		this.startRow = startRow;
		this.endRow = endRow;
		this.path = path;
		this.gearbox = new boolean[size * size];
		this.turns = new int[size * size];
		this.solution = new int[size * size];
	}

	public static boolean opens(boolean gearbox, int turns, int side) {
		int base = Math.floorMod(side - turns, 4);
		return gearbox ? base == UP || base == RIGHT : base == LEFT || base == RIGHT;
	}

	public static Pipes generate(int size, RandomSource random) {
		// the carved path is checked for an actual working solution before it is handed to the player; if some
		// edge case ever produced a layout that cannot be solved, this retries instead of issuing it (capped so a
		// persistent bug fails loudly rather than hanging)
		for (int attempt = 0; attempt < 200; attempt++) {
			Pipes pipes = attemptGenerate(size, random);
			if (pipes.verifySolvable())
				return pipes;
		}
		throw new IllegalStateException("could not generate a solvable power-link puzzle of size " + size);
	}

	private static Pipes attemptGenerate(int size, RandomSource random) {
		int startRow, endRow;
		List<Integer> path;
		do {
			startRow = random.nextInt(size);
			endRow = random.nextInt(size);
			path = new ArrayList<>();
		} while (!walk(size, startRow * size, endRow * size + size - 1, new boolean[size * size], path, random)
			|| path.size() < size + 1);

		Pipes pipes = new Pipes(size, startRow, endRow, path);
		for (int cell = 0; cell < size * size; cell++) {
			pipes.gearbox[cell] = random.nextBoolean(); // decoys; path cells are overwritten below
			pipes.solution[cell] = -1;
		}
		int from = LEFT;
		for (int i = 0; i < path.size(); i++) {
			int cell = path.get(i);
			int to = i == path.size() - 1 ? RIGHT : side(size, cell, path.get(i + 1));
			pipes.gearbox[cell] = to != (from + 2) % 4;
			for (int turns = 0; turns < 4; turns++)
				if (opens(pipes.gearbox[cell], turns, from) && opens(pipes.gearbox[cell], turns, to)) {
					pipes.solution[cell] = turns;
					break;
				}
			from = (to + 2) % 4;
		}
		do {
			for (int cell = 0; cell < size * size; cell++)
				pipes.turns[cell] = random.nextInt(4);
		} while (pipes.solved());
		return pipes;
	}

	/**
	 * Turns every path cell to its {@link #solution} and checks that rotation then actually reaches the end,
	 * i.e. that the puzzle this generated really can be solved, before it is put in front of the player.
	 */
	private boolean verifySolvable() {
		int[] attempt = turns.clone();
		for (int cell : path)
			if (solution[cell] >= 0)
				attempt[cell] = solution[cell];
		int[] saved = turns.clone();
		System.arraycopy(attempt, 0, turns, 0, turns.length);
		boolean ok = solved();
		System.arraycopy(saved, 0, turns, 0, turns.length);
		return ok;
	}

	private static boolean walk(int size, int cell, int goal, boolean[] seen, List<Integer> path, RandomSource random) {
		seen[cell] = true;
		path.add(cell);
		if (cell == goal)
			return true;
		List<Integer> sides = new ArrayList<>(List.of(UP, RIGHT, DOWN, LEFT));
		for (int i = sides.size() - 1; i > 0; i--)
			Collections.swap(sides, i, random.nextInt(i + 1));
		for (int side : sides) {
			int x = cell % size + DX[side], y = cell / size + DY[side];
			if (x >= 0 && y >= 0 && x < size && y < size && !seen[y * size + x]
				&& walk(size, y * size + x, goal, seen, path, random))
				return true;
		}
		path.remove(path.size() - 1);
		return false;
	}

	private static int side(int size, int cell, int neighbour) {
		for (int side = 0; side < 4; side++)
			if (cell % size + DX[side] == neighbour % size && cell / size + DY[side] == neighbour / size)
				return side;
		throw new IllegalStateException("not neighbours");
	}

	/** Cells the rotation currently reaches, in order. */
	public List<Integer> powered() {
		List<Integer> powered = new ArrayList<>();
		int x = 0, y = startRow, from = LEFT;
		while (x >= 0 && y >= 0 && x < size && y < size) {
			int cell = y * size + x;
			if (!opens(gearbox[cell], turns[cell], from) || powered.contains(cell))
				break;
			powered.add(cell);
			for (int to = 0; to < 4; to++)
				if (to != from && opens(gearbox[cell], turns[cell], to)) {
					x += DX[to];
					y += DY[to];
					from = (to + 2) % 4;
					break;
				}
		}
		return powered;
	}

	public boolean solved() {
		List<Integer> powered = powered();
		if (powered.isEmpty())
			return false;
		int last = powered.get(powered.size() - 1);
		return last == endRow * size + size - 1 && opens(gearbox[last], turns[last], RIGHT);
	}

	public void turn(int cell) {
		turns[cell] = (turns[cell] + 1) % 4;
	}

	/** Turns one piece, preferably one the rotation reaches, and returns which. Never solves the puzzle. */
	public int disturb(RandomSource random) {
		List<Integer> powered = powered();
		List<Integer> from = powered.isEmpty() ? path : powered;
		int cell = from.get(random.nextInt(from.size()));
		turn(cell);
		while (solved())
			turn(cell);
		return cell;
	}
}
