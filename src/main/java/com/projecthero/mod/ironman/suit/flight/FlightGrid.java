package com.projecthero.mod.ironman.suit.flight;

/**
 * v0.18.11 suit flight: the world as the pathfinder sees it, one packed {@code int} a block cell. Pure (no Minecraft types), so the
 * search can be tested on hand-built mazes. {@link WorldSnapshot} is the real one.
 */
public interface FlightGrid {
	/** The two low bits: what the cell is. 0 is kept free for "not asked yet" in the search's own cache. */
	int KIND = 3, SOLID = 1, OPEN = 2, UNKNOWN = 3;
	/** Nothing in the cell touches the body: neighbours that are all plain need no geometry check, diagonals included. */
	int PLAIN = 4;
	/** Nothing above this cell up to the sky. */
	int SKY = 8;
	/** Something to break or a door to open first (only in a look that may: {@link SoftBlocks}); its cost counts in {@link PathSearch#DIG_COST}. */
	int BREAK = 16;
	/** A solid cell that is a closed door, trapdoor or gate. */
	int DOOR = 32;
	/** With {@link #BREAK}: nothing to break, only a door, trapdoor or gate to open. An ordinary way, a little dear ({@link PathSearch#HINGE_COST}). */
	int HINGE = 64;
	/** The body's place in a partly filled cell (an index into {@link FlightSize#anchors}). */
	int ANCHOR_SHIFT = 8, ANCHOR_MASK = 0xF << ANCHOR_SHIFT;
	/** How dear the cell is to fly through, in sixteenths (16 = plain air). */
	int COST_SHIFT = 12, COST_MASK = 0x3FF << COST_SHIFT;

	int info(int x, int y, int z);

	/** Can the body go straight from one open cell to a face neighbour? Only asked when one of the two is not {@link #PLAIN}. */
	boolean link(int x, int y, int z, int nx, int ny, int nz);

	static int open(float cost, int flags) {
		return OPEN | flags | Math.min(0x3FF, Math.max(16, Math.round(cost * 16f))) << COST_SHIFT;
	}

	static int kind(int info) {
		return info & KIND;
	}

	static float cost(int info) {
		return ((info & COST_MASK) >>> COST_SHIFT) / 16f;
	}

	// ------------------------------------------------------------------ cells packed in a long (x, z 26 bits, y 12)

	static long pack(int x, int y, int z) {
		return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | (long) y & 0xFFFL;
	}

	static int x(long c) {
		return (int) (c >> 38);
	}

	static int y(long c) {
		return (int) (c << 52 >> 52);
	}

	static int z(long c) {
		return (int) (c << 26 >> 38);
	}
}
