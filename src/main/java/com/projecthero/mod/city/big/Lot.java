package com.projecthero.mod.city.big;

/**
 * One building (or yard, plaza, field...) of a big City, in plan coordinates: its corner {@code (u, v)}, its size
 * across the street front ({@code w}) and away from it ({@code d}), and which way it faces.
 *
 * @param type    the building's id in {@link Buildings}
 * @param facing  0 south, 1 west, 2 north, 3 east: the side with the street (0 is how a building is drawn)
 * @param floors  storeys, where the type uses them
 * @param level   the ground's height here
 * @param seed    decides the look and the furniture
 * @param open    which sides are free-standing (1 left, 2 right, seen from the street)
 */
public record Lot(String type, int u, int v, int w, int d, int facing, int floors, int level, long seed, int open) {
	/** Size along x. */
	public int sizeU() {
		return (facing & 1) == 0 ? w : d;
	}

	/** Size along z. */
	public int sizeV() {
		return (facing & 1) == 0 ? d : w;
	}

	public int maxU() {
		return u + sizeU() - 1;
	}

	public int maxV() {
		return v + sizeV() - 1;
	}

	public boolean contains(int pu, int pv) {
		return pu >= u && pv >= v && pu <= maxU() && pv <= maxV();
	}

	/** Plan x of the building's own column {@code (x, z)} (front at z = d - 1). */
	public int toU(int x, int z) {
		return switch (facing) {
			case 1 -> u + d - 1 - z;
			case 2 -> u + w - 1 - x;
			case 3 -> u + z;
			default -> u + x;
		};
	}

	public int toV(int x, int z) {
		return switch (facing) {
			case 1 -> v + x;
			case 2 -> v + d - 1 - z;
			case 3 -> v + w - 1 - x;
			default -> v + z;
		};
	}

	/** The building's own x of plan column {@code (pu, pv)}. */
	public int toX(int pu, int pv) {
		return switch (facing) {
			case 1 -> pv - v;
			case 2 -> u + w - 1 - pu;
			case 3 -> v + w - 1 - pv;
			default -> pu - u;
		};
	}

	public int toZ(int pu, int pv) {
		return switch (facing) {
			case 1 -> u + d - 1 - pu;
			case 2 -> v + d - 1 - pv;
			case 3 -> pu - u;
			default -> pv - v;
		};
	}
}
