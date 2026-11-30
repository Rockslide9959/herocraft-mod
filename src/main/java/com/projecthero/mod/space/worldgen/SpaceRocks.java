package com.projecthero.mod.space.worldgen;

import java.util.function.Consumer;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.17.7 space travel: the real blocks of {@code projecthero:space}, as plain Java (phase 2 adds the Pirate Outpost asteroid
 * through {@link #asteroidAt} / a structure on top). Everything else in space is empty.
 *
 * <pre>
 *   Asteroid belt  one cell every 36 blocks in the belt's annulus (r 3400..4000, Y 380..820); about 55% of the cells in the
 *                  middle of the band hold an asteroid of radius 4..15, its outline roughened by 3D noise. Asteroid Rock,
 *                  with Meteoric Iron Ore (4.5%) and Stardust Ore (2.5%) at least 2 blocks in.
 *   Ring band      round the ringed giant's equator (r 700..900, Y 600 +- 4): a cell every 10 blocks, half of them a squashed
 *                  chunk of packed ice, cryo ice or asteroid rock, radius 1.5..4.5 -- close enough to hop between.
 * </pre>
 */
public final class SpaceRocks {
	public static final int ASTEROID_CELL = 36;
	public static final double ASTEROID_MIN_R = 4, ASTEROID_MAX_R = 15, ASTEROID_DENSITY = 0.55;
	public static final double METEORIC_CHANCE = 0.045, STARDUST_CHANCE = 0.025;
	public static final int RING_CELL = 10;
	public static final double RING_CHUNK_CHANCE = 0.5, RING_MIN_R = 1.5, RING_MAX_R = 4.5;

	/** One asteroid: centre, radius, and its own salt. */
	public record Asteroid(double x, double y, double z, double r, long salt) {
	}

	private final long seed;
	private final SimplexNoise rough;

	public SpaceRocks(long seed) {
		this.seed = seed;
		this.rough = new SimplexNoise(RandomSource.create(seed ^ 0xA57E801DL));
	}

	public double hash(long a, long b, long c, long salt) {
		long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L ^ salt * 0x27D4EB2F165667C5L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** 0..1 how full of asteroids the belt is at horizontal radius {@code r} (thin at the edges). */
	public static double beltDensity(double r, double y) {
		double in = (r - SpaceBodies.BELT_INNER) / 120.0, out = (SpaceBodies.BELT_OUTER - r) / 120.0;
		double yIn = (y - SpaceBodies.BELT_MIN_Y) / 60.0, yOut = (SpaceBodies.BELT_MAX_Y - y) / 60.0;
		double e = Math.min(Math.min(in, out), Math.min(yIn, yOut));
		return Math.max(0, Math.min(1, e)) * ASTEROID_DENSITY;
	}

	/** The asteroid of cell (i, j, k), or null. */
	public Asteroid asteroidAt(long i, long j, long k) {
		double cx = (i + 0.2 + 0.6 * hash(i, j, k, 1)) * ASTEROID_CELL;
		double cy = (j + 0.2 + 0.6 * hash(i, j, k, 2)) * ASTEROID_CELL;
		double cz = (k + 0.2 + 0.6 * hash(i, j, k, 3)) * ASTEROID_CELL;
		if (hash(i, j, k, 4) >= beltDensity(Math.sqrt(cx * cx + cz * cz), cy)) {
			return null;
		}
		double r = ASTEROID_MIN_R + Math.pow(hash(i, j, k, 5), 1.5) * (ASTEROID_MAX_R - ASTEROID_MIN_R);
		return new Asteroid(cx, cy, cz, r, i * 73856093L ^ j * 19349663L ^ k * 83492791L);
	}

	/** Every asteroid whose box can reach blocks x0..x1, z0..z1. */
	public void asteroidsNear(int x0, int x1, int z0, int z1, Consumer<Asteroid> out) {
		double rMin = Math.sqrt(Math.min(sq(x0), sq(x1)) + Math.min(sq(z0), sq(z1)));
		if (x0 <= 0 && x1 >= 0) {
			rMin = Math.min(rMin, Math.sqrt(Math.min(sq(z0), sq(z1))));
		}
		double rMax = Math.sqrt(Math.max(sq(x0), sq(x1)) + Math.max(sq(z0), sq(z1)));
		if (rMax < SpaceBodies.BELT_INNER - 80 || rMin > SpaceBodies.BELT_OUTER + 80) {
			return;
		}
		int pad = (int) (ASTEROID_MAX_R * 1.4) + 2;
		long i0 = Math.floorDiv(x0 - pad, ASTEROID_CELL), i1 = Math.floorDiv(x1 + pad, ASTEROID_CELL);
		long k0 = Math.floorDiv(z0 - pad, ASTEROID_CELL), k1 = Math.floorDiv(z1 + pad, ASTEROID_CELL);
		long j0 = Math.floorDiv((long) SpaceBodies.BELT_MIN_Y, ASTEROID_CELL), j1 = Math.floorDiv((long) SpaceBodies.BELT_MAX_Y, ASTEROID_CELL);
		for (long i = i0; i <= i1; i++) {
			for (long k = k0; k <= k1; k++) {
				for (long j = j0; j <= j1; j++) {
					Asteroid a = asteroidAt(i, j, k);
					if (a != null) {
						out.accept(a);
					}
				}
			}
		}
	}

	private static double sq(double v) {
		return v * v;
	}

	/** The asteroid's block at (x, y, z), or null for empty space. */
	public BlockState asteroidBlock(Asteroid a, int x, int y, int z) {
		double dx = x + 0.5 - a.x, dy = y + 0.5 - a.y, dz = z + 0.5 - a.z;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double edge = a.r * (1 + 0.35 * rough.getValue(x / 6.0 + a.salt % 97, y / 6.0, z / 6.0));
		if (d >= edge) {
			return null;
		}
		if (edge - d > 2) {
			double roll = hash(x, y, z, 11);
			if (roll < STARDUST_CHANCE) {
				return SpaceBlocks.STARDUST_ORE.defaultBlockState();
			}
			if (roll < STARDUST_CHANCE + METEORIC_CHANCE) {
				return SpaceBlocks.METEORIC_IRON_ORE.defaultBlockState();
			}
		}
		return SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
	}

	// ---------------------------------------------------------------- the ring band

	/** One chunk of the ring: centre, radius, block. */
	public record RingChunk(double x, double y, double z, double r, BlockState block) {
	}

	/** The ring chunk of cell (i, k) (cells in X/Z round the giant), or null. */
	public RingChunk ringChunkAt(long i, long k) {
		if (hash(i, 0, k, 21) >= RING_CHUNK_CHANCE) {
			return null;
		}
		double x = (i + hash(i, 0, k, 22)) * RING_CELL, z = (k + hash(i, 0, k, 23)) * RING_CELL;
		double dx = x - SpaceBodies.GIANT_CENTRE.x, dz = z - SpaceBodies.GIANT_CENTRE.z;
		double rr = Math.sqrt(dx * dx + dz * dz);
		if (rr < SpaceBodies.RING_INNER || rr > SpaceBodies.RING_OUTER) {
			return null;
		}
		double y = SpaceBodies.GIANT_CENTRE.y + (hash(i, 0, k, 24) - 0.5) * 2 * (SpaceBodies.RING_HALF_THICKNESS - 1);
		double r = RING_MIN_R + hash(i, 0, k, 25) * (RING_MAX_R - RING_MIN_R);
		double kind = hash(i, 0, k, 26);
		BlockState b = kind < 0.5 ? Blocks.PACKED_ICE.defaultBlockState()
				: kind < 0.8 ? SpaceBlocks.CRYO_ICE.defaultBlockState() : SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
		return new RingChunk(x, y, z, r, b);
	}

	/** Every ring chunk that can reach blocks x0..x1, z0..z1. */
	public void ringChunksNear(int x0, int x1, int z0, int z1, Consumer<RingChunk> out) {
		double cx = Math.max(x0, Math.min(x1, SpaceBodies.GIANT_CENTRE.x)), cz = Math.max(z0, Math.min(z1, SpaceBodies.GIANT_CENTRE.z));
		double near = Math.sqrt(sq(cx - SpaceBodies.GIANT_CENTRE.x) + sq(cz - SpaceBodies.GIANT_CENTRE.z));
		double far = Math.sqrt(Math.max(sq(x0 - SpaceBodies.GIANT_CENTRE.x), sq(x1 - SpaceBodies.GIANT_CENTRE.x))
				+ Math.max(sq(z0 - SpaceBodies.GIANT_CENTRE.z), sq(z1 - SpaceBodies.GIANT_CENTRE.z)));
		if (far < SpaceBodies.RING_INNER - 10 || near > SpaceBodies.RING_OUTER + 10) {
			return;
		}
		int pad = (int) RING_MAX_R + 2;
		for (long i = Math.floorDiv(x0 - pad, RING_CELL); i <= Math.floorDiv(x1 + pad, RING_CELL); i++) {
			for (long k = Math.floorDiv(z0 - pad, RING_CELL); k <= Math.floorDiv(z1 + pad, RING_CELL); k++) {
				RingChunk c = ringChunkAt(i, k);
				if (c != null) {
					out.accept(c);
				}
			}
		}
	}

	/** Whether (x, y, z) is inside a ring chunk (squashed to 60% height). */
	public static boolean inRingChunk(RingChunk c, int x, int y, int z) {
		double dx = x + 0.5 - c.x, dy = (y + 0.5 - c.y) / 0.6, dz = z + 0.5 - c.z;
		return dx * dx + dy * dy + dz * dz < c.r * c.r;
	}
}
