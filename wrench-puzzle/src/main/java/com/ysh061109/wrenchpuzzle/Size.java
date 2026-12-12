package com.ysh061109.wrenchpuzzle;

/** How hard the puzzle is, and how hard the attack hits. */
public enum Size {
	//   grid, pipe s, machines, demolish s, targets, tolerance (RPM), unused, speed s
	SMALL(3, 15, 4, 6, 1, 6, 0, 14),
	MEDIUM(4, 25, 7, 9, 2, 4, 0, 20),
	LARGE(5, 40, 10, 12, 3, 2, 0, 26);

	public final int grid, pipeSeconds, machines, demolishSeconds, targets, tolerance, rate, speedSeconds;

	Size(int grid, int pipeSeconds, int machines, int demolishSeconds, int targets, int tolerance, int rate,
		int speedSeconds) {
		this.grid = grid;
		this.pipeSeconds = pipeSeconds;
		this.machines = machines;
		this.demolishSeconds = demolishSeconds;
		this.targets = targets;
		this.tolerance = tolerance;
		this.rate = rate;
		this.speedSeconds = speedSeconds;
	}

	public int seconds(PuzzleType type) {
		return switch (type) {
			case PIPES -> pipeSeconds;
			case DEMOLISH -> demolishSeconds;
			case SPEED -> speedSeconds;
		};
	}

	public double damage() {
		return switch (this) {
			case SMALL -> Config.DAMAGE_SMALL.get();
			case MEDIUM -> Config.DAMAGE_MEDIUM.get();
			case LARGE -> Config.DAMAGE_LARGE.get();
		};
	}

	public Size next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
