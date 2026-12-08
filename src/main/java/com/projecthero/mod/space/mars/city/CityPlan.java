package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.18.2: the plan of one Martian city: the shape of its cavern, its streets, everything that stands in it and everyone who lives in
 * it. Made once from the world's terrain seed (a fraction of a second, {@link MarsCities#plan} keeps it), then each chunk draws its own
 * piece ({@link CityPainter}).
 *
 * <pre>
 *   BOWL    terraces falling in rings to a great arena, with a ring canal round it
 *   RIFT    a chasm with a lava river cuts the city in two; bridges join it
 *   SPIRE   a lake with a tower on its island that reaches the roof
 * </pre>
 * Plans are drawn with the grand gate at the south ({@code u, v}: east, south from the centre) and turned by {@link #turn} quarter turns.
 * Round every city the rock rises in three tall steps ("tiers") with a ledge street and cliff homes on each; the gates open on the top
 * one, {@link #gateY}, and the grand stair comes down from it.
 */
public final class CityPlan {
	public enum Style {
		BOWL, RIFT, SPIRE
	}

	enum District {
		HOMES, MARKET, CRAFTS, GARDENS, BARRACKS, FARMS
	}

	/** Half the side of the grid; nothing of the cavern is further from the centre. */
	public static final int HALF = 272;
	static final int N = HALF * 2;
	/** The last terrace's edge (before the noise), a tier's ledge, its height, and the avenue's half width. */
	static final int RADIUS = 212, LEDGE = 8, TIER = 13, TIERS = 3, AVENUE = 6;
	static final byte ROCK = 0, LOT = 1, STREET = 2, PLAZA = 3, WATER = 4, LAVA = 5, FARM = 6, SHELF = 7, MARK = 8;
	static final int ROOF = -76;

	interface Draw {
		void draw(Canvas c);
	}

	record Part(int ax, int az, int bx, int bz, Draw draw) {
	}

	/** A box of ground, both ends included. */
	public record Box(int ax, int ay, int az, int bx, int by, int bz) {
		static Box of(int ax, int ay, int az, int bx, int by, int bz) {
			return new Box(Math.min(ax, bx), Math.min(ay, by), Math.min(az, bz), Math.max(ax, bx), Math.max(ay, by), Math.max(az, bz));
		}

		public boolean has(int x, int y, int z) {
			return x >= ax && x <= bx && y >= ay && y <= by && z >= az && z <= bz;
		}
	}

	/** One way down: the well (a round shaft to the gate hall), where on the surface it starts, and how far from its middle the outer door is. */
	public record Way(int x, int z, int surface, int turn, boolean grand, boolean open, int door) {
	}

	public final int cx, cz, turn;
	public final long seed;
	public final Style style;
	public final int gateY, last;
	/** Twice the Y of a column's top block, +1 if a slab lies on it. */
	final short[] ground = new short[N * N];
	final short[] roof = new short[N * N];
	final byte[] kind = new byte[N * N];
	private final BitSet taken = new BitSet(N * N);
	private final Map<Long, List<Part>> parts = new HashMap<>();
	public final List<Way> ways = new ArrayList<>();
	/** The tunnels, vaults and gate passages (forbidden), and the wells and halls before them (the warning). */
	public final List<Box> secret = new ArrayList<>(), approach = new ArrayList<>();
	public final List<CityFolk.Resident> people = new ArrayList<>();
	/** The arenas: the client fills their seats (see {@link CityCrowd}). */
	public final List<CityCrowd.Arena> arenas = new ArrayList<>();
	/** Street spots people stroll to. */
	public final List<BlockPos> walks = new ArrayList<>();
	final SplittableRandom random;
	private final SimplexNoise noise;
	private final int[][] terraces;

	CityPlan(PlanetTerrain terrain, int cx, int cz, Style style, long seed) {
		this.cx = cx;
		this.cz = cz;
		this.style = style;
		this.seed = seed;
		this.random = new SplittableRandom(seed);
		this.turn = random.nextInt(4);
		this.noise = new SimplexNoise(RandomSource.create(seed));
		this.terraces = switch (style) {
			case BOWL -> new int[][] { { 0, -226 }, { 97, -224 }, { 128, -216 }, { 160, -208 }, { 190, -200 } };
			case RIFT -> new int[][] { { 0, -214 }, { 84, -207 }, { 140, -199 } };
			case SPIRE -> new int[][] { { 0, -218 }, { 136, -211 }, { 178, -204 } };
		};
		this.last = terraces[terraces.length - 1][1];
		this.gateY = last + TIER * TIERS;
		shape();
		new CityLayout(this, terrain).build();
	}

	// ------------------------------------------------------------------ frames

	static int turnX(int u, int v, int t) {
		return switch (t & 3) {
			case 0 -> u;
			case 1 -> -v;
			case 2 -> -u;
			default -> v;
		};
	}

	static int turnZ(int u, int v, int t) {
		return switch (t & 3) {
			case 0 -> v;
			case 1 -> u;
			case 2 -> -v;
			default -> -u;
		};
	}

	/** World X / Z of a plan spot. */
	int wx(int u, int v) {
		return cx + turnX(u, v, turn);
	}

	int wz(int u, int v) {
		return cz + turnZ(u, v, turn);
	}

	int u(int x, int z) {
		return turnX(x - cx, z - cz, -turn);
	}

	int v(int x, int z) {
		return turnZ(x - cx, z - cz, -turn);
	}

	int index(int x, int z) {
		int i = x - cx + HALF, j = z - cz + HALF;
		return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
	}

	byte kind(int x, int z) {
		int i = index(x, z);
		return i < 0 ? ROCK : kind[i];
	}

	/** The top block of a cavern column. */
	int top(int x, int z) {
		int i = index(x, z);
		return i < 0 || kind[i] == ROCK ? ROOF : ground[i] >> 1;
	}

	double noise(double x, double y, double z) {
		return noise.getValue(x, y, z);
	}

	double hash(int x, int y, int z) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0x165667B19E3779F9L ^ seed;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Is this spot inside the cavern, {@code rim} blocks of its rock included? */
	public boolean cavern(int x, int y, int z, int rim) {
		if (y > ROOF + 10 || y < MarsDeep.BOTTOM) {
			return false;
		}
		for (int dx = -rim; dx <= rim; dx += Math.max(1, rim)) {
			for (int dz = -rim; dz <= rim; dz += Math.max(1, rim)) {
				int i = index(x + dx, z + dz);
				if (i >= 0 && kind[i] != ROCK && y <= roof[i] + rim) {
					return true;
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ the cavern

	/** Where the last terrace ends in this direction. */
	double radius(double u, double v) {
		double d = Math.max(1, Math.hypot(u, v));
		// straight by the four gates, so that their halls meet the rock squarely
		double straight = Math.min(Math.abs(u), Math.abs(v)) / d, k = CityMath.smooth(0.08, 0.3, straight);
		return RADIUS + 11 * k * noise(u / d * 1.6, 3, v / d * 1.6);
	}

	/** How far (u, v) is up the terraces: from the centre, or from the rift. */
	double rank(int u, int v) {
		return style == Style.RIFT ? Math.abs(rift(u, v)) : Math.hypot(u, v);
	}

	/** Across the rift, signed. */
	double rift(int u, int v) {
		return v + 13 * Math.sin(u / 47.0) * CityMath.smooth(20, 70, Math.abs(u));
	}

	private int terrace(double rank) {
		int y = terraces[0][1];
		for (int[] t : terraces) {
			if (rank >= t[0]) {
				y = t[1];
			}
		}
		return y;
	}

	/** The same, where a street climbs: each step is a ramp of half blocks, cut into the terrace above. In half blocks. */
	private int ramp(double rank) {
		int y = terraces[0][1] * 2;
		for (int[] t : terraces) {
			if (rank >= t[0]) {
				y = Math.min(t[1] * 2, y + (int) (rank - t[0]) + 1);
			}
		}
		return y;
	}

	static final int RIFT_HALF = 21, LAKE_IN = 52, LAKE_OUT = 92, CANAL_IN = 91, CANAL_OUT = 97;

	private void shape() {
		double gate = radius(0, 1);
		for (int j = 0; j < N; j++) {
			for (int i = 0; i < N; i++) {
				int x = cx - HALF + i, z = cz - HALF + j, u = u(x, z), v = v(x, z), at = j * N + i;
				double r = Math.hypot(u, v), edge = radius(u, v), out = r - edge;
				if (out >= TIERS * LEDGE) {
					continue;
				}
				double rank = rank(u, v), roofK = r / (edge + TIERS * LEDGE);
				int g = terrace(rank) * 2;
				byte k = LOT;
				if (out >= 0) {
					g = (last + TIER * (1 + (int) (out / LEDGE))) * 2;
					k = SHELF;
				} else if (street(u, v, r, rank)) {
					k = STREET;
					g = ramp(rank);
				} else if (ring(rank)) {
					k = STREET;
				}
				switch (style) {
					case RIFT -> {
						if (rank < RIFT_HALF) {
							k = LAVA;
							g = (rank < RIFT_HALF - 5 + 2 * noise(x / 9.0, 0, z / 9.0) ? -251 : rank < RIFT_HALF - 1.5 ? -247 : -236 + (int) (4 * noise(x / 12.0, 2, z / 12.0))) * 2;
						}
					}
					case SPIRE -> {
						if (r >= LAKE_IN && r < LAKE_OUT && k != STREET) {
							k = WATER;
							g = (int) (-222 - 7 * Math.sin((r - LAKE_IN) / (LAKE_OUT - LAKE_IN) * Math.PI)) * 2;
						} else if (r < LAKE_IN) {
							k = PLAZA;
						}
					}
					case BOWL -> {
						if (r < 72) {
							k = MARK; // the arena
							g = -246 * 2;
						} else if (r < CANAL_IN) {
							k = PLAZA;
						} else if (r < CANAL_OUT && k != STREET) {
							k = WATER;
							g = -229 * 2;
						}
					}
				}
				// the ramps between the tiers: three wide, against the cliff they climb
				if (k == SHELF || k == LOT || k == STREET) {
					for (int t = 0; t < TIERS; t++) {
						double in = out - t * LEDGE;
						if (in >= -3.4 && in < 0 && out < TIERS * LEDGE && (t > 0 || g == last * 2)) {
							for (int q = 0; q < 8; q++) {
								double a = Math.PI / 2 * (q >> 1) + ((q & 1) == 0 ? 0.34 : -0.34) + (t - 1) * 0.16 * ((q & 1) == 0 ? 1 : -1);
								double s = angle(Math.atan2(v, u) - a) * r * ((q & 1) == 0 ? 1 : -1) + 13;
								if (s >= 0 && s < TIER * 2) {
									g = (last + TIER * t) * 2 + (int) s + 1;
									k = SHELF;
								}
							}
						}
					}
				}
				// the look-out and the grand stair
				if (v > 0 && Math.abs(u) <= 17 && v >= gate + 3 && out > -20) {
					g = gateY * 2;
					k = PLAZA;
				} else if (v > 0 && Math.abs(u) <= AVENUE + 1 && v < gate + 3) {
					int stair = gateY * 2 - (int) (gate + 3 - v);
					if (stair > g && k != LAVA) {
						g = stair;
						k = STREET;
					}
				}
				double roofY = ROOF - 46 * Math.pow(roofK, 2.6) + 4 * noise(x / 34.0, 7, z / 34.0) - 2;
				double drip = noise(x / 11.0, 9, z / 11.0);
				if (drip > 0.55) {
					roofY -= (drip - 0.55) * 34 * (1 - 0.4 * roofK);
				}
				kind[at] = k;
				ground[at] = (short) g;
				roof[at] = (short) Math.max(roofY, (g >> 1) + 8);
			}
		}
	}

	private static double angle(double a) {
		return a - 2 * Math.PI * Math.floor((a + Math.PI) / (2 * Math.PI));
	}

	/** The streets that climb the terraces. */
	private boolean street(int u, int v, double r, double rank) {
		if (style == Style.RIFT) {
			int m = Math.floorMod(u + 30, 60) - 30;
			return Math.abs(u) <= AVENUE || Math.abs(m) <= 3 && Math.abs(u) > 20;
		}
		if (r < 40) {
			return false;
		}
		if (Math.abs(u) <= AVENUE) {
			return true;
		}
		return Math.abs(v) <= 4 || Math.abs(Math.abs(u) - Math.abs(v)) <= 4;
	}

	/** The streets along the terraces. */
	private boolean ring(double rank) {
		for (int i = 0; i < terraces.length; i++) {
			double in = rank - (style == Style.RIFT && i == 0 ? RIFT_HALF + 2 : style == Style.SPIRE && i == 0 ? LAKE_OUT : terraces[i][0]);
			if (in >= 0 && in < 6.5 && (i > 0 || style != Style.BOWL)) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ building

	void add(int ax, int az, int bx, int bz, Draw d) {
		Part p = new Part(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz), d);
		for (int x = p.ax >> 4; x <= p.bx >> 4; x++) {
			for (int z = p.az >> 4; z <= p.bz >> 4; z++) {
				parts.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> new ArrayList<>()).add(p);
			}
		}
	}

	List<Part> parts(int chunkX, int chunkZ) {
		return parts.getOrDefault((long) chunkX << 32 | chunkZ & 0xFFFFFFFFL, List.of());
	}

	/** Levels a rectangle for a landmark and takes it. */
	void level(int ax, int az, int bx, int bz, int y, byte k) {
		for (int x = ax; x <= bx; x++) {
			for (int z = az; z <= bz; z++) {
				int i = index(x, z);
				if (i >= 0 && kind[i] != ROCK) {
					ground[i] = (short) (y * 2);
					kind[i] = k;
				}
			}
		}
	}

	void take(int ax, int az, int bx, int bz) {
		for (int z = az; z <= bz; z++) {
			int a = index(ax, z);
			if (a >= 0) {
				taken.set(a, a + bx - ax + 1);
			}
		}
	}

	boolean taken(int x, int z) {
		int i = index(x, z);
		return i < 0 || taken.get(i);
	}

	/** A rectangle of free building ground, all on one level. */
	boolean lot(int ax, int az, int bx, int bz) {
		int i0 = index(ax, az), i1 = index(bx, bz);
		if (i0 < 0 || i1 < 0 || kind[i1] != LOT || kind[i0] != LOT || ground[i0] != ground[i1]) {
			return false;
		}
		for (int z = az; z <= bz; z++) {
			int row = index(ax, z);
			for (int i = row; i <= row + bx - ax; i++) {
				if (kind[i] != LOT || ground[i] != ground[i0] || taken.get(i)) {
					return false;
				}
			}
		}
		return true;
	}

	boolean road(int x, int z, int y) {
		byte k = kind(x, z);
		return (k == STREET || k == PLAZA || k == SHELF) && Math.abs(top(x, z) - y) <= 1;
	}
}
