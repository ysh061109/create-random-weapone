package com.ysh061109.architect;

import java.util.List;
import java.util.Map;

/**
 * A parsed schematic, independent of Minecraft's structure-template machinery so it has no trouble with
 * whatever mod blocks it names. Cell positions are relative to the structure's own corner (0,0,0..size).
 * {@code sources} counts the blocks as the file names them, before any missing block is swapped for a stand-in.
 */
public record Schem(int sizeX, int sizeY, int sizeZ, List<Cell> cells, int originalCount, int fallbackCount,
		Map<String, Integer> sources) {
	public record Cell(int x, int y, int z, String block, Map<String, String> props) {}

	public int count() {
		return cells.size();
	}
}
