package com.projecthero.mod.space.worldgen;

import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Moon update: the shape of <b>the Maw</b>, the great round pit in the Shadow Craters where the Moon's boss is fought.
 * Pure column code called by {@link PlanetTerrain#fillColumn}.
 *
 * <pre>
 *   lip      a raised ring (Y 73) with 15 pale fangs leaning in over the hole, and one gap: the top of the way down
 *   throat   ringed walls that narrow (the gullet, with small inward teeth) and open again below
 *   ledge    a path about 6 wide spiralling 1.25 times round the wall, from the gap to the floor, 1 down every 5 steps
 *   floor    Y -8, level, clear to 43 blocks from the centre, lit by glowing blue cracks; the marker at its centre
 * </pre>
 */
public final class MoonMaw {
	static final int FLOOR = MoonRegions.MAW_FLOOR, LIP = MoonRegions.MAW_LIP;
	/** The floor is level and empty inside this radius. */
	public static final int CLEAR_RADIUS = 43;
	static final double TURNS = 1.25, LEDGE = 6;
	static final int FANGS = 16, LEDGE_ROOM = 6;
	/** {height above the floor 0..1, wall radius}. */
	private static final double[][] WALL = { { 0, 51 }, { 0.08, 55 }, { 0.35, 57 }, { 0.62, 53 }, { 0.74, 51 }, { 0.88, 54 }, { 1, 59 } };

	private MoonMaw() {
	}

	/** The wall's base radius at height {@code y}. */
	static double wall(double y) {
		double t = Math.max(0, Math.min(1, (y - FLOOR) / (double) (LIP - FLOOR)));
		for (int i = 1; i < WALL.length; i++) {
			if (t <= WALL[i][0]) {
				double f = PlanetTerrain.smooth(WALL[i - 1][0], WALL[i][0], t);
				return WALL[i - 1][1] + (WALL[i][1] - WALL[i - 1][1]) * f;
			}
		}
		return WALL[WALL.length - 1][1];
	}

	/** The spiral ledge's top at angle {@code a} (0..1 of a turn) on its {@code lap}-th lap, or NaN past its end. */
	public static double ledgeY(double a, int lap) {
		double p = (a + lap) / TURNS;
		return p > 1 ? Double.NaN : LIP - (LIP - FLOOR) * p;
	}

	/** The middle of the ledge at that height, as a distance from the centre. */
	public static double ledgeRadius(double y) {
		return wall(y) - LEDGE / 2;
	}

	/** The ground round the Maw ({@code d} from its centre): the open ground {@code h} blended into the lip. */
	static double ground(double d, double h) {
		double flat = MoonRegions.MAW_GROUND + (LIP - MoonRegions.MAW_GROUND + 0.5) * (1 - PlanetTerrain.smooth(66, 96, d));
		return flat + (h - flat) * PlanetTerrain.smooth(96, MoonRegions.MAW_CLEAR, d);
	}

	/**
	 * Rewrites one column of the Maw centred on (cx, cz). {@code out[y - minY]}; {@code top} is the column's natural top. Returns the
	 * highest Y it may have written.
	 */
	static int carve(PlanetTerrain t, int x, int z, int cx, int cz, int minY, int top, BlockState[] out) {
		double dx = x - cx, dz = z - cz, d = Math.sqrt(dx * dx + dz * dz);
		if (d > MoonRegions.MAW_HALF) {
			return top;
		}
		double a = Math.atan2(dz, dx) / (2 * Math.PI);
		a -= Math.floor(a);
		double ux0 = dx / Math.max(1, d), uz0 = dz / Math.max(1, d);
		BlockState rock = SpaceBlocks.SHADOW_ROCK.defaultBlockState(), frost = SpaceBlocks.LUNAR_FROST.defaultBlockState(),
				crystal = SpaceBlocks.BLUE_MOON_CRYSTAL.defaultBlockState(), smooth = SpaceBlocks.POLISHED_SHADOW_ROCK.defaultBlockState();
		double[] ledge = { ledgeY(a, 0), ledgeY(a, 1) };
		// shadow rock all round the hole, however deep
		for (int y = FLOOR - 4; y <= top; y++) {
			out[y - minY] = rock;
		}
		for (int y = FLOOR + 1; y <= Math.max(top, LIP); y++) {
			double r = wall(y) + 2.2 * t.wallNoise(ux0 * 7, y / 9.0, uz0 * 7) + 1.1 * Math.sin(y * 2 * Math.PI / 11);
			for (double ly : ledge) {
				if (!Double.isNaN(ly) && y > Math.floor(ly) && y <= Math.floor(ly) + LEDGE_ROOM) {
					r = Math.max(r, wall(ly)); // the path is never pinched
				}
			}
			if (d >= r) {
				if (y <= top && d < r + 1.6) {
					double v = t.wallNoise(ux0 * 4 + 30, y / 16.0, uz0 * 4);
					if (Math.abs(v) < 0.045 && t.hash3(x, y, z, 231) < 0.7) {
						out[y - minY] = crystal; // veins down the wall
					} else if (v > 0.45 || (Math.floorMod(y, 11) == 8 && t.hash3(x, y, z, 232) < 0.5)) {
						out[y - minY] = frost;
					}
				}
				continue;
			}
			out[y - minY] = null;
			if (d < CLEAR_RADIUS) {
				continue;
			}
			for (double ly : ledge) {
				if (Double.isNaN(ly)) {
					continue;
				}
				int lt = (int) Math.floor(ly);
				double inner = wall(ly) - LEDGE;
				// a shelf that gets thicker toward the wall
				if (y <= lt && y > lt - 2 - (d - inner) * 0.7 && d > inner) {
					boolean rim = y == lt && d - inner < 1;
					out[y - minY] = rim && Math.floorMod((int) Math.floor(a * 314), 13) == 0 ? crystal : rim ? smooth : rock;
				}
			}
		}
		// the floor
		if (d < 60) {
			BlockState f = rock;
			if (d < CLEAR_RADIUS + 4) {
				f = d < 3.5 || Math.floorMod((int) Math.round(d), 12) == 6 ? smooth : t.wallNoise(x / 11.0, 5, z / 11.0) > 0.42 ? frost : rock;
				for (int i = 0; i < 9 && d > 4; i++) {
					double off = a - (i / 9.0 + 0.03 * Math.sin(d / 6.0 + i * 2.1));
					off -= Math.floor(off);
					off = Math.min(off, 1 - off) * 2 * Math.PI * d;
					if (off < 0.75 && t.hash3(x, FLOOR, z, 233) < 0.62) {
						f = crystal;
					}
				}
			}
			out[FLOOR - minY] = f;
			if (d > CLEAR_RADIUS + 1 && out[FLOOR + 1 - minY] == null && t.hash3(x, FLOOR, z, 234) < 0.09) {
				out[FLOOR + 1 - minY] = SpaceBlocks.BLUE_MOON_CRYSTAL_CLUSTER.defaultBlockState();
			}
		}
		int high = Math.max(top, LIP);
		// the fangs: pale, curved, leaning in over the hole. Fang 0 is left out: the way down starts there
		for (int i = 1; i < FANGS; i++) {
			double fa = i / (double) FANGS * 2 * Math.PI, ux = Math.cos(fa), uz = Math.sin(fa);
			double along = dx * ux + dz * uz, side = -dx * uz + dz * ux;
			if (along < 40 || Math.abs(side) > 5) {
				continue;
			}
			double len = 15 + 7 * t.hash(cx + i, cz, 236);
			for (int y = LIP - 6; y <= LIP + len; y++) {
				double k = Math.max(0, (y - LIP) / len);
				double c = 64 - 13 * k * k, w = 4.2 * Math.pow(1 - k, 0.8) + 0.35;
				if ((along - c) * (along - c) / 1.3 + side * side <= w * w && !nearLedge(ledge, y, d)) {
					out[y - minY] = k < 0.12 + 0.12 * t.hash3(x, y, z, 237) ? rock : Blocks.CALCITE.defaultBlockState();
					high = Math.max(high, y);
				}
			}
		}
		// the gullet's small teeth, pointing in and a little down
		for (int i = 0; i < 26; i++) {
			double ga = (i + 0.5) / 26.0 * 2 * Math.PI, ux = Math.cos(ga), uz = Math.sin(ga);
			double along = dx * ux + dz * uz, side = -dx * uz + dz * ux;
			if (along < 41 || along > 54 || Math.abs(side) > 3) {
				continue;
			}
			double base = 45 + 3 * t.hash(cx + i, cz, 238), k = (54 - along) / 13;
			double w = 2.3 * (1 - k) + 0.3, cy = base - 4 * k * k;
			for (int y = (int) (cy - 4); y <= cy + 4; y++) {
				if ((y - cy) * (y - cy) + side * side <= w * w && !nearLedge(ledge, y, d)) {
					out[y - minY] = Blocks.CALCITE.defaultBlockState();
				}
			}
		}
		return high;
	}

	/** Whether (y, d) is on the path or in its headroom (nothing may grow there). */
	private static boolean nearLedge(double[] ledge, int y, double d) {
		for (double ly : ledge) {
			if (!Double.isNaN(ly) && y >= Math.floor(ly) - 1 && y <= Math.floor(ly) + LEDGE_ROOM && d < wall(ly) + 0.5) {
				return true;
			}
		}
		return false;
	}
}
