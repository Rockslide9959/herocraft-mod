package com.projecthero.mod.space.viltrum;

/**
 * v0.18.7 Planet Viltrum: where the fixed places are (pure numbers, see docs/VILTRUM_PLANET_REFERENCE.md).
 *
 * <pre>
 *   Landing yard     centre (0, 0), flat at Y 80 out to r 62 (the rocket looks for a spot from (40, 40))
 *   Imperial Arena   centre (0, -360), ground Y 80, raised floor top Y 83, 124 across; a paved road runs from its south gate to the yard
 *   Cities           one chance per 600-block cell, never within 330 of the arena or 260 of the yard; flat out to r 82
 * </pre>
 */
public final class ViltrumPlan {
	/** The Imperial Arena: centre column, the ground round it, the top of the raised fighting floor. */
	public static final int ARENA_X = 0, ARENA_Z = -360, GROUND_Y = 80, FLOOR_Y = 83;
	/** The arena's outer radius (buttresses), the flat ground round it and where that ground blends back into the land. */
	public static final int ARENA_RADIUS = 62, ARENA_FLAT = 80, ARENA_BLEND = 150;
	/** The landing yard round the origin. */
	public static final int YARD_X = 0, YARD_Z = 0, YARD_Y = 80, YARD_FLAT = 62, YARD_BLEND = 115;
	/** The road from the yard to the arena's south gate: |x| <= ROAD_HALF, z from ROAD_FROM_Z to ROAD_TO_Z. */
	public static final int ROAD_HALF = 3, ROAD_FROM_Z = ARENA_Z + ARENA_RADIUS - 2, ROAD_TO_Z = -26;
	/** Cities: the grid cell, the chance one stands in a cell, the walled radius, the flat ground and its blend. */
	public static final int CITY_CELL = 600, CITY_RADIUS = 74, CITY_FLAT = 84, CITY_BLEND = 140;
	public static final double CITY_CHANCE = 0.75;
	public static final int CITY_CLEAR_ARENA = 330, CITY_CLEAR_YARD = 260;

	private ViltrumPlan() {
	}

	/** Horizontal distance from (x, z) to the arena's centre column. */
	public static double arenaDistance(double x, double z) {
		return Math.hypot(x - ARENA_X, z - ARENA_Z);
	}

	public static boolean onRoad(int x, int z) {
		return Math.abs(x - ARENA_X) <= ROAD_HALF && z >= ROAD_FROM_Z && z <= ROAD_TO_Z;
	}

	/** A stable 0..1 hash. */
	public static double hash(long seed, long x, long z, long salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	public static double smooth(double e0, double e1, double x) {
		double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return t * t * (3 - 2 * t);
	}
}
