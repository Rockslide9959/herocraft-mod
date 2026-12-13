package com.projecthero.mod.space.viltrum;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.18.7 Planet Viltrum's ground, as plain Java (no world access), so it is testable and the chunk generator only writes it out.
 * Deterministic from the world seed.
 *
 * <pre>
 *   plains    red sand over red sandstone over dark stone (blackstone, deepslate, basalt), Y ~70-86, basalt hoodoos
 *   mesas     terraced 7-block steps up to ~44 high, banded red / brown / black terracotta, red sand on top
 *   canyons   winding rifts up to ~42 deep with stepped dark-stone walls, crimson nylium and roots on the floor; smaller ~18-deep side rifts
 *   sites     the landing yard, the Imperial Arena and every city sit on flat ground (mesas and canyons fade out round them)
 * </pre>
 * The cities themselves and the arena are drawn on top by {@link ViltrumCityBuilder} and {@link ViltrumArenaBuilder}.
 */
public final class ViltrumTerrain {
	public static final int BEDROCK_LAYERS = 3;
	public static final double CANYON_WIDTH = 0.055, CANYON_DEPTH = 42, TRIB_WIDTH = 0.04, TRIB_DEPTH = 18, MESA_STEP = 7;
	public static final int HOODOO_CELL = 40;

	/** A city: centre column, the ground it stands on (top block Y), its own seed. */
	public record City(int x, int z, int y, long seed) {
	}

	/** What the block choice needs about one column. */
	public static final class Column {
		public int top;
		public double plains, mesa, canyon, site;
		/** 0 open land, 1 arena, 2 yard, 3 city. */
		public int kind;
		public boolean road;
	}

	private final long seed;
	private final SimplexNoise base, detail, detail2, mesaN, canyonN, tribN, warpA, warpB, patch;

	public ViltrumTerrain(long seed) {
		this.seed = seed;
		base = noise(0x51A7E1L);
		detail = noise(0x2D3E4FL);
		detail2 = noise(0x7788AAL);
		mesaN = noise(0x3E5A11L);
		canyonN = noise(0xCA2109L);
		tribN = noise(0x7B1B07L);
		warpA = noise(0x0A0A01L);
		warpB = noise(0x0B0B02L);
		patch = noise(0x9A7C40L);
	}

	private SimplexNoise noise(long salt) {
		return new SimplexNoise(RandomSource.create(seed ^ salt ^ 0x5617E5L));
	}

	public long seed() {
		return seed;
	}

	private static double fbm(SimplexNoise n, double x, double z, int octaves) {
		double sum = 0, amp = 1, norm = 0, f = 1;
		for (int o = 0; o < octaves; o++) {
			sum += amp * n.getValue(x * f + o * 31.7, z * f - o * 17.3);
			norm += amp;
			amp *= 0.5;
			f *= 2;
		}
		return sum / norm;
	}

	public double hash(long x, long z, long salt) {
		return ViltrumPlan.hash(seed, x, z, salt);
	}

	private double hash3(int x, int y, int z, long salt) {
		return ViltrumPlan.hash(seed, x * 31L + y, z * 17L - y * 7L, salt);
	}

	/** Flat steps with steep risers. */
	static double terrace(double v, double step) {
		double fl = Math.floor(v / step) * step;
		return fl + step * ViltrumPlan.smooth(0.72, 1, (v - fl) / step);
	}

	/** The plains' own height (no mesas, canyons or sites). */
	public double plains(int x, int z) {
		return 77 + 7 * fbm(base, x / 240.0, z / 240.0, 4) + 2.2 * fbm(detail, x / 38.0, z / 38.0, 2);
	}

	// ---------------------------------------------------------------- cities

	/** The city of grid cell (i, j), or null. */
	public City city(long i, long j) {
		if (hash(i, j, 1) > ViltrumPlan.CITY_CHANCE) {
			return null;
		}
		int cell = ViltrumPlan.CITY_CELL;
		int x = (int) Math.floor((i + 0.22 + 0.56 * hash(i, j, 2)) * cell), z = (int) Math.floor((j + 0.22 + 0.56 * hash(i, j, 3)) * cell);
		if (ViltrumPlan.arenaDistance(x, z) < ViltrumPlan.CITY_CLEAR_ARENA || Math.hypot(x - ViltrumPlan.YARD_X, z - ViltrumPlan.YARD_Z) < ViltrumPlan.CITY_CLEAR_YARD) {
			return null;
		}
		int y = (int) Math.round(Math.max(72, Math.min(88, plains(x, z))));
		return new City(x, z, y, seed ^ (i * 0x9E3779B97F4A7C15L) ^ (j * 0xC2B2AE3D27D4EB4FL));
	}

	/** Every city whose centre is within {@code reach} of (x, z). */
	public List<City> citiesNear(int x, int z, int reach) {
		List<City> out = new ArrayList<>();
		int cell = ViltrumPlan.CITY_CELL;
		for (long i = Math.floorDiv(x - reach, cell); i <= Math.floorDiv(x + reach, cell); i++) {
			for (long j = Math.floorDiv(z - reach, cell); j <= Math.floorDiv(z + reach, cell); j++) {
				City c = city(i, j);
				if (c != null && Math.hypot(c.x() - x, c.z() - z) <= reach) {
					out.add(c);
				}
			}
		}
		return out;
	}

	/** The nearest city centre to (x, z) within {@code reach}, or null. */
	public City nearestCity(int x, int z, int reach) {
		City best = null;
		double bd = Double.MAX_VALUE;
		for (City c : citiesNear(x, z, reach)) {
			double d = Math.hypot(c.x() - x, c.z() - z);
			if (d < bd) {
				bd = d;
				best = c;
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- shape

	public int surfaceHeight(int x, int z) {
		return column(x, z).top;
	}

	public Column column(int x, int z) {
		Column c = new Column();
		double plains = plains(x, z);
		c.plains = plains;
		double wx = x + 70 * fbm(warpA, x / 300.0, z / 300.0, 2), wz = z + 70 * fbm(warpB, x / 300.0, z / 300.0, 2);
		double m = ViltrumPlan.smooth(0.12, 0.30, fbm(mesaN, wx / 460.0, wz / 460.0, 3));
		double mesaH = m > 0 ? terrace(m * (30 + 14 * fbm(detail2, x / 120.0, z / 120.0, 2)), MESA_STEP) : 0;
		double r = Math.abs(fbm(canyonN, wx / 760.0, wz / 760.0, 3));
		double cn = r < CANYON_WIDTH ? 1 - r / CANYON_WIDTH : 0;
		double r2 = Math.abs(fbm(tribN, wx / 300.0, wz / 300.0, 2));
		double tn = r2 < TRIB_WIDTH ? 1 - r2 / TRIB_WIDTH : 0;
		double depth = 0;
		if (cn > 0) {
			double d = CANYON_DEPTH * Math.pow(cn, 0.55);
			double fl = Math.floor(d / 6) * 6;
			depth = fl + (d - fl) * 0.25; // stepped walls
		}
		if (tn > 0) {
			depth = Math.max(depth, TRIB_DEPTH * Math.pow(tn, 0.6));
		}
		c.mesa = m;
		c.canyon = Math.max(cn, tn * 0.6);
		double h = plains + mesaH - depth;
		// the sites: flat ground
		double w = 0, sy = 0;
		int kind = 0;
		double da = ViltrumPlan.arenaDistance(x, z);
		if (da < ViltrumPlan.ARENA_BLEND) {
			double k = 1 - ViltrumPlan.smooth(ViltrumPlan.ARENA_FLAT, ViltrumPlan.ARENA_BLEND, da);
			if (k > w) {
				w = k;
				sy = ViltrumPlan.GROUND_Y;
				kind = 1;
			}
		}
		double dy = Math.hypot(x - ViltrumPlan.YARD_X, z - ViltrumPlan.YARD_Z);
		if (dy < ViltrumPlan.YARD_BLEND) {
			double k = 1 - ViltrumPlan.smooth(ViltrumPlan.YARD_FLAT, ViltrumPlan.YARD_BLEND, dy);
			if (k > w) {
				w = k;
				sy = ViltrumPlan.YARD_Y;
				kind = 2;
			}
		}
		if (ViltrumPlan.onRoad(x, z) || Math.abs(x - ViltrumPlan.ARENA_X) <= ViltrumPlan.ROAD_HALF + 10 && z > ViltrumPlan.ROAD_FROM_Z && z < ViltrumPlan.ROAD_TO_Z) {
			// the road runs level from the yard to the arena; the land beside it slopes down to it
			double side = Math.abs(x - ViltrumPlan.ARENA_X);
			double k = 1 - ViltrumPlan.smooth(ViltrumPlan.ROAD_HALF + 1, ViltrumPlan.ROAD_HALF + 10, side);
			if (k > w) {
				w = k;
				sy = ViltrumPlan.GROUND_Y;
				kind = 2;
			}
			c.road = ViltrumPlan.onRoad(x, z);
		}
		for (City city : citiesNear(x, z, ViltrumPlan.CITY_BLEND)) {
			double d = Math.hypot(x - city.x(), z - city.z());
			double k = 1 - ViltrumPlan.smooth(ViltrumPlan.CITY_FLAT, ViltrumPlan.CITY_BLEND, d);
			if (k > w) {
				w = k;
				sy = city.y();
				kind = 3;
			}
		}
		if (w > 0) {
			h = h + (sy - h) * w;
			c.canyon *= 1 - w;
			c.mesa *= 1 - w;
		}
		c.site = w;
		c.kind = w > 0.5 ? kind : 0;
		c.top = (int) Math.floor(w >= 0.999 ? sy : h);
		return c;
	}

	// ---------------------------------------------------------------- blocks

	private static final BlockState[] STRATA = {
			Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.TERRACOTTA.defaultBlockState(),
			Blocks.BROWN_TERRACOTTA.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.BLACK_TERRACOTTA.defaultBlockState(),
			Blocks.RED_SANDSTONE.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.GRAY_TERRACOTTA.defaultBlockState() };

	/** The block at (x, y, z) in column {@code c} (air above its top is left to the caller). {@code minY}: the dimension's bottom. */
	public BlockState blockAt(int x, int y, int z, Column c, int minY) {
		if (y < minY + BEDROCK_LAYERS && (y == minY || hash3(x, y, z, 99) < 0.5)) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		int depth = c.top - y;
		if (depth == 0) {
			if (c.road) {
				return hash3(x, y, z, 5) < 0.12 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
						: hash3(x, y, z, 6) < 0.06 ? Blocks.RED_SAND.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
			}
			if (c.canyon > 0.35 && fbm(patch, x / 14.0, z / 14.0, 2) > 0.05) {
				return Blocks.CRIMSON_NYLIUM.defaultBlockState();
			}
			if (c.kind == 0 && c.mesa < 0.3 && fbm(patch, x / 60.0, z / 60.0, 2) > 0.38) {
				return Blocks.RED_TERRACOTTA.defaultBlockState(); // dusty hardpan
			}
			return Blocks.RED_SAND.defaultBlockState();
		}
		if (y > c.plains + 0.5 && c.mesa > 0) {
			int band = Math.floorMod((int) Math.floor((y + 3 * fbm(patch, x / 90.0, z / 90.0, 1)) / 3), STRATA.length);
			return STRATA[band];
		}
		if (depth <= 3 && c.canyon < 0.2) {
			return Blocks.RED_SANDSTONE.defaultBlockState();
		}
		return dark(x, y, z);
	}

	/** The dark stone under everything, with its ores. */
	BlockState dark(int x, int y, int z) {
		double ore = hash3(x, y, z, 31);
		if (ore < 0.012) {
			return Blocks.DEEPSLATE_IRON_ORE.defaultBlockState();
		}
		if (ore < 0.018) {
			return Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState();
		}
		if (ore < 0.026) {
			return Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState();
		}
		if (y < 40 && ore < 0.0268) {
			return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
		}
		int band = Math.floorMod(y, 11);
		if (band == 0 && y > 20) {
			return Blocks.RED_TERRACOTTA.defaultBlockState(); // a red seam in the canyon walls
		}
		double k = ViltrumPlan.hash(seed, x >> 2, (z >> 2) * 131L + (y >> 2), 41);
		if (y < 0) {
			return k < 0.75 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
		}
		return k < 0.58 ? Blocks.BLACKSTONE.defaultBlockState() : k < 0.85 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.BASALT.defaultBlockState();
	}

	/**
	 * A basalt hoodoo standing in the 40-block cell (i, j): {x, z, height, half-width}, or null. Never on sites, mesas or in canyons.
	 */
	public int[] hoodoo(long i, long j) {
		if (hash(i, j, 61) > 0.16) {
			return null;
		}
		int x = (int) ((i + 0.2 + 0.6 * hash(i, j, 62)) * HOODOO_CELL), z = (int) ((j + 0.2 + 0.6 * hash(i, j, 63)) * HOODOO_CELL);
		Column c = column(x, z);
		if (c.site > 0.02 || c.mesa > 0.05 || c.canyon > 0.05) {
			return null;
		}
		return new int[] { x, z, 5 + (int) (hash(i, j, 64) * 11), hash(i, j, 65) < 0.4 ? 1 : 0, c.top };
	}
}
