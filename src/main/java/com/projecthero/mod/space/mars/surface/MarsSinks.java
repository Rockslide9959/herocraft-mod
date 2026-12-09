package com.projecthero.mod.space.mars.surface;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.city.MarsCities;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Mars: the great sinkholes. Round pits, about 42 blocks across with their crater, where a broad ramp spirals down the wall
 * into a cavern at Y {@link #FLOOR}, in the deep caverns where the Martians take people. A low wall runs along the ramp's inner edge;
 * bone and brick posts with glowing crystal stand round the rim, and magma glows in the walls on the way down.
 *
 * <p>One in most {@link #CELL}-block squares of new ground, kept off old ground, Olympus, the dunes, the canyons, the
 * plateaus and the cities. Pure maths of the seed: {@link #carve} runs per column, after the column's own blocks are in.
 */
public final class MarsSinks {
	/** Grid and jitter: one site per cell, so about one every 420 blocks. */
	public static final int CELL = 420, JITTER = 130;
	/** The shaft's open middle, the shaft's wall, the crater's edge on level ground (wider on uneven), and the cavern at the bottom. */
	public static final int INNER = 6, OUTER = 15, MOUTH = 21, ROOM = 24;
	/** Blocks of drop per turn of the ramp, and its thickness: the rest is headroom. */
	public static final int PITCH = 20, THICK = 3;
	/** The cavern's floor and height. */
	public static final int FLOOR = -55, ROOM_HIGH = 13;
	/** No sinkhole this close to a city's middle (its tombs and wells). */
	private static final int CITY_CLEAR = 340;
	/** Spots tried per square, and the most the ground round one may rise and fall (the crater cuts the rest back). */
	private static final int TRIES = 8, RELIEF = 22;

	/** A sinkhole: its middle, the Y its ramp starts at, and the way the ramp starts. */
	public record Site(int x, int z, int top, double phase, int relief) {
		/** The crater's edge: wider where the ground round it is uneven, so the crater always reaches the top. */
		public int mouth() {
			return OUTER + Math.max(MOUTH - OUTER, relief + 2);
		}

		/** A spot on the cavern's floor (tests and films). */
		public int[] bottom() {
			return new int[] { x + (OUTER + 4), FLOOR + 1, z };
		}
	}

	private final PlanetTerrain t;
	private final Map<Long, Optional<Site>> sites = new ConcurrentHashMap<>();

	MarsSinks(PlanetTerrain t) {
		this.t = t;
	}

	/** The sinkhole of grid cell (i, j), or null. */
	public Site site(long i, long j) {
		return sites.computeIfAbsent(i * 0x1F1F1F1FL ^ j, k -> Optional.ofNullable(find(i, j))).orElse(null);
	}

	/** The sinkhole whose crater or cavern could reach this column, or null. */
	public Site near(int x, int z) {
		long i = Math.floorDiv(x, CELL), j = Math.floorDiv(z, CELL);
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				Site s = site(a, b);
				if (s != null && Math.abs(s.x - x) <= s.mouth() + 3 && Math.abs(s.z - z) <= s.mouth() + 3) {
					return s;
				}
			}
		}
		return null;
	}

	private Site find(long i, long j) {
		long seed = t.seed();
		if (hash(seed, i, j, 0) < 0.1) {
			return null; // a few squares have none
		}
		Site best = null;
		for (int k = 0; k < TRIES && (best == null || best.relief > 8); k++) { // a few spots per square: the levellest wins
			int x = (int) (i * CELL + CELL / 2 + (hash(seed, i, j, 1 + 2 * k) * 2 - 1) * JITTER), z = (int) (j * CELL + CELL / 2 + (hash(seed, i, j, 2 + 2 * k) * 2 - 1) * JITTER);
			Site s = at(x, z, hash(seed, i, j, 3));
			best = s != null && (best == null || s.relief < best.relief) ? s : best;
		}
		return best;
	}

	private Site at(int x, int z, double phase) {
		if (t.mars().map().noShaft(x, z)) {
			return null;
		}
		long ci = Math.floorDiv(x, MarsCities.CELL), cj = Math.floorDiv(z, MarsCities.CELL);
		for (long a = ci - 1; a <= ci + 1; a++) {
			for (long b = cj - 1; b <= cj + 1; b++) {
				int[] c = MarsCities.centre(t, a, b);
				if (Math.hypot(c[0] - x, c[1] - z) < CITY_CLEAR) {
					return null;
				}
			}
		}
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int k = 0; k < 17; k++) {
			double ang = k * Math.PI / 8, r = k == 16 ? 0 : MOUTH + 3;
			int px = x + (int) Math.round(Math.cos(ang) * r), pz = z + (int) Math.round(Math.sin(ang) * r);
			PlanetTerrain.Column c = t.column(px, pz);
			if (c.fresh < 1 || c.canyon > 0.15 || c.plateau > 0.02 || c.mesa > 0.1 || c.olympus > 0 || c.duneSea > 0 || c.crystal > 0) {
				return null;
			}
			int h = t.surfaceHeight(px, pz);
			low = Math.min(low, h);
			high = Math.max(high, h);
		}
		return high - low > RELIEF || low < 30 || low > 150 ? null : new Site(x, z, low, phase, high - low);
	}

	private static double hash(long seed, long i, long j, int salt) {
		long h = i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed * 0x5851F42D4C957F2DL;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	// ------------------------------------------------------------------ the shape

	/** What the sinkhole puts at (x, y, z): null leaves the column's own block. Pure: the tests walk it. */
	public BlockState at(Site s, int x, int y, int z) {
		double dx = x + 0.5 - s.x, dz = z + 0.5 - s.z, d = Math.hypot(dx, dz);
		double ragged = 1.5 * (t.hash(x, z, 811) - 0.5);
		if (d >= OUTER + ragged && d < s.mouth() + ragged) { // the crater: a slope of one up for one out
			if (y > s.top + (d - OUTER) * 1.1) {
				return AIR;
			}
			return y > FLOOR + ROOM_HIGH || d >= ROOM ? null : room(x, y, z, d);
		}
		if (d >= OUTER + ragged) {
			return d < ROOM + 2 && y <= FLOOR + ROOM_HIGH + 2 ? room(x, y, z, d) : null;
		}
		if (y > s.top) {
			return AIR;
		}
		if (y <= FLOOR) {
			return y > FLOOR - 3 ? FLOOR_ROCK : null;
		}
		if (d < INNER) {
			return AIR;
		}
		double a = Math.atan2(dz, dx) / (2 * Math.PI) - s.phase;
		a -= Math.floor(a);
		double u = (s.top - y) / (double) PITCH - a;
		double under = (u - Math.floor(u)) * PITCH; // how far below the ramp's surface over this block
		if (under < 0.5) {
			return SLAB;
		}
		if (under < THICK) {
			return d > OUTER - 1.2 && Math.floorMod(y, 6) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState() : RAMP;
		}
		if (d < INNER + 1 && under >= PITCH - 1) {
			return WALL; // the low wall along the inner edge
		}
		if (d > OUTER - 2.2 && under < THICK + 1 && t.hash3(x, y, z, 812) < 0.08) { // old bones lying on the ramp by the wall
			return Blocks.BONE_BLOCK.defaultBlockState();
		}
		return AIR;
	}

	/** The cavern at the bottom: a low dome with a few pillars. */
	private BlockState room(int x, int y, int z, double d) {
		double roof = FLOOR + ROOM_HIGH * Math.sqrt(Math.max(0, 1 - Math.pow(d / ROOM, 2))) + 2 * (t.hash(x, z, 813) - 0.5);
		if (y <= FLOOR) {
			return y > FLOOR - 3 ? FLOOR_ROCK : null;
		}
		if (d >= ROOM) {
			return null;
		}
		if (y < roof) {
			return d > OUTER + 2 && t.hash(x / 3, z / 3, 814) < 0.06 ? RAMP : AIR;
		}
		return y < roof + 2 ? RAMP : null;
	}

	/** Carves the column (x, z): {@code out[y - minY]}, which covers the whole build height, as in {@code PlanetTerrain.fillColumn}. */
	public void carve(int x, int z, int minY, int top, BlockState[] out) {
		Site s = near(x, z);
		if (s == null) {
			return;
		}
		double d = Math.hypot(x + 0.5 - s.x, z + 0.5 - s.z);
		int hi = Math.min(out.length - 1 + minY, Math.max(top, s.top) + 30);
		for (int y = Math.max(minY, FLOOR - 3); y <= hi; y++) {
			BlockState b = at(s, x, y, z);
			if (b != null) {
				out[y - minY] = b;
			}
		}
		if (d >= s.mouth() + 1 && d < s.mouth() + 2.2 && Math.floorMod((int) Math.round(Math.atan2(z + 0.5 - s.z, x + 0.5 - s.x) * 8 / Math.PI), 2) == 0
				&& t.hash(x, z, 815) < 0.5) {
			int g = top + 1; // a post at the rim
			for (int k = 0; k < 3 && g + k - minY < out.length; k++) {
				out[g + k - minY] = k == 0 ? Blocks.BONE_BLOCK.defaultBlockState() : SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState();
			}
			if (g + 3 - minY < out.length) {
				out[g + 3 - minY] = SpaceBlocks.BRIGHT_CANYON_CRYSTAL.defaultBlockState();
			}
		}
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private final BlockState RAMP = SpaceBlocks.MARTIAN_ROCK.defaultBlockState(), WALL = SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState(),
			FLOOR_ROCK = SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState(),
			SLAB = SpaceBlocks.MARTIAN_ROCK_SLAB.defaultBlockState().trySetValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM);
}
