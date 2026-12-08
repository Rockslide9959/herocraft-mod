package com.projecthero.mod.space.worldgen;

import java.util.function.Consumer;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.surface.MarsGround;
import com.projecthero.mod.space.mars.surface.MarsMap;
import com.projecthero.mod.space.mars.surface.MarsOldGround;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.17.7 space travel: the surface shape and the blocks of each planet, as plain Java (no world access), so it is testable and
 * the chunk generator only writes it out. Every number here is a knob. Deterministic from the world seed.
 *
 * <pre>
 *   Moon      grey regolith highlands (Y ~72 +- 11) and dark maria plains of moon rock (lower, flatter, Helium-3 2-12 down).
 *             Three crater sizes: small bowls every ~80 blocks, medium every ~420, and big complex craters every ~1300
 *             (r 110-190: a flat floor, terraced walls, a central peak cluster). Bright regolith ejecta round the rims of
 *             craters on the maria, bare rock crater walls, sinuous rilles (collapsed lava channels, ~10 deep) winding
 *             through the maria, and boulder fields thickest on the ejecta ({@link #boulders}). Patches of andesite /
 *             tuff / smooth basalt break up the grey. v0.18.2: Silver Dunes (moon powder dunes with a steep lee side, small
 *             impact pits of moon glass) and Shadow Craters (a ridge-walled basin of sharp black craters and needles with
 *             frost and blue crystals, kept dark by a {@link #VEIL_Y shadow veil}); their places are {@link MoonRegions}, and
 *             some basins hold the Maw ({@link MoonMaw}).
 *   Mars      red sand plains with dunes, terraced mesas, a Valles-style rift canyon network (main rifts ~46 deep with
 *             stepped walls showing terracotta strata, a sandy floor; narrower side canyons ~20 deep), polar ice caps at
 *             |Z| > ~900 (snow over packed ice, raised up to ~11), caves below Y 52 (tunnels + big caverns below Y 36)
 *             lined with Ares Crystal ore and glowing Ares Crystal clusters on their floors, scattered boulders. v0.18.2: the Crimson
 *             Dunes, Olympus, the Crystal Canyons and the city plateaus ({@link MarsGround}).
 *   Icy moon  cryo ice plains over packed ice, crevasses up to 24 deep, ice spires (14-44 tall, banded blue / packed
 *             ice), and geyser fields: frosty plains dotted with small mounds, each with a Cryo Geyser vent on top.
 * </pre>
 * Biome variants ({@link Variant}) follow the same masks, so the biome source ({@link PlanetBiomeSource}) agrees with the
 * ground.
 */
public final class PlanetTerrain {
	public enum Planet {
		MOON("moon"), MARS("mars"), ICY_MOON("icy_moon");

		public final String id;

		Planet(String id) {
			this.id = id;
		}

		public static Planet byId(String id) {
			for (Planet p : values()) {
				if (p.id.equals(id)) {
					return p;
				}
			}
			return MOON;
		}
	}

	/** The biome variants; {@link #biome} is the biome id's path (namespace projecthero). */
	public enum Variant {
		MOON_HIGHLANDS("moon"), MOON_DUNES("moon_dunes"), MOON_MARIA("moon_maria"), MOON_SHADOW("moon_shadow"),
		MARS_PLAINS("mars"), MARS_CANYON("mars_canyon"), MARS_POLAR("mars_polar"), MARS_DUNES("mars_dunes"), MARS_OLYMPUS("mars_olympus"),
		MARS_CRYSTAL("mars_crystal"),
		ICY_PLAINS("icy_moon"), ICY_GEYSER_FIELDS("icy_geyser_fields");

		public final String biome;

		Variant(String biome) {
			this.biome = biome;
		}
	}

	/** Everything the block choice needs about one column, computed once per column. */
	public static final class Column {
		public double height;
		public Variant variant;
		// Moon
		public double maria, wall, ejecta, rille;
		/** v0.18.2: Silver Dunes and Shadow Craters 0..1, how deep in an impact-glass pit (0 = not), a crater floor's frost 0..1. */
		public double dunes, shadow, glass, frost;
		/** v0.18.2: how many glass / needle blocks stand on the ground here, and the Maw this column belongs to ({x, z} or null). */
		public int spike;
		public int[] maw;
		// Mars
		public double mesa, canyon, polar;
		/**
		 * v0.18.2 (see MarsGround): how fresh the ground is (0 = a chunk from before the update), the new places 0..1, the still land round a
		 * city, the distance up Olympus, the distance from a crystal canyon's middle (1 = its rim) and the path up.
		 */
		public double fresh = 1, olympus, crystal, duneSea, plateau, calm, coneDistance, rift = 9, path;
		public MarsMap.Spot cone, city;
		public long cell;
		public boolean lava;
		// icy moon
		public double crevasse, spire, field, mound;
		public boolean vent;

		public int top() {
			return (int) Math.floor(height);
		}
	}

	/** A boulder: an ellipsoid centre, radii, block, salt. */
	public record Boulder(double x, double y, double z, double rx, double ry, double rz, BlockState block, long salt) {
		/** Whether (bx, by, bz) is inside (with a hashed rough edge). */
		public boolean contains(PlanetTerrain t, int bx, int by, int bz) {
			double dx = (bx + 0.5 - x) / rx, dy = (by + 0.5 - y) / ry, dz = (bz + 0.5 - z) / rz;
			return dx * dx + dy * dy + dz * dz < 1 + 0.35 * (t.hash3(bx, by, bz, salt) - 0.5);
		}
	}

	public static final int BEDROCK_LAYERS = 3;

	// Moon
	public static final int BOULDER_CELL = 11;
	public static final double RILLE_WIDTH = 0.022, RILLE_DEPTH = 10;
	/** v0.18.2: the invisible layer over the Shadow Craters that keeps the sun out ({@code shadow_veil}). */
	public static final int VEIL_Y = 144;
	public static final int POWDER_DEPTH = 4, GLASS_CELL = 58, NEEDLE_CELL = 38;
	// Mars
	public static final double CANYON_WIDTH = 0.06, CANYON_DEPTH = 46, TRIB_WIDTH = 0.045, TRIB_DEPTH = 20;
	public static final double POLAR_START = 880, POLAR_FULL = 1120;
	public static final int CAVE_TOP = 52;
	// icy moon
	public static final int SPIRE_CELL = 52, GEYSER_CELL = 30;

	private final Planet planet;
	private final long seed;
	private final SimplexNoise base, detail, region, shape;
	private final MarsGround mars;
	private final SimplexNoise rilleN, warpA, warpB, canyonN, tribN, polarN, cave1, cave2, cavern, patch, field;

	public PlanetTerrain(Planet planet, long seed) {
		this(planet, seed, MarsOldGround.NONE);
	}

	/** {@code old}: the Mars chunks from before v0.18.2, which keep their ground. */
	public PlanetTerrain(Planet planet, long seed, MarsOldGround old) {
		this.planet = planet;
		this.seed = seed;
		this.base = new SimplexNoise(RandomSource.create(seed ^ 0x51A7E1L));
		this.detail = new SimplexNoise(RandomSource.create(seed ^ 0x2D3E4FL));
		this.region = new SimplexNoise(RandomSource.create(seed ^ 0x7788AAL));
		this.shape = new SimplexNoise(RandomSource.create(seed ^ 0x1234ABL));
		this.rilleN = new SimplexNoise(RandomSource.create(seed ^ 0x3F11E5L));
		this.warpA = new SimplexNoise(RandomSource.create(seed ^ 0x0A0A01L));
		this.warpB = new SimplexNoise(RandomSource.create(seed ^ 0x0B0B02L));
		this.canyonN = new SimplexNoise(RandomSource.create(seed ^ 0xCA2109L));
		this.tribN = new SimplexNoise(RandomSource.create(seed ^ 0x7B1B07L));
		this.polarN = new SimplexNoise(RandomSource.create(seed ^ 0x9014A5L));
		this.cave1 = new SimplexNoise(RandomSource.create(seed ^ 0xCA7E01L));
		this.cave2 = new SimplexNoise(RandomSource.create(seed ^ 0xCA7E02L));
		this.cavern = new SimplexNoise(RandomSource.create(seed ^ 0xCA7E03L));
		this.patch = new SimplexNoise(RandomSource.create(seed ^ 0x9A7C40L));
		this.field = new SimplexNoise(RandomSource.create(seed ^ 0xF1E1D0L));
		this.mars = planet == Planet.MARS ? new MarsGround(this, seed, old) : null;
	}

	/** v0.18.2: Mars's new places (null on the other planets). */
	public MarsGround mars() {
		return mars;
	}

	public Planet planet() {
		return planet;
	}

	// ---------------------------------------------------------------- noise helpers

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

	static double smooth(double e0, double e1, double x) {
		double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return t * t * (3 - 2 * t);
	}

	/** A stable 0..1 hash of a cell (and a salt). */
	public double hash(long x, long z, long salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** A stable 0..1 hash of a block (ore rolls). */
	public double hash3(int x, int y, int z, long salt) {
		return hash(x * 31L + y * 1_000_003L, z, salt);
	}

	// ---------------------------------------------------------------- masks (cheap; the biome source uses these)

	/** 0..1: how much (x, z) is a dark mare plain (Moon only). */
	public double maria(int x, int z) {
		return smooth(0.15, 0.45, fbm(region, x / 700.0, z / 700.0, 3));
	}

	/** The edge roughening shared by the dunes and the shadow basins, in blocks. */
	private double edge(int x, int z) {
		return 95 * fbm(warpB, x / 270.0 + 50, z / 270.0, 2) + 18 * fbm(detail, x / 55.0, z / 55.0, 2);
	}

	/** 0..1: how much (x, z) is in the Silver Dunes, before the Shadow Craters take their share (Moon only). */
	public double dunes(int x, int z) {
		return region(x, z, false, 38);
	}

	/** 0..1: how much (x, z) is in a Shadow Craters basin (Moon only). */
	public double shadow(int x, int z) {
		return region(x, z, true, 30);
	}

	private double region(int x, int z, boolean shadow, double blend) {
		long i = Math.floorDiv(x, MoonRegions.CELL), j = Math.floorDiv(z, MoonRegions.CELL);
		double in = -1e9; // blocks inside the nearest region's plain circle
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				MoonRegions.Region r = shadow ? MoonRegions.shadow(seed, a, b) : MoonRegions.dunes(seed, a, b);
				in = Math.max(in, r.r() - r.distance(x, z));
			}
		}
		return in < -155 ? 0 : in > 155 ? 1 : smooth(-blend, blend, in + edge(x, z));
	}

	private static Variant moonVariant(double shadow, double dunes, double maria) {
		return shadow > 0.5 ? Variant.MOON_SHADOW : dunes > 0.5 ? Variant.MOON_DUNES : maria > 0.5 ? Variant.MOON_MARIA : Variant.MOON_HIGHLANDS;
	}

	/** Roughness for the Maw's walls. */
	double wallNoise(double x, double y, double z) {
		return shape.getValue(x, y, z);
	}

	public long seed() {
		return seed;
	}

	/** 0..1: how far (x, z) is up a mesa (Mars only). */
	public double mesa(int x, int z) {
		return smooth(0.32, 0.40, fbm(region, x / 340.0, z / 340.0, 3));
	}

	/** 0..1: how deep a crevasse cuts at (x, z) (icy moon only). */
	public double crevasse(int x, int z) {
		double r = Math.abs(fbm(region, x / 220.0, z / 220.0, 2));
		return r < 0.035 ? 1 - r / 0.035 : 0;
	}

	/** 0..1: the Moon's rille channel at (x, z) (1 = the channel floor). */
	public double rille(int x, int z) {
		double wx = x + 90 * fbm(warpA, x / 300.0, z / 300.0, 2), wz = z + 90 * fbm(warpB, x / 300.0, z / 300.0, 2);
		double n = Math.abs(fbm(rilleN, wx / 650.0, wz / 650.0, 2));
		if (n >= RILLE_WIDTH) {
			return 0;
		}
		double t = n / RILLE_WIDTH;
		return Math.min(1, (1 - t * t) * 1.6);
	}

	/** 0..1: the Mars canyon depth factor at (x, z) (1 = the floor of a main rift). Returns the depth in blocks via {@link #canyonDepth}. */
	public double canyon(int x, int z) {
		return canyonDepth(x, z) / CANYON_DEPTH;
	}

	/** How many blocks the Mars canyons cut at (x, z) (terraced walls, flat floor), before the polar fade. */
	public double canyonDepth(int x, int z) {
		double wx = x + 160 * fbm(warpA, x / 500.0, z / 500.0, 2), wz = z + 160 * fbm(warpB, x / 500.0, z / 500.0, 2);
		double main = 0, trib = 0;
		double n = Math.abs(fbm(canyonN, wx / 1400.0, wz / 1400.0, 2));
		if (n < CANYON_WIDTH) {
			main = CANYON_DEPTH * (1 - smooth(0.38, 1.0, n / CANYON_WIDTH));
		}
		double n2 = Math.abs(fbm(tribN, wx / 380.0, wz / 380.0, 2));
		if (n2 < TRIB_WIDTH) {
			trib = TRIB_DEPTH * (1 - smooth(0.3, 1.0, n2 / TRIB_WIDTH));
		}
		double d = Math.max(main, trib);
		if (d > 0 && d < CANYON_DEPTH - 0.5) {
			double step = 6;
			double fl = Math.floor(d / step) * step;
			d = fl + (d - fl) * 0.22; // stepped walls
		}
		return d * (1 - polar(x, z));
	}

	/** 0..1: the Mars polar ice cap at (x, z) (high |Z|). */
	public double polar(int x, int z) {
		return smooth(POLAR_START, POLAR_FULL, Math.abs(z) + 70 * fbm(polarN, x / 300.0, z / 300.0, 2));
	}

	/** 0..1: the icy moon's geyser fields. */
	public double geyserField(int x, int z) {
		return smooth(0.18, 0.40, fbm(field, x / 650.0, z / 650.0, 2));
	}

	/** The biome variant at (x, z) (masks only; matches {@link #column}). */
	public Variant variant(int x, int z) {
		return switch (planet) {
			case MOON -> moonVariant(shadow(x, z), dunes(x, z), maria(x, z));
			case MARS -> {
				Column c = new Column();
				mars.places(x, z, c);
				yield marsVariant(c, polar(x, z), canyonDepth(x, z) * (1 - MarsGround.taken(c)));
			}
			case ICY_MOON -> geyserField(x, z) > 0.5 ? Variant.ICY_GEYSER_FIELDS : Variant.ICY_PLAINS;
		};
	}

	// ---------------------------------------------------------------- shape

	/** The top solid block's Y at (x, z). */
	public int surfaceHeight(int x, int z) {
		return column(x, z).top();
	}

	public double height(int x, int z) {
		return column(x, z).height;
	}

	/** The whole column description at (x, z). */
	public Column column(int x, int z) {
		Column c = new Column();
		switch (planet) {
			case MOON -> moonColumn(x, z, c);
			case MARS -> marsColumn(x, z, c);
			case ICY_MOON -> icyColumn(x, z, c);
		}
		return c;
	}

	private void moonColumn(int x, int z, Column c) {
		double s = shadow(x, z), u0 = dunes(x, z), m0 = maria(x, z);
		double u = u0 * (1 - smooth(0, 0.5, s));
		double m = m0 * (1 - s) * (1 - u);
		c.maria = m;
		c.shadow = s;
		c.dunes = u;
		double h = 72 + (1 - m * 0.7) * (8 * fbm(base, x / 180.0, z / 180.0, 4) + 3 * fbm(detail, x / 40.0, z / 40.0, 2)) - 6 * m;
		double[] acc = new double[3]; // height, wall, ejecta
		crater(x, z, 80, 0.55, 5, 26, 11, acc);
		crater(x, z, 420, 0.5, 40, 95, 23, acc);
		crater(x, z, 1300, 0.55, 110, 190, 37, acc);
		double keep = (1 - 0.9 * u) * (1 - 0.8 * s); // the powder buries most craters; the basins have their own
		h += acc[0] * keep;
		c.wall = acc[1] * keep;
		c.ejecta = acc[2] * keep;
		double rl = rille(x, z) * (0.3 + 0.7 * smooth(0.1, 0.55, m)) * (1 - u) * (1 - s);
		c.rille = rl;
		h -= RILLE_DEPTH * rl;
		if (u > 0) {
			h += (75 + 3.5 * fbm(base, x / 320.0, z / 320.0, 2) + dune(x, z) - h) * u;
			glass(x, z, c);
			h -= 2.2 * Math.min(1, c.glass * 1.6);
		}
		if (s > 0) {
			h = shadowGround(x, z, c, h, s);
		}
		c.height = h;
		c.variant = moonVariant(s, u0, m0);
	}

	/** A dune's height at (x, z): long crests with a gentle windward slope and a steep lee, small ripples riding on them. */
	private double dune(int x, int z) {
		double w = fbm(warpA, x / 190.0, z / 190.0, 2);
		double amp = 10 * (0.25 + 0.75 * smooth(-0.35, 0.4, fbm(shape, x / 150.0, z / 150.0, 2)));
		return amp * crest((x * 0.92 + z * 0.38) / 54.0 + 1.7 * w)
				+ 1.3 * crest((x * 0.75 - z * 0.66) / 21.0 + 2.2 * fbm(warpB, x / 110.0, z / 110.0, 2));
	}

	/** One dune profile per unit of {@code p}: 0..1, a long rise and a short fall. */
	private static double crest(double p) {
		double f = p - Math.floor(p);
		return f < 0.74 ? smooth(0, 0.74, f) : 1 - smooth(0.74, 1, f);
	}

	/** The small impact pits of the dunes: a fused glass floor and a crown of glass splinters. */
	private void glass(int x, int z, Column c) {
		if (c.dunes < 0.75) {
			return;
		}
		long gx = Math.floorDiv(x, GLASS_CELL), gz = Math.floorDiv(z, GLASS_CELL);
		if (hash(gx, gz, 221) > 0.55) {
			return;
		}
		double ox = (gx + 0.2 + 0.6 * hash(gx, gz, 222)) * GLASS_CELL, oz = (gz + 0.2 + 0.6 * hash(gx, gz, 223)) * GLASS_CELL;
		double r = 3 + 3.5 * hash(gx, gz, 224), d = Math.sqrt((x - ox) * (x - ox) + (z - oz) * (z - oz)) / r;
		c.glass = Math.max(0, 1 - d);
		if (d > 0.75 && d < 1.35 && hash(x, z, 225) < 0.22) {
			c.spike = 1 + (int) (3.4 * hash(x, z, 226) * (1.35 - Math.abs(d - 1) * 2));
		}
	}

	/** The Shadow Craters' ground: a ridge round the basin, then sharp craters with frost on their floors, and black needles. */
	private double shadowGround(int x, int z, Column c, double h, double s) {
		int[] maw = MoonRegions.nearestMaw(seed, x, z);
		double md = Math.hypot(x - maw[0], z - maw[1]);
		double g = 65 + 4 * fbm(base, x / 130.0, z / 130.0, 3) + 1.2 * fbm(detail, x / 22.0, z / 22.0, 2);
		double rough = 1 + 0.1 * shape.getValue(x / 18.0, z / 18.0);
		for (int k = 0; k < 2; k++) {
			int cell = k == 0 ? 120 : 44;
			long cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
			for (long i = cx - 1; i <= cx + 1; i++) {
				for (long j = cz - 1; j <= cz + 1; j++) {
					if (hash(i, j, 241 + k) > (k == 0 ? 0.8 : 0.45)) {
						continue;
					}
					double ox = (i + hash(i, j, 243 + k)) * cell, oz = (j + hash(i, j, 245 + k)) * cell;
					double r = k == 0 ? 24 + 30 * hash(i, j, 247) : 6 + 9 * hash(i, j, 248);
					double d = Math.sqrt((x - ox) * (x - ox) + (z - oz) * (z - oz)) * rough, t = d / r;
					if (t > 1.7) {
						continue;
					}
					if (t < 1) {
						g -= Math.min(0.32 * r, 12) * (1 - smooth(0.5, 1, t)); // a flat floor and a steep wall
						c.frost = Math.max(c.frost, 1 - smooth(0.35, 0.75, t));
						c.wall = Math.max(c.wall, smooth(0.5, 0.7, t));
					}
					g += Math.min(0.17 * r, 6.5) * Math.exp(-Math.abs(d - r) / (0.16 * r)); // a knife-edge rim
				}
			}
		}
		g = g < 54 ? 54 - (54 - g) * 0.12 : g; // the villages' rock below stays whole
		if (s > 0.85 && md > MoonRegions.MAW_CLEAR) {
			long nx = Math.floorDiv(x, NEEDLE_CELL), nz = Math.floorDiv(z, NEEDLE_CELL);
			if (hash(nx, nz, 251) < 0.5) {
				double ox = (nx + 0.15 + 0.7 * hash(nx, nz, 252)) * NEEDLE_CELL, oz = (nz + 0.15 + 0.7 * hash(nx, nz, 253)) * NEEDLE_CELL;
				double r = 2 + 3.2 * hash(nx, nz, 254), d = Math.sqrt((x - ox) * (x - ox) + (z - oz) * (z - oz));
				if (d < r) {
					c.spike = (int) ((7 + 22 * Math.pow(hash(nx, nz, 255), 2)) * Math.pow(1 - d / r, 1.3));
				}
			}
		}
		double ridge = 10 * Math.exp(-Math.pow((s - 0.45) / 0.22, 2)) * (0.75 + 0.5 * fbm(detail, x / 45.0, z / 45.0, 2));
		h += (g - h) * s + ridge * smooth(0, 0.2, s);
		if (md < MoonRegions.MAW_CLEAR) {
			h = MoonMaw.ground(md, h);
			c.frost *= smooth(90, 120, md);
			c.maw = maw;
		}
		return h;
	}

	/**
	 * The crater field of one cell size. Simple craters (r < 60) are a bowl with a raised rim; complex ones get a flat floor,
	 * terraced walls and a central peak. {@code acc}: [height, wall 0..1, ejecta 0..1].
	 */
	private void crater(int x, int z, int cell, double chance, double minR, double maxR, long salt, double[] acc) {
		long cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
		for (long i = cx - 1; i <= cx + 1; i++) {
			for (long j = cz - 1; j <= cz + 1; j++) {
				if (hash(i, j, salt) > chance) {
					continue;
				}
				double ox = i * cell + hash(i, j, salt + 1) * cell, oz = j * cell + hash(i, j, salt + 2) * cell;
				double r = minR + Math.pow(hash(i, j, salt + 3), 2) * (maxR - minR);
				double d = Math.sqrt((x - ox) * (x - ox) + (z - oz) * (z - oz));
				if (d > r * 1.8) {
					continue;
				}
				double t = d / r;
				if (r >= 60) {
					double depth = Math.min(0.2 * r, 32);
					if (t < 1) {
						double wt = smooth(0.42, 1.0, t);
						double bowl = -depth * (1 - wt);
						if (wt > 0 && wt < 1) {
							double fl = Math.floor(bowl / 4) * 4;
							bowl = fl + (bowl - fl) * 0.3; // terraces
						}
						acc[0] += bowl;
						acc[0] += depth * 0.75 * (0.8 + 0.4 * hash(i, j, salt + 4)) * Math.exp(-(t / 0.13) * (t / 0.13)); // central peak
						acc[1] = Math.max(acc[1], smooth(0.42, 0.6, t) * (1 - smooth(0.93, 1.03, t)));
					}
					double e = (d - r) / (0.25 * r);
					acc[0] += Math.min(r * 0.07, 12) * Math.exp(-e * e);
				} else {
					if (t < 1) {
						acc[0] -= r * 0.32 * (1 - t * t);
						if (r > 14) {
							acc[1] = Math.max(acc[1], smooth(0.5, 0.75, t) * (1 - smooth(0.95, 1.05, t)));
						}
					}
					double e = (d - r) / (0.28 * r);
					acc[0] += r * 0.11 * Math.exp(-e * e);
				}
				if (t > 0.9 && t < 1.8) {
					acc[2] = Math.max(acc[2], (1 - Math.abs(t - 1.2) / 0.6) * Math.min(1, r / 30));
				}
			}
		}
	}

	private static Variant marsVariant(Column c, double polar, double canyon) {
		Variant v = MarsGround.variant(c);
		return v != null ? v : polar > 0.5 ? Variant.MARS_POLAR : canyon > CANYON_DEPTH * 0.25 ? Variant.MARS_CANYON : Variant.MARS_PLAINS;
	}

	private void marsColumn(int x, int z, Column c) {
		mars.places(x, z, c);
		double taken = MarsGround.taken(c), natural = 1 - taken;
		double h = 70 + 6 * fbm(base, x / 200.0, z / 200.0, 4);
		double mesa = mesa(x, z), me = mesa * natural;
		double p0 = polar(x, z), p = p0 * (1 - Math.max(c.olympus, Math.max(c.crystal, c.duneSea)));
		double cd = canyonDepth(x, z) * natural;
		c.mesa = me;
		c.polar = p;
		c.canyon = cd / CANYON_DEPTH;
		if (me > 0) {
			double raise = 30 * mesa;
			h += natural * (Math.floor(raise / 6.0) * 6 + (raise % 6.0) * 0.25) * (1 - Math.min(1, c.canyon * 2)); // terraces, cut by the rift
		} else {
			double dune = Math.sin((x * 0.7 + z * 0.3) / 9.0 + 3 * fbm(detail, x / 80.0, z / 80.0, 2));
			h += 2.5 * dune * smooth(0.0, 0.5, fbm(shape, x / 150.0, z / 150.0, 2) + 0.3) * (1 - c.canyon);
		}
		h -= cd;
		h += p * (7 + 4 * fbm(detail, x / 60.0, z / 60.0, 2));
		c.height = taken > 0 ? mars.height(x, z, c, h) : h;
		c.variant = marsVariant(c, p0, cd);
	}

	private void icyColumn(int x, int z, Column c) {
		double h = 66 + 3 * fbm(base, x / 250.0, z / 250.0, 3) + 1.2 * fbm(detail, x / 50.0, z / 50.0, 2);
		double cr = crevasse(x, z);
		c.crevasse = cr;
		h -= 24 * cr;
		double f = geyserField(x, z);
		c.field = f;
		// spires
		double sp = 0;
		long sx = Math.floorDiv(x, SPIRE_CELL), sz = Math.floorDiv(z, SPIRE_CELL);
		for (long i = sx - 1; i <= sx + 1; i++) {
			for (long j = sz - 1; j <= sz + 1; j++) {
				if (hash(i, j, 61) > 0.42 * (1 - 0.6 * f)) {
					continue;
				}
				double ox = (i + 0.2 + 0.6 * hash(i, j, 62)) * SPIRE_CELL, oz = (j + 0.2 + 0.6 * hash(i, j, 63)) * SPIRE_CELL;
				double rr = 2.5 + 4 * hash(i, j, 64);
				double d = Math.sqrt((x - ox) * (x - ox) + (z - oz) * (z - oz));
				if (d >= rr) {
					continue;
				}
				double hh = 14 + 30 * Math.pow(hash(i, j, 65), 2);
				sp = Math.max(sp, hh * Math.pow(1 - d / rr, 1.5));
			}
		}
		if (cr > 0) {
			sp = 0;
		}
		c.spire = sp;
		h += sp;
		// geyser mounds and vents
		if (f > 0.05 && cr == 0) {
			long gx = Math.floorDiv(x, GEYSER_CELL), gz = Math.floorDiv(z, GEYSER_CELL);
			for (long i = gx - 1; i <= gx + 1; i++) {
				for (long j = gz - 1; j <= gz + 1; j++) {
					int[] v = ventIn(i, j);
					if (v == null) {
						continue;
					}
					double d = Math.sqrt((x - v[0]) * (double) (x - v[0]) + (z - v[1]) * (double) (z - v[1]));
					if (d < 7) {
						c.mound = Math.max(c.mound, 3.2 * Math.exp(-(d / 4.0) * (d / 4.0)));
						if (x == v[0] && z == v[1]) {
							c.vent = true;
						}
					}
				}
			}
			h += c.mound;
		}
		c.height = h;
		c.variant = f > 0.5 ? Variant.ICY_GEYSER_FIELDS : Variant.ICY_PLAINS;
	}

	/** The geyser vent of cell (i, j) as {x, z}, or null (none, or not in a geyser field, or in a crevasse). */
	public int[] ventIn(long i, long j) {
		int vx = (int) ((i + 0.25 + 0.5 * hash(i, j, 71)) * GEYSER_CELL), vz = (int) ((j + 0.25 + 0.5 * hash(i, j, 72)) * GEYSER_CELL);
		double f = geyserField(vx, vz);
		if (f <= 0.05 || hash(i, j, 73) > 0.8 * f || crevasse(vx, vz) > 0) {
			return null;
		}
		return new int[] { vx, vz };
	}

	// ---------------------------------------------------------------- boulders (Moon, Mars)

	/** Every boulder that can reach blocks x0..x1, z0..z1 (boulders sit on the natural ground). */
	public void boulders(int x0, int x1, int z0, int z1, Consumer<Boulder> out) {
		if (planet == Planet.ICY_MOON) {
			return;
		}
		int pad = 5;
		for (long i = Math.floorDiv(x0 - pad, BOULDER_CELL); i <= Math.floorDiv(x1 + pad, BOULDER_CELL); i++) {
			for (long j = Math.floorDiv(z0 - pad, BOULDER_CELL); j <= Math.floorDiv(z1 + pad, BOULDER_CELL); j++) {
				double roll = hash(i, j, 81);
				if (roll > 0.62) {
					continue; // most cells: no boulder, decided before the column is computed
				}
				int bx = (int) ((i + hash(i, j, 82)) * BOULDER_CELL), bz = (int) ((j + hash(i, j, 83)) * BOULDER_CELL);
				Column c = column(bx, bz);
				double chance, size;
				BlockState block;
				double kind = hash(i, j, 84);
				if (planet == Planet.MOON) {
					if (c.maw != null || c.dunes > 0.5) {
						continue; // the Maw's lip stays clean, and the powder swallowed the dunes' boulders
					}
					chance = 0.03 + 0.55 * c.ejecta + 0.06 * c.wall;
					size = 1.6 + 1.8 * c.ejecta;
					block = kind < 0.68 ? SpaceBlocks.MOON_ROCK.defaultBlockState()
							: kind < 0.88 ? Blocks.ANDESITE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
					if (c.shadow > 0.5) {
						block = SpaceBlocks.SHADOW_ROCK.defaultBlockState();
					}
				} else {
					if (c.polar > 0.4 || c.duneSea > 0.5 || c.lava || c.path > 0.1) {
						continue;
					}
					chance = 0.03 + 0.08 * Math.min(1, c.canyon * 1.5);
					size = 1.4 + 1.2 * c.canyon;
					block = kind < 0.8 ? SpaceBlocks.MARTIAN_ROCK.defaultBlockState() : Blocks.GRANITE.defaultBlockState();
					if (c.olympus > 0.4) {
						block = SpaceBlocks.SCORCHED_ROCK.defaultBlockState();
					}
				}
				if (roll > chance) {
					continue;
				}
				double r = 0.8 + Math.pow(hash(i, j, 85), 2) * size;
				double sq = 0.65 + 0.3 * hash(i, j, 86);
				out.accept(new Boulder(bx + 0.5, c.top() + 0.6 + r * 0.25, bz + 0.5, r * (0.9 + 0.3 * hash(i, j, 87)), r * sq,
						r * (0.9 + 0.3 * hash(i, j, 88)), block, i * 7919L ^ j * 104729L));
			}
		}
	}

	// ---------------------------------------------------------------- blocks

	/**
	 * The block at (x, y, z) below a surface at {@code surface} (air above it). {@code minY}: the dimension's bottom (bedrock).
	 * Computes the column; use {@link #blockAt(int, int, int, Column, int, int)} when filling many blocks of one column.
	 */
	public BlockState blockAt(int x, int y, int z, int surface, int minY) {
		return blockAt(x, y, z, column(x, z), surface, minY);
	}

	public BlockState blockAt(int x, int y, int z, Column c, int surface, int minY) {
		if (y < minY + BEDROCK_LAYERS && (y == minY || hash3(x, y, z, 99) < 0.5)) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		int depth = surface - y;
		return switch (planet) {
			case MOON -> moonBlock(x, y, z, depth, c);
			case MARS -> marsBlock(x, y, z, depth, c, minY);
			case ICY_MOON -> icyBlock(x, y, z, depth, c);
		};
	}

	/**
	 * Fills {@code out[y - minY]} for minY..top with the column's blocks, then decorates it (Ares Crystal clusters on Mars cave
	 * floors, the Moon's glass splinters, needles, crystals, the Maw and the shadow veil). Air stays null. {@code out} covers the
	 * whole build height: decorations stand above {@code top}.
	 */
	public void fillColumn(int x, int z, Column c, int minY, int top, BlockState[] out) {
		for (int y = minY; y <= top; y++) {
			out[y - minY] = blockAt(x, y, z, c, top, minY);
		}
		if (planet == Planet.MOON && (c.dunes > 0 || c.shadow > 0)) {
			moonDecor(x, z, c, minY, top, out);
		}
		if (planet == Planet.MARS) {
			BlockState air = Blocks.AIR.defaultBlockState(), cluster = SpaceBlocks.ARES_CRYSTAL_CLUSTER.defaultBlockState();
			for (int y = minY + BEDROCK_LAYERS + 1; y < top - 2; y++) {
				BlockState here = out[y - minY], below = out[y - 1 - minY];
				if (here == air && below != air && below != null && !below.is(Blocks.BEDROCK) && hash3(x, y, z, 41) < (below.is(SpaceBlocks.ARES_CRYSTAL_ORE) ? 0.5 : 0.03)) {
					out[y - minY] = cluster;
				}
			}
			mars.decorate(x, z, c, minY, top, out);
		}
	}

	private void moonDecor(int x, int z, Column c, int minY, int top, BlockState[] out) {
		int high = top;
		if (c.spike > 0) {
			BlockState spike = (c.shadow > 0.5 ? SpaceBlocks.SHADOW_ROCK : SpaceBlocks.MOON_GLASS).defaultBlockState();
			for (int k = 1; k <= c.spike; k++) {
				out[++high - minY] = spike;
			}
		} else if (c.glass == 0 && c.dunes > 0.8 && hash(x, z, 261) < 0.0035) {
			out[top + 1 - minY] = SpaceBlocks.MOON_GLASS_SHARDS.defaultBlockState();
		}
		if (c.shadow > 0.6 && c.maw == null && c.spike == 0) {
			// crystals grow in thickets, thickest on the frost
			double grow = patch.getValue(x / 26.0 + 90, z / 26.0);
			if (grow > 0.35 && hash(x, z, 262) < 0.05 + 0.14 * (grow - 0.35) * (1 + c.frost)) {
				out[top + 1 - minY] = SpaceBlocks.BLUE_MOON_CRYSTAL_CLUSTER.defaultBlockState();
			}
		}
		if (c.maw != null) {
			high = MoonMaw.carve(this, x, z, c.maw[0], c.maw[1], minY, top, out);
		}
		if (c.variant == Variant.MOON_SHADOW && high < VEIL_Y) {
			out[VEIL_Y - minY] = SpaceBlocks.SHADOW_VEIL.defaultBlockState();
		}
	}

	private BlockState moonBlock(int x, int y, int z, int depth, Column c) {
		boolean mare = c.maria > 0.5;
		if (depth < 16 && (c.shadow > 0.05 || c.dunes > 0.05)) {
			// the new ground breaks into the old in ragged patches
			double mix = 0.5 + 0.38 * patch.getValue(x / 13.0 + 7, z / 13.0) + 0.12 * (hash(x, z, 263) - 0.5);
			if (c.shadow > mix) {
				if (depth == 0 && c.maw == null) {
					if (c.frost * 0.75 + 0.45 * patch.getValue(x / 11.0, z / 11.0 + 60) > 0.5) {
						return SpaceBlocks.LUNAR_FROST.defaultBlockState();
					}
					if (c.wall > 0.6 && hash3(x, y, z, 264) < 0.012) {
						return SpaceBlocks.BLUE_MOON_CRYSTAL.defaultBlockState();
					}
				}
				return SpaceBlocks.SHADOW_ROCK.defaultBlockState();
			}
			if (c.dunes > mix && depth < POWDER_DEPTH) {
				return (c.glass > 0.22 && depth < 2 && hash(x, z, 265) < 0.5 + c.glass ? SpaceBlocks.MOON_GLASS : SpaceBlocks.MOON_POWDER)
						.defaultBlockState();
			}
			if (c.dunes > mix && depth < 9) {
				return SpaceBlocks.REGOLITH.defaultBlockState();
			}
		}
		if (depth < 3) {
			if (c.wall > 0.5 && depth < 2) {
				return (patch.getValue(x / 6.0, z / 6.0) > 0.45 ? Blocks.ANDESITE : SpaceBlocks.MOON_ROCK).defaultBlockState();
			}
			if (mare) {
				if (c.ejecta > 0.45 && c.rille < 0.2) {
					return SpaceBlocks.REGOLITH.defaultBlockState(); // bright rays round the craters
				}
				if (depth < 1 && patch.getValue(x / 7.0, z / 7.0) > 0.5) {
					return Blocks.SMOOTH_BASALT.defaultBlockState();
				}
				return SpaceBlocks.MOON_ROCK.defaultBlockState();
			}
			if (depth < 2 && patch.getValue(x / 9.0 + 40, z / 9.0) > 0.62) {
				return SpaceBlocks.MOON_ROCK.defaultBlockState();
			}
			return SpaceBlocks.REGOLITH.defaultBlockState();
		}
		if (mare && depth <= 12 && hash3(x, y, z, 3) < (c.rille > 0.3 ? 0.06 : 0.035)) {
			return SpaceBlocks.HELIUM3_ORE.defaultBlockState();
		}
		if (depth < 48 && patch.getValue(x / 16.0, y / 12.0, z / 16.0) > 0.6) {
			return (mare ? Blocks.TUFF : Blocks.ANDESITE).defaultBlockState();
		}
		return SpaceBlocks.MOON_ROCK.defaultBlockState();
	}

	/** Whether (x, y, z) is cave air on Mars: 0 solid, 1 near a cave (crystal shell), 2 cave air. */
	public int marsCave(int x, int y, int z, int depth, int minY) {
		if (y >= CAVE_TOP || y <= minY + BEDROCK_LAYERS + 2 || depth < 6) {
			return 0;
		}
		double n1 = cave1.getValue(x / 48.0, y / 24.0, z / 48.0), n2 = cave2.getValue(x / 48.0, y / 24.0, z / 48.0);
		double s = n1 * n1 + n2 * n2;
		if (s < 0.010) {
			return 2;
		}
		int out = s < 0.022 ? 1 : 0;
		if (y < 36 && y > minY + 10) {
			double cv = cavern.getValue(x / 90.0, y / 40.0, z / 90.0);
			if (cv > 0.62) {
				return 2;
			}
			if (cv > 0.56) {
				out = 1;
			}
		}
		return out;
	}

	private BlockState marsBlock(int x, int y, int z, int depth, Column c, int minY) {
		if (c.polar > 0.3) {
			int ice = (int) (1 + 7 * c.polar);
			if (depth < ice) {
				if (depth == 0) {
					return (c.polar > 0.55 || hash3(x, 0, z, 12) < c.polar ? Blocks.SNOW_BLOCK : SpaceBlocks.MARTIAN_SAND).defaultBlockState();
				}
				return (depth < 2 && c.polar > 0.7 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE).defaultBlockState();
			}
		}
		int cave = c.duneSea > 0 && y >= MarsGround.DUNE_CAVE_TOP || c.crystal > 0 && y > 4 ? 0 : marsCave(x, y, z, depth, minY);
		if (cave == 2) {
			return Blocks.AIR.defaultBlockState();
		}
		BlockState place = mars.block(x, y, z, depth, c);
		if (place != null) {
			return place;
		}
		boolean onMesa = c.mesa > 0.1 || c.plateau > 0.02 && c.plateau < 0.98;
		boolean wall = c.canyon > 0.04 && c.canyon < 0.93 && !onMesa;
		int sand = onMesa ? 0 : wall ? 1 : c.canyon >= 0.93 ? 3 : 4;
		if (depth < sand) {
			return SpaceBlocks.MARTIAN_SAND.defaultBlockState();
		}
		if (cave == 1 && hash3(x, y, z, 6) < 0.07) {
			return SpaceBlocks.ARES_CRYSTAL_ORE.defaultBlockState();
		}
		if (y < 30 && hash3(x, y, z, 5) < 0.0035) {
			return SpaceBlocks.ARES_CRYSTAL_ORE.defaultBlockState();
		}
		if (depth > 4 && hash3(x, y, z, 7) < 0.016) {
			return SpaceBlocks.MARTIAN_IRON_ORE.defaultBlockState();
		}
		if ((c.canyon > 0.02 || onMesa) && depth < 60) {
			int band = Math.floorMod(y + (int) Math.round(2.5 * Math.sin(x / 37.0 + z / 53.0)), 11);
			return switch (band) {
				case 4 -> Blocks.RED_TERRACOTTA.defaultBlockState();
				case 7 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
				case 10 -> Blocks.BROWN_TERRACOTTA.defaultBlockState();
				case 8 -> Blocks.TERRACOTTA.defaultBlockState();
				default -> SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
			};
		}
		return SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
	}

	private BlockState icyBlock(int x, int y, int z, int depth, Column c) {
		if (c.spire > 1.5 && depth < c.spire) {
			if (depth < 2) {
				return SpaceBlocks.CRYO_ICE.defaultBlockState();
			}
			return (Math.floorMod(y + (int) (c.spire * 0.3), 7) < 2 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
		}
		if (depth < 2) {
			if (c.field > 0.3 && depth == 0) {
				if (c.mound > 1.2) {
					return SpaceBlocks.FROZEN_METHANE.defaultBlockState();
				}
				if (patch.getValue(x / 5.0, z / 5.0) > 0.35 * (2 - c.field)) {
					return Blocks.SNOW_BLOCK.defaultBlockState();
				}
			}
			return SpaceBlocks.CRYO_ICE.defaultBlockState();
		}
		if (depth > 4 && shape.getValue(x / 14.0, y / 10.0, z / 14.0) > 0.55) {
			return SpaceBlocks.FROZEN_METHANE.defaultBlockState();
		}
		return depth > 40 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
	}
}
