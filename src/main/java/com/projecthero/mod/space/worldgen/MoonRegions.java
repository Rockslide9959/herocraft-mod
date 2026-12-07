package com.projecthero.mod.space.worldgen;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.world.level.levelgen.RandomState;

/**
 * v0.18.2 Moon update: where the Moon's two new biomes and the Maws are, as pure hashes of the terrain seed (no noise, no world).
 *
 * <p>The Moon is cut into {@link #CELL}-block cells. Every cell has one Shadow Craters basin and one Silver Dunes sea in opposite
 * quarters, so both are always within about a kilometre and never come as slivers; {@link PlanetTerrain} roughens their edges.
 * One basin in every {@link #MAW_GROUP} x {@link #MAW_GROUP} cells is a big one with <b>the Maw</b> at its centre.
 */
public final class MoonRegions {
	public static final int CELL = 1700;
	public static final int MAW_GROUP = 2;

	/** The Maw's floor: its top solid block. The marker stands on it. */
	public static final int MAW_FLOOR = -8;
	/** The ground round the Maw, and the top of its raised lip. */
	public static final int MAW_GROUND = 65, MAW_LIP = 73;
	/** No boulders, needles or craters closer than this to a Maw's centre. */
	public static final int MAW_CLEAR = 125;
	/** Half the Maw's bounding box (the pit, its lip and the fangs). */
	public static final int MAW_HALF = 72;
	public static final int MAW_TOP = 96;

	/** A round region: centre and radius. */
	public record Region(double x, double z, double r) {
		public double distance(double px, double pz) {
			return Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
		}
	}

	private MoonRegions() {
	}

	/** The terrain seed of a planet in a world (what {@link PlanetChunkGenerator} builds its terrain with). */
	public static long terrainSeed(RandomState rs, PlanetTerrain.Planet planet) {
		return rs.getOrCreateRandomFactory(ProjectHeroMod.id("space_terrain_" + planet.id)).at(0, 0, 0).nextLong();
	}

	static double hash(long seed, long x, long z, long salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	private static int quarter(long seed, long i, long j) {
		return (int) (hash(seed, i, j, 201) * 4) & 3;
	}

	private static double centre(long cell, boolean high, double jitter) {
		return (cell + (high ? 0.75 : 0.25) + (jitter - 0.5) * 0.14) * CELL;
	}

	/** The Shadow Craters basin of cell (i, j). A Maw's basin is centred on a chunk's middle. */
	public static Region shadow(long seed, long i, long j) {
		int q = quarter(seed, i, j);
		double x = centre(i, (q & 1) != 0, hash(seed, i, j, 202)), z = centre(j, (q & 2) != 0, hash(seed, i, j, 203));
		if (hasMaw(seed, i, j)) {
			return new Region(Math.floor(x / 16) * 16 + 8, Math.floor(z / 16) * 16 + 8, 400 + 60 * hash(seed, i, j, 204));
		}
		return new Region(x, z, 260 + 130 * hash(seed, i, j, 204));
	}

	/** The Silver Dunes sea of cell (i, j). */
	public static Region dunes(long seed, long i, long j) {
		int q = quarter(seed, i, j) ^ 3;
		return new Region(centre(i, (q & 1) != 0, hash(seed, i, j, 205)), centre(j, (q & 2) != 0, hash(seed, i, j, 206)),
				360 + 170 * hash(seed, i, j, 207));
	}

	/** Whether cell (i, j)'s basin holds a Maw (exactly one cell of every group does). */
	public static boolean hasMaw(long seed, long i, long j) {
		long gi = Math.floorDiv(i, (long) MAW_GROUP), gj = Math.floorDiv(j, (long) MAW_GROUP);
		int pick = (int) (hash(seed, gi, gj, 211) * MAW_GROUP * MAW_GROUP);
		return Math.floorMod(i, (long) MAW_GROUP) + Math.floorMod(j, (long) MAW_GROUP) * MAW_GROUP == pick;
	}

	/** The Maw of cell group (gi, gj): block {x, z} of its centre column. */
	public static int[] maw(long seed, long gi, long gj) {
		for (long i = gi * MAW_GROUP; i < (gi + 1) * MAW_GROUP; i++) {
			for (long j = gj * MAW_GROUP; j < (gj + 1) * MAW_GROUP; j++) {
				if (hasMaw(seed, i, j)) {
					Region r = shadow(seed, i, j);
					return new int[] { (int) r.x, (int) r.z };
				}
			}
		}
		throw new IllegalStateException("no Maw in group " + gi + ", " + gj);
	}

	/** The cell group block coordinate {@code x} is in. */
	public static long group(int x) {
		return Math.floorDiv((long) x, (long) CELL * MAW_GROUP);
	}

	/** The nearest Maw's centre column to (x, z), as {x, z}. */
	public static int[] nearestMaw(long seed, int x, int z) {
		int[] best = null;
		double bd = Double.MAX_VALUE;
		for (long gi = group(x) - 1; gi <= group(x) + 1; gi++) {
			for (long gj = group(z) - 1; gj <= group(z) + 1; gj++) {
				int[] m = maw(seed, gi, gj);
				double d = Math.hypot(m[0] - (double) x, m[1] - (double) z);
				if (d < bd) {
					bd = d;
					best = m;
				}
			}
		}
		return best;
	}

	/** Blocks from (x, z) to the nearest Maw's centre. Moon villages keep at least {@link #MAW_CLEAR} + their own half-size away. */
	public static double mawDistance(long seed, int x, int z) {
		int[] m = nearestMaw(seed, x, z);
		return Math.hypot(m[0] - (double) x, m[1] - (double) z);
	}
}
