package com.projecthero.mod.space.worldgen;

import java.util.function.Consumer;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.17.7 space travel: the real blocks of {@code projecthero:space}, as plain Java (phase 2 adds the Pirate Outpost asteroid
 * through {@link #asteroidAt} / a structure on top). Everything else in space is empty.
 *
 * <pre>
 *   Asteroid belt  (v0.18.2 rework) one cell every 32 blocks in the belt's annulus (r 3400..4000, Y 380..820); about 55% of the
 *                  cells in the middle of the band hold an asteroid of radius 4..13 (6% are big ones, 15..22), its outline roughened
 *                  by 3D noise; empty cells may hold a cluster of 3-6 small rocks instead. Four kinds, each with its own look and ores
 *                  ({@link Kind}); big ones may be hollow (a cave with a way in) and a few have a dense ore core. Nothing reaches
 *                  past the belt's edges.
 *   Ring band      round the ringed giant's equator (r 700..900, Y 600 +- 4): a cell every 10 blocks, half of them a squashed
 *                  chunk of packed ice, cryo ice or asteroid rock, radius 1.5..4.5 -- close enough to hop between.
 * </pre>
 */
public final class SpaceRocks {
	public static final int ASTEROID_CELL = 32;
	public static final double ASTEROID_MIN_R = 4, NORMAL_MAX_R = 13, ASTEROID_MAX_R = 22, BIG_CHANCE = 0.06, ASTEROID_DENSITY = 0.55;
	public static final double CLUSTER_CHANCE = 0.25, CLUSTER_MIN_R = 2, CLUSTER_MAX_R = 4.5;
	/** Big enough for a cave / for a chance at a core. */
	public static final double HOLLOW_MIN_R = 11, HOLLOW_CHANCE = 0.45, CORE_MIN_R = 9, CORE_CHANCE = 0.07, CORE_MAX_R = 4;
	/** How rough the outline is (a fraction of the radius either way). */
	public static final double ROUGH = 0.35;
	/** Ores come in 2x2x2 blobs, each block kept with this chance. */
	private static final double BLOB_KEEP = 0.6;
	public static final int RING_CELL = 10;
	public static final double RING_CHUNK_CHANCE = 0.5, RING_MIN_R = 1.5, RING_MAX_R = 4.5;

	/** v0.18.2: what an asteroid is made of. Each has its own rock and its own ores (shares of the blocks at least 2 in). */
	public enum Kind {
		/** Asteroid Rock with patches of deepslate: coal, iron, copper, redstone, and the belt's own ores. */
		ROCKY(0.06, 0.03),
		/** Asteroid Rock and smooth basalt: twice the Meteoric Iron, plus iron and gold. */
		METALLIC(0.12, 0.02),
		/** Calcite and Asteroid Rock: Stardust, amethyst, lapis, and the belt's only diamonds and emeralds. */
		CRYSTAL(0.02, 0.08),
		/** Packed ice, Cryo Ice and rock: Frozen Methane, a little of everything. Commoner toward the belt's outer edge. */
		ICY(0.03, 0.02);

		public final double meteoric, stardust;

		Kind(double meteoric, double stardust) {
			this.meteoric = meteoric;
			this.stardust = stardust;
		}
	}

	/** One asteroid: centre, radius, its own salt, what it's made of, and whether it has a core / a cave. */
	public record Asteroid(double x, double y, double z, double r, long salt, Kind kind, boolean core, boolean hollow) {
		public Asteroid(double x, double y, double z, double r, long salt) {
			this(x, y, z, r, salt, Kind.ROCKY, false, false);
		}

		/** The radius of the ore heart (0 = none). */
		public double coreRadius() {
			return core ? Math.min(CORE_MAX_R, r * 0.3) : 0;
		}
	}

	/** One ore and its share. */
	private record Share(Block block, double share) {
	}

	private static Share[] ores(Kind k) {
		return switch (k) {
			case ROCKY -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, k.meteoric), new Share(SpaceBlocks.STARDUST_ORE, k.stardust),
					new Share(Blocks.DEEPSLATE_COAL_ORE, 0.04), new Share(Blocks.DEEPSLATE_IRON_ORE, 0.03), new Share(Blocks.DEEPSLATE_COPPER_ORE, 0.03),
					new Share(Blocks.DEEPSLATE_REDSTONE_ORE, 0.015) };
			case METALLIC -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, k.meteoric), new Share(SpaceBlocks.STARDUST_ORE, k.stardust),
					new Share(Blocks.DEEPSLATE_IRON_ORE, 0.05), new Share(Blocks.DEEPSLATE_GOLD_ORE, 0.025) };
			case CRYSTAL -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, k.meteoric), new Share(SpaceBlocks.STARDUST_ORE, k.stardust),
					new Share(Blocks.AMETHYST_BLOCK, 0.04), new Share(Blocks.DEEPSLATE_LAPIS_ORE, 0.03), new Share(Blocks.DEEPSLATE_DIAMOND_ORE, 0.0035),
					new Share(Blocks.DEEPSLATE_EMERALD_ORE, 0.0025) };
			case ICY -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, k.meteoric), new Share(SpaceBlocks.STARDUST_ORE, k.stardust),
					new Share(SpaceBlocks.FROZEN_METHANE, 0.04), new Share(Blocks.DEEPSLATE_IRON_ORE, 0.02), new Share(Blocks.DEEPSLATE_LAPIS_ORE, 0.015),
					new Share(Blocks.DEEPSLATE_DIAMOND_ORE, 0.002) };
		};
	}

	/** The ore heart: much richer; the rest of it is the kind's own rock. */
	private static Share[] coreOres(Kind k) {
		return switch (k) {
			case ROCKY -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, 0.35), new Share(SpaceBlocks.STARDUST_ORE, 0.2),
					new Share(Blocks.DEEPSLATE_REDSTONE_ORE, 0.1), new Share(Blocks.DEEPSLATE_DIAMOND_ORE, 0.04) };
			case METALLIC -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, 0.45), new Share(Blocks.DEEPSLATE_GOLD_ORE, 0.2),
					new Share(Blocks.DEEPSLATE_IRON_ORE, 0.15), new Share(SpaceBlocks.STARDUST_ORE, 0.1) };
			case CRYSTAL -> new Share[] { new Share(SpaceBlocks.STARDUST_ORE, 0.4), new Share(Blocks.AMETHYST_BLOCK, 0.2),
					new Share(Blocks.DEEPSLATE_DIAMOND_ORE, 0.06), new Share(Blocks.DEEPSLATE_EMERALD_ORE, 0.04) };
			case ICY -> new Share[] { new Share(SpaceBlocks.METEORIC_IRON_ORE, 0.25), new Share(SpaceBlocks.STARDUST_ORE, 0.25),
					new Share(Blocks.DEEPSLATE_DIAMOND_ORE, 0.04), new Share(SpaceBlocks.FROZEN_METHANE, 0.1) };
		};
	}

	/** Every block an asteroid of this kind can hold (tests, the worm's diet). */
	public static java.util.Set<Block> palette(Kind k) {
		java.util.Set<Block> out = new java.util.HashSet<>();
		for (Share s : ores(k)) {
			out.add(s.block);
		}
		for (Share s : coreOres(k)) {
			out.add(s.block);
		}
		out.add(SpaceBlocks.ASTEROID_ROCK);
		out.add(Blocks.COBBLED_DEEPSLATE);
		out.add(Blocks.SMOOTH_BASALT);
		out.add(Blocks.CALCITE);
		out.add(Blocks.BUDDING_AMETHYST);
		out.add(Blocks.PACKED_ICE);
		out.add(Blocks.BLUE_ICE);
		out.add(SpaceBlocks.CRYO_ICE);
		return out;
	}

	/** The share of the blocks at least 2 in that are this ore (tests and the Guidebook's numbers). */
	public static double share(Kind k, Block ore) {
		for (Share s : ores(k)) {
			if (s.block == ore) {
				return s.share;
			}
		}
		return 0;
	}

	private final long seed;
	private final SimplexNoise rough, patch, cave;

	public SpaceRocks(long seed) {
		this.seed = seed;
		this.rough = new SimplexNoise(RandomSource.create(seed ^ 0xA57E801DL));
		this.patch = new SimplexNoise(RandomSource.create(seed ^ 0x5EEDBA5EL));
		this.cave = new SimplexNoise(RandomSource.create(seed ^ 0xCA7EC0DEL));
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
		double e = edge(r, y) / 120.0;
		return Math.max(0, Math.min(1, e)) * ASTEROID_DENSITY;
	}

	/** Blocks to the nearest edge of the belt (negative outside). */
	public static double edge(double r, double y) {
		return Math.min(Math.min(r - SpaceBodies.BELT_INNER, SpaceBodies.BELT_OUTER - r), Math.min(y - SpaceBodies.BELT_MIN_Y, SpaceBodies.BELT_MAX_Y - y));
	}

	/** The biggest rock whose roughened outline still stays inside the belt here. */
	private static double roomFor(double cx, double cy, double cz) {
		return edge(Math.sqrt(cx * cx + cz * cz), cy) / (1 + ROUGH) - 0.5;
	}

	private Kind kind(long i, long j, long k, double horizontalR) {
		double icy = 0.10 + 0.16 * Math.max(0, Math.min(1, (horizontalR - SpaceBodies.BELT_INNER) / (SpaceBodies.BELT_OUTER - SpaceBodies.BELT_INNER)));
		double roll = hash(i, j, k, 6);
		return roll < icy ? Kind.ICY : roll < icy + 0.15 ? Kind.CRYSTAL : roll < icy + 0.4 ? Kind.METALLIC : Kind.ROCKY;
	}

	/** The asteroid of cell (i, j, k), or null. */
	public Asteroid asteroidAt(long i, long j, long k) {
		double cx = (i + 0.2 + 0.6 * hash(i, j, k, 1)) * ASTEROID_CELL;
		double cy = (j + 0.2 + 0.6 * hash(i, j, k, 2)) * ASTEROID_CELL;
		double cz = (k + 0.2 + 0.6 * hash(i, j, k, 3)) * ASTEROID_CELL;
		double hr = Math.sqrt(cx * cx + cz * cz);
		if (hash(i, j, k, 4) >= beltDensity(hr, cy)) {
			return null;
		}
		double r = hash(i, j, k, 7) < BIG_CHANCE ? NORMAL_MAX_R + 2 + hash(i, j, k, 5) * (ASTEROID_MAX_R - NORMAL_MAX_R - 2)
				: ASTEROID_MIN_R + Math.pow(hash(i, j, k, 5), 1.6) * (NORMAL_MAX_R - ASTEROID_MIN_R);
		r = Math.min(r, roomFor(cx, cy, cz));
		if (r < ASTEROID_MIN_R) {
			return null;
		}
		boolean core = r >= CORE_MIN_R && hash(i, j, k, 8) < CORE_CHANCE;
		boolean hollow = r >= HOLLOW_MIN_R && hash(i, j, k, 9) < HOLLOW_CHANCE;
		return new Asteroid(cx, cy, cz, r, i * 73856093L ^ j * 19349663L ^ k * 83492791L, kind(i, j, k, hr), core, hollow);
	}

	/** v0.18.2: the small rocks of cell (i, j, k), when it has no asteroid of its own. */
	public void clusterAt(long i, long j, long k, Consumer<Asteroid> out) {
		double cx = (i + 0.5) * ASTEROID_CELL, cy = (j + 0.5) * ASTEROID_CELL, cz = (k + 0.5) * ASTEROID_CELL;
		double hr = Math.sqrt(cx * cx + cz * cz), dens = beltDensity(hr, cy);
		if (dens <= 0 || asteroidAt(i, j, k) != null || hash(i, j, k, 30) >= CLUSTER_CHANCE * dens / ASTEROID_DENSITY) {
			return;
		}
		Kind kind = kind(i, j, k, hr);
		int n = 3 + (int) (hash(i, j, k, 31) * 4);
		for (int q = 0; q < n; q++) {
			double x = cx + (hash(i, j, k, 40 + q) - 0.5) * 18, y = cy + (hash(i, j, k, 50 + q) - 0.5) * 18, z = cz + (hash(i, j, k, 60 + q) - 0.5) * 18;
			double r = Math.min(CLUSTER_MIN_R + hash(i, j, k, 70 + q) * (CLUSTER_MAX_R - CLUSTER_MIN_R), roomFor(x, y, z));
			if (r >= CLUSTER_MIN_R) {
				out.accept(new Asteroid(x, y, z, r, i * 73856093L ^ j * 19349663L ^ k * 83492791L ^ (q + 1) * 2654435761L, kind, false, false));
			}
		}
	}

	/** Every asteroid (and cluster rock) whose box can reach blocks x0..x1, z0..z1. */
	public void asteroidsNear(int x0, int x1, int z0, int z1, Consumer<Asteroid> out) {
		double rMin = Math.sqrt(Math.min(sq(x0), sq(x1)) + Math.min(sq(z0), sq(z1)));
		if (x0 <= 0 && x1 >= 0) {
			rMin = Math.min(rMin, Math.sqrt(Math.min(sq(z0), sq(z1))));
		}
		if (z0 <= 0 && z1 >= 0) {
			rMin = Math.min(rMin, Math.sqrt(Math.min(sq(x0), sq(x1))));
		}
		double rMax = Math.sqrt(Math.max(sq(x0), sq(x1)) + Math.max(sq(z0), sq(z1)));
		if (rMax < SpaceBodies.BELT_INNER - 4 || rMin > SpaceBodies.BELT_OUTER + 4) {
			return;
		}
		int pad = (int) (ASTEROID_MAX_R * (1 + ROUGH)) + 2;
		long i0 = Math.floorDiv(x0 - pad, ASTEROID_CELL), i1 = Math.floorDiv(x1 + pad, ASTEROID_CELL);
		long k0 = Math.floorDiv(z0 - pad, ASTEROID_CELL), k1 = Math.floorDiv(z1 + pad, ASTEROID_CELL);
		long j0 = Math.floorDiv((long) SpaceBodies.BELT_MIN_Y, ASTEROID_CELL), j1 = Math.floorDiv((long) SpaceBodies.BELT_MAX_Y, ASTEROID_CELL);
		for (long i = i0; i <= i1; i++) {
			for (long k = k0; k <= k1; k++) {
				for (long j = j0; j <= j1; j++) {
					Asteroid a = asteroidAt(i, j, k);
					if (a != null) {
						out.accept(a);
					} else {
						clusterAt(i, j, k, out);
					}
				}
			}
		}
	}

	private static double sq(double v) {
		return v * v;
	}

	/** Where the way into a hollow asteroid points (a unit vector of its own). */
	private Vector3 door(Asteroid a) {
		double u = hash(a.salt, 1, 2, 91) * 2 - 1, t = hash(a.salt, 3, 4, 92) * Math.PI * 2, s = Math.sqrt(1 - u * u);
		return new Vector3(s * Math.cos(t), u * 0.5, s * Math.sin(t));
	}

	private record Vector3(double x, double y, double z) {
	}

	/** The asteroid's block at (x, y, z), or null for empty space (outside it, or its cave). */
	public BlockState asteroidBlock(Asteroid a, int x, int y, int z) {
		double dx = x + 0.5 - a.x, dy = y + 0.5 - a.y, dz = z + 0.5 - a.z;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double edge = a.r * (1 + ROUGH * rough.getValue(x / 6.0 + a.salt % 97, y / 6.0, z / 6.0));
		if (d >= edge) {
			return null;
		}
		double depth = edge - d, coreR = a.coreRadius();
		if (coreR > 0 && d < coreR) {
			return pick(coreOres(a.kind), hash(x, y, z, 13), 1, a, x, y, z);
		}
		if (a.hollow && (coreR <= 0 || d > coreR + 1.5)) {
			// a lumpy cave in the middle, and a tunnel out to the surface
			double hole = a.r * 0.5 * (1 + 0.35 * cave.getValue(x / 5.0 + a.salt % 61, y / 5.0, z / 5.0));
			Vector3 w = door(a);
			double along = dx * w.x + dy * w.y + dz * w.z;
			double ox = dx - w.x * along, oy = dy - w.y * along, oz = dz - w.z * along;
			boolean tunnel = along > 0 && ox * ox + oy * oy + oz * oz < 2.3 * 2.3;
			if (d < hole || tunnel) {
				return null;
			}
			if (a.kind == Kind.CRYSTAL && d < hole + 1.2) { // a geode's lining
				return hash(x, y, z, 14) < 0.08 ? Blocks.BUDDING_AMETHYST.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState();
			}
		}
		if (depth > 2) {
			double blob = hash(x >> 1, y >> 1, z >> 1, 11 + a.kind.ordinal());
			if (hash(x, y, z, 12) < BLOB_KEEP) {
				BlockState ore = pick(ores(a.kind), blob, BLOB_KEEP, null, x, y, z);
				if (ore != null) {
					return ore;
				}
			}
		}
		return rock(a, x, y, z);
	}

	/** {@code roll} through the shares (each scaled by 1 / keep); the kind's rock past them when {@code a} is given, else null. */
	private BlockState pick(Share[] shares, double roll, double keep, Asteroid a, int x, int y, int z) {
		double at = 0;
		for (Share s : shares) {
			at += s.share / keep;
			if (roll < at) {
				return s.block.defaultBlockState();
			}
		}
		return a == null ? null : rock(a, x, y, z);
	}

	/** The kind's own stone, in patches. */
	private BlockState rock(Asteroid a, int x, int y, int z) {
		double n = patch.getValue(x / 7.0 + a.salt % 89, y / 7.0, z / 7.0);
		return switch (a.kind) {
			case ROCKY -> n > 0.45 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
			case METALLIC -> n > 0.05 ? Blocks.SMOOTH_BASALT.defaultBlockState() : SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
			case CRYSTAL -> n > -0.15 ? Blocks.CALCITE.defaultBlockState() : SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
			case ICY -> n > 0.55 ? Blocks.BLUE_ICE.defaultBlockState()
					: n > 0.0 ? Blocks.PACKED_ICE.defaultBlockState() : n > -0.4 ? SpaceBlocks.CRYO_ICE.defaultBlockState() : SpaceBlocks.ASTEROID_ROCK.defaultBlockState();
		};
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
