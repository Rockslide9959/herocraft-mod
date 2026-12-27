package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

/**
 * Looks for the best place for a big City inside one cell of the map. Only a few spots in a hundred are flat and dry
 * enough for 600 blocks of city, so instead of one throw of the dice per cell it compares many, with a cheap estimate of
 * the ground (about 15 microseconds a sample; asking the game for the exact height takes 5 milliseconds).
 */
public final class SiteFinder {
	@FunctionalInterface
	public interface BiomeTest {
		boolean ok(int x, int z);
	}

	/** One possible centre (chunk corner) and how bad it is (0 is perfect). */
	public record Site(int x, int z, double fault) {
	}

	/** Sites worse than this are never used. */
	public static final double WORST = 40;
	private static final int TRIES = 110;
	private static final int GRID = 4;

	private SiteFinder() {
	}

	/** Every usable site in the square {@code (x0, z0)} + {@code span}, best first. */
	public static List<Site> search(long seed, int x0, int z0, int span, int size, BiomeTest biome, Terrain.Heights heights) {
		Rng rng = Rng.of(seed, x0, z0);
		List<Site> out = new ArrayList<>();
		for (int i = 0; i < TRIES; i++) {
			int x = x0 + rng.below(span) & -16;
			int z = z0 + rng.below(span) & -16;
			if (!biome.ok(x, z)) {
				continue;
			}
			double f = fault(x, z, size, heights);
			if (f <= WORST) {
				out.add(new Site(x, z, f));
				if (f < 6) {
					break;
				}
			}
		}
		out.sort(java.util.Comparator.comparingDouble(Site::fault));
		return out;
	}

	/** How badly a site suits a City: hills cost a little, water a little up to a river's worth and then a lot. */
	public static double fault(int cx, int cz, int size, Terrain.Heights heights) {
		int step = size / 2 / GRID;
		int n = GRID * 2 + 1;
		double[] h = new double[n * n];
		int wet = 0;
		int k = 0;
		// the middle first: most bad sites show there
		for (int j = 0; j < n; j++) {
			int v = (j + GRID) % n - GRID;
			for (int i = 0; i < n; i++) {
				int u = (i + GRID) % n - GRID;
				double t = heights.at(cx + u * step, cz + v * step);
				h[k++] = t;
				boolean water = t < Terrain.SEA - 1;
				if (water) {
					wet++;
					if (Math.abs(u) <= 1 && Math.abs(v) <= 1 && t < Terrain.SEA - 9 || wet * 100 > 30 * n * n) {
						return 999;
					}
				} else if (t > 125) {
					return 999;
				}
			}
		}
		// how far the land strays from its middle height, leaving out the water
		double[] land = java.util.Arrays.stream(h).filter(t -> t >= Terrain.SEA - 1).sorted().toArray();
		if (land.length < 10) {
			return 999;
		}
		double spread = land[(int) (land.length * 0.93)] - land[(int) (land.length * 0.07)];
		double share = wet * 100.0 / (n * n);
		return Math.max(0, spread - 6) * 1.1 + (share <= 12 ? 0 : (share - 12) * 1.6);
	}
}
