package com.projecthero.mod.space.worldgen;

import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.17.7 space travel: the surface shape and the blocks of each planet, as plain Java so phase 2 can deepen it (more biomes,
 * canyons, rilles, polar caps, geysers) without touching the chunk generator. Every number here is a knob.
 *
 * <pre>
 *   Moon      grey regolith highlands (Y ~72 +- 11), dark maria plains of moon rock (lower, flatter), small craters every ~80
 *             blocks and big ones every ~400 (bowl + raised rim). Helium-3 ore in the maria, 2-12 below the surface.
 *   Mars      red sand plains with dune ridges, terraced mesas of Martian rock up to ~30 tall. Martian Iron below the sand,
 *             Ares Crystal deep down (below Y 30).
 *   Icy moon  cryo ice plains over packed ice, narrow crevasses up to 24 deep, frozen methane pockets in the ice.
 * </pre>
 * Deterministic from the world seed ({@link #PlanetTerrain}).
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

	public static final int BEDROCK_LAYERS = 3;

	private final Planet planet;
	private final long seed;
	private final SimplexNoise base, detail, region, shape;

	public PlanetTerrain(Planet planet, long seed) {
		this.planet = planet;
		this.seed = seed;
		this.base = new SimplexNoise(RandomSource.create(seed ^ 0x51A7E1L));
		this.detail = new SimplexNoise(RandomSource.create(seed ^ 0x2D3E4FL));
		this.region = new SimplexNoise(RandomSource.create(seed ^ 0x7788AAL));
		this.shape = new SimplexNoise(RandomSource.create(seed ^ 0x1234ABL));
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

	private static double smooth(double e0, double e1, double x) {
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

	// ---------------------------------------------------------------- shape

	/** The top solid block's Y at (x, z). */
	public int surfaceHeight(int x, int z) {
		return (int) Math.floor(height(x, z));
	}

	public double height(int x, int z) {
		return switch (planet) {
			case MOON -> moonHeight(x, z);
			case MARS -> marsHeight(x, z);
			case ICY_MOON -> icyHeight(x, z);
		};
	}

	/** 0..1: how much (x, z) is a dark mare plain (Moon only). */
	public double maria(int x, int z) {
		return smooth(0.15, 0.45, fbm(region, x / 700.0, z / 700.0, 3));
	}

	private double moonHeight(int x, int z) {
		double m = maria(x, z);
		double h = 72 + (1 - m * 0.7) * (8 * fbm(base, x / 180.0, z / 180.0, 4) + 3 * fbm(detail, x / 40.0, z / 40.0, 2)) - 6 * m;
		h += crater(x, z, 80, 0.55, 5, 26, 11);
		h += crater(x, z, 420, 0.5, 40, 95, 23);
		return h;
	}

	/** The crater field of one cell size: a bowl inside each crater and a raised rim round it. */
	private double crater(int x, int z, int cell, double chance, double minR, double maxR, long salt) {
		long cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
		double out = 0;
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
				if (d < r) {
					double t = d / r;
					out -= r * 0.32 * (1 - t * t);
				}
				double e = (d - r) / (0.28 * r);
				out += r * 0.11 * Math.exp(-e * e);
			}
		}
		return out;
	}

	/** 0..1: how far (x, z) is up a mesa (Mars only). */
	public double mesa(int x, int z) {
		return smooth(0.32, 0.40, fbm(region, x / 340.0, z / 340.0, 3));
	}

	private double marsHeight(int x, int z) {
		double h = 70 + 6 * fbm(base, x / 200.0, z / 200.0, 4);
		double me = mesa(x, z);
		if (me > 0) {
			double raise = 30 * me;
			h += Math.floor(raise / 6.0) * 6 + (raise % 6.0) * 0.25; // terraces
		} else {
			double dune = Math.sin((x * 0.7 + z * 0.3) / 9.0 + 3 * fbm(detail, x / 80.0, z / 80.0, 2));
			h += 2.5 * dune * smooth(0.0, 0.5, fbm(shape, x / 150.0, z / 150.0, 2) + 0.3);
		}
		return h;
	}

	/** 0..1: how deep a crevasse cuts at (x, z) (icy moon only). */
	public double crevasse(int x, int z) {
		double r = Math.abs(fbm(region, x / 220.0, z / 220.0, 2));
		return r < 0.035 ? 1 - r / 0.035 : 0;
	}

	private double icyHeight(int x, int z) {
		double h = 66 + 3 * fbm(base, x / 250.0, z / 250.0, 3) + 1.2 * fbm(detail, x / 50.0, z / 50.0, 2);
		return h - 24 * crevasse(x, z);
	}

	// ---------------------------------------------------------------- blocks

	/**
	 * The block at (x, y, z) below a surface at {@code surface} (air above it). {@code minY}: the dimension's bottom (bedrock).
	 */
	public BlockState blockAt(int x, int y, int z, int surface, int minY) {
		if (y < minY + BEDROCK_LAYERS && (y == minY || hash3(x, y, z, 99) < 0.5)) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		int depth = surface - y;
		return switch (planet) {
			case MOON -> moonBlock(x, y, z, depth);
			case MARS -> marsBlock(x, y, z, depth);
			case ICY_MOON -> icyBlock(x, y, z, depth);
		};
	}

	private BlockState moonBlock(int x, int y, int z, int depth) {
		boolean mare = maria(x, z) > 0.5;
		if (depth < 3) {
			return (mare ? SpaceBlocks.MOON_ROCK : SpaceBlocks.REGOLITH).defaultBlockState();
		}
		if (mare && depth >= 2 && depth <= 12 && hash3(x, y, z, 3) < 0.035) {
			return SpaceBlocks.HELIUM3_ORE.defaultBlockState();
		}
		return SpaceBlocks.MOON_ROCK.defaultBlockState();
	}

	private BlockState marsBlock(int x, int y, int z, int depth) {
		boolean onMesa = mesa(x, z) > 0.1;
		if (depth < (onMesa ? 0 : 4)) {
			return SpaceBlocks.MARTIAN_SAND.defaultBlockState();
		}
		if (y < 30 && hash3(x, y, z, 5) < 0.0035) {
			return SpaceBlocks.ARES_CRYSTAL_ORE.defaultBlockState();
		}
		if (depth > 4 && hash3(x, y, z, 7) < 0.016) {
			return SpaceBlocks.MARTIAN_IRON_ORE.defaultBlockState();
		}
		return SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
	}

	private BlockState icyBlock(int x, int y, int z, int depth) {
		if (depth < 2) {
			return SpaceBlocks.CRYO_ICE.defaultBlockState();
		}
		if (depth > 4 && shape.getValue(x / 14.0, y / 10.0, z / 14.0) > 0.55) {
			return SpaceBlocks.FROZEN_METHANE.defaultBlockState();
		}
		return depth > 40 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
	}
}
