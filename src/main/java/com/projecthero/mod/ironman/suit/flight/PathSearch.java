package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * v0.18.11 suit flight: A* through the air of a {@link FlightGrid}, one block a step, 26 ways. Pure and self-contained; run on
 * {@link SearchPool}'s threads.
 *
 * <p>A search ends at the target cell or, when {@link Request#sky} is set, at the first cell with open sky above it that is worth
 * leaving from (climb + the way over the top are counted in). Cells beside walls cost a little more, so wide openings win over cracks.
 * With {@link Request#breach} it may also go through solid cells at a price nothing in the open ever reaches: that tells where the
 * shortest way <i>would</i> be, closed doors first, and so where to wait outside.
 */
public final class PathSearch {
	public enum Status {
		/** The path ends at the target. */
		TARGET,
		/** The path ends under open sky. */
		SKY,
		/** Everything reachable was looked at and neither is among it: there is no way. */
		SEALED,
		/** No way inside the known world, but the search ran into unloaded blocks. */
		EDGE,
		/** Out of nodes or time. */
		LIMIT
	}

	/** What to look for. {@code starts}: packed cells; the target is one cell; {@code sky}: extra cost of a way over the top, or -1. */
	public static final class Request {
		public long[] starts;
		public int tx, ty, tz;
		/** Leaving into the sky is allowed; the value is what the far side still costs (0 if not known). Negative = not allowed. */
		public float sky = -1f;
		/** Height to climb to before going over the top. */
		public int cruiseY;
		public boolean breach;
		public int maxNodes = 1_500_000;
		public long maxNanos = 2_500_000_000L;
		/** Above 1 looks harder in the target's direction (faster, a touch longer paths). */
		public float greed = 1.12f;
		/** Extra cost of a coarse (8-block) cell already tried on this trip, or null. */
		public java.util.function.LongToDoubleFunction tried;
		/** A cell to look out for, and whether it was among those reached (filled in; exact when the answer is SEALED). */
		public long home;
		public boolean homeReached;
		/** Places (16 x 16 x 16, packed) they came through: unknown land beside those is only the way back, so EDGE never ends there. Or null. */
		public java.util.Set<Long> been;
		/** Filled with the unknown columns of 16 x 16 the search ran into ({@link FlightGrid#pack} of their x, 0, z), or null. */
		public java.util.Set<Long> wanted;
		/** Keep what an EDGE answer has explored in {@link #kept}, so the next look can carry on from there. */
		public boolean keep;
		/** Keep it after a LIMIT answer too. */
		public boolean keepLimit;
		public PathSearch kept;
		/** What an earlier look over the same grid (with land added since) kept. Used when it began in the same place. */
		public PathSearch from;
		/** No land was added since {@link #from}: the cells at the edge of what is known needn't look round again. */
		public boolean sameLand;
		/** Filled in: the least it cost to get to land that wasn't there (infinite when none was touched). */
		public float edge = Float.POSITIVE_INFINITY;
	}

	/** {@code path}: packed cells from a start to the end (for EDGE / LIMIT the best cell to carry on from). */
	public record Result(Status status, long[] path, float cost, int nodes, boolean touchedUnknown, long nanos) {
		public boolean found() {
			return status == Status.TARGET || status == Status.SKY;
		}
	}

	/** What a solid cell costs a {@link Request#breach} search: a closed door is tried before any wall. */
	static final float DOOR_COST = 20_000f, WALL_COST = 100_000f;
	/**
	 * A cell to dig through ({@link FlightGrid#BREAK}) costs its own cost times this, far more than any open way: so as few as possible. And
	 * no way costs more than {@code DIG_MOST} in all: six blocks (4 each) and a door or two.
	 */
	static final float DIG_COST = 5_000f, DIG_MOST = 138_000f;

	/** Opening a door on the way, in blocks of plain air: worth a short way round, no more. */
	static final float HINGE_COST = 6f;

	private static final int[] DX = new int[26], DY = new int[26], DZ = new int[26];
	private static final float[] LEN = new float[26];
	static {
		int i = 0;
		// the six faces first
		int[][] f = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
		for (int[] d : f) {
			set(i++, d[0], d[1], d[2]);
		}
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 1) {
						set(i++, x, y, z);
					}
				}
			}
		}
	}

	private static void set(int i, int x, int y, int z) {
		DX[i] = x;
		DY[i] = y;
		DZ[i] = z;
		LEN[i] = (float) Math.sqrt(x * x + y * y + z * z);
	}

	// ------------------------------------------------------------------ pages: 16x16x16 cells of search state

	private static final class Page {
		final float[] g = new float[4096];
		final int[] info = new int[4096];
		/** Direction we came from (0..25), 26 = a start; +64 once expanded. */
		final byte[] from = new byte[4096];

		void clear() {
			Arrays.fill(g, Float.POSITIVE_INFINITY);
			Arrays.fill(info, 0);
			Arrays.fill(from, (byte) 0);
		}
	}

	private static final ThreadLocal<ArrayDeque<Page>> SPARE = ThreadLocal.withInitial(ArrayDeque::new);
	private static final int SPARE_MAX = 700;
	/** Page flag in {@code info}: the wall count is already in the cost. */
	private static final int WEIGHED = 1 << 30;
	/** What 0..6 walls round a cell add to it (sixteenths): a one-block crack counts for four blocks. */
	private static final int[] WALLS = { 0, 2, 4, 8, 48, 52, 52 };

	private final FlightGrid grid;
	private Request rq;
	/** Cells that touched land that wasn't there. */
	private long[] border = new long[256];
	private int borderN;
	private int before;
	private float bestNear = Float.POSITIVE_INFINITY;
	private long nearCell;
	private long[] keys = new long[256];
	private Page[] pages = new Page[256];
	private int pageCount;
	private long lastKey = Long.MIN_VALUE;
	private Page last;

	private float[] heapF = new float[4096];
	private long[] heapC = new long[4096];
	private int heapN;

	private PathSearch(FlightGrid grid, Request rq) {
		this.grid = grid;
		this.rq = rq;
	}

	public static Result run(FlightGrid grid, Request rq) {
		PathSearch s = rq.from != null && rq.from.fits(grid, rq) ? rq.from : new PathSearch(grid, rq);
		rq.from = null;
		try {
			return s.search(rq);
		} finally {
			if (rq.kept == null) {
			ArrayDeque<Page> spare = SPARE.get();
			for (Page p : s.pages) {
				if (p != null && spare.size() < SPARE_MAX) {
					spare.push(p);
				}
			}
			}
		}
	}

	private boolean fits(FlightGrid g, Request r) {
		return g == grid && r.breach == rq.breach && r.sky >= 0f == rq.sky >= 0f && r.tried == null && rq.tried == null && Arrays.equals(r.starts, rq.starts);
	}

	private Page page(int x, int y, int z) {
		long key = FlightGrid.pack(x >> 4, y >> 4, z >> 4);
		if (key == lastKey) {
			return last;
		}
		int mask = keys.length - 1, i = hash(key) & mask;
		while (pages[i] != null && keys[i] != key) {
			i = i + 1 & mask;
		}
		Page p = pages[i];
		if (p == null) {
			p = SPARE.get().poll();
			if (p == null) {
				p = new Page();
			}
			p.clear();
			keys[i] = key;
			pages[i] = p;
			if (++pageCount * 2 > keys.length) {
				grow();
			}
		}
		lastKey = key;
		last = p;
		return p;
	}

	private static int hash(long k) {
		k *= 0x9E3779B97F4A7C15L;
		return (int) (k ^ k >>> 32) & 0x7FFFFFFF;
	}

	private void grow() {
		long[] ok = keys;
		Page[] op = pages;
		keys = new long[ok.length * 2];
		pages = new Page[ok.length * 2];
		int mask = keys.length - 1;
		for (int j = 0; j < ok.length; j++) {
			if (op[j] != null) {
				int i = hash(ok[j]) & mask;
				while (pages[i] != null) {
					i = i + 1 & mask;
				}
				keys[i] = ok[j];
				pages[i] = op[j];
			}
		}
	}

	private static int idx(int x, int y, int z) {
		return (x & 15) << 8 | (z & 15) << 4 | y & 15;
	}

	/** The grid's answer, asked once a cell. */
	private int raw(int x, int y, int z) {
		Page p = page(x, y, z);
		int i = idx(x, y, z), v = p.info[i];
		if (v == 0) {
			v = grid.info(x, y, z);
			if ((v & FlightGrid.KIND) != FlightGrid.UNKNOWN) { // (it may be there the next time round)
				p.info[i] = v;
			}
		}
		return v;
	}

	/** As {@link #raw} with the walls round the cell added to its cost (once). */
	private int weighed(int x, int y, int z) {
		int v = raw(x, y, z);
		if ((v & WEIGHED) != 0 || (v & FlightGrid.KIND) != FlightGrid.OPEN || (v & FlightGrid.BREAK) != 0) {
			return v;
		}
		int walls = 0;
		for (int d = 0; d < 6; d++) {
			if ((raw(x + DX[d], y + DY[d], z + DZ[d]) & FlightGrid.KIND) == FlightGrid.SOLID) {
				walls++;
			}
		}
		if (walls > 0) {
			int c = (v & FlightGrid.COST_MASK) >>> FlightGrid.COST_SHIFT;
			c = Math.min(0x3FF, c + WALLS[walls]);
			v = v & ~FlightGrid.COST_MASK | c << FlightGrid.COST_SHIFT;
		}
		v |= WEIGHED;
		page(x, y, z).info[idx(x, y, z)] = v;
		return v;
	}

	// ------------------------------------------------------------------ the heap

	private void push(float f, long c) {
		if (heapN == heapF.length) {
			heapF = Arrays.copyOf(heapF, heapN * 2);
			heapC = Arrays.copyOf(heapC, heapN * 2);
		}
		int i = heapN++;
		while (i > 0) {
			int up = i - 1 >> 1;
			if (heapF[up] <= f) {
				break;
			}
			heapF[i] = heapF[up];
			heapC[i] = heapC[up];
			i = up;
		}
		heapF[i] = f;
		heapC[i] = c;
	}

	private long pop() {
		long out = heapC[0];
		float f = heapF[--heapN];
		long c = heapC[heapN];
		int i = 0;
		while (true) {
			int k = i * 2 + 1;
			if (k >= heapN) {
				break;
			}
			if (k + 1 < heapN && heapF[k + 1] < heapF[k]) {
				k++;
			}
			if (heapF[k] >= f) {
				break;
			}
			heapF[i] = heapF[k];
			heapC[i] = heapC[k];
			i = k;
		}
		heapF[i] = f;
		heapC[i] = c;
		return out;
	}

	// ------------------------------------------------------------------ the search

	private float straight(int x, int y, int z) {
		float dx = x - rq.tx, dy = y - rq.ty, dz = z - rq.tz;
		return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private float flat(int x, int z) {
		float dx = x - rq.tx, dz = z - rq.tz;
		return (float) Math.sqrt(dx * dx + dz * dz);
	}

	/** Never more than what is really left (times {@code greed}): straight there, or sideways only when the sky may carry us. */
	private float guess(int x, int y, int z) {
		return rq.greed * (rq.sky >= 0f ? Math.min(straight(x, y, z), flat(x, z) + rq.sky) : straight(x, y, z));
	}

	private Result search(Request now) {
		long t0 = System.nanoTime();
		int nodes = before;
		boolean carryOn = before > 0;
		rq = now;
		boolean unknown = false;
		float bestSky = Float.POSITIVE_INFINITY, bestEdge = Float.POSITIVE_INFINITY;
		long skyCell = 0L, edgeCell = 0L;
		boolean any = carryOn;
		if (carryOn) {
			// everything explored stays as it is; only the cells at the edge of what was known look round again
			Page p = page(rq.tx, rq.ty, rq.tz);
			int i = idx(rq.tx, rq.ty, rq.tz);
			if ((p.from[i] & 64) != 0) { // (the target moved to where it has been already)
				p.from[i] &= ~64;
				push(0f, FlightGrid.pack(rq.tx, rq.ty, rq.tz));
			}
			int n = rq.sameLand ? 0 : borderN;
			for (int k = 0; rq.sameLand && k < borderN; k++) {
				long c = border[k];
				int x = FlightGrid.x(c), y = FlightGrid.y(c), z = FlightGrid.z(c);
				float e = page(x, y, z).g[idx(x, y, z)] + 1.3f * straight(x, y, z);
				unknown = true;
				if (e < bestEdge && !been(x, y, z)) {
					bestEdge = e;
					edgeCell = c;
				}
			}
			borderN = rq.sameLand ? borderN : 0;
			for (int k = 0; k < n; k++) {
				long c = border[k];
				int x = FlightGrid.x(c), y = FlightGrid.y(c), z = FlightGrid.z(c);
				p = page(x, y, z);
				i = idx(x, y, z);
				if ((p.from[i] & 64) != 0) {
					p.from[i] &= ~64;
					push(p.g[i] + guess(x, y, z), c);
				}
			}
		}
		for (long c : carryOn ? new long[0] : rq.starts) {
			int x = FlightGrid.x(c), y = FlightGrid.y(c), z = FlightGrid.z(c);
			if (!rq.breach && (raw(x, y, z) & FlightGrid.KIND) != FlightGrid.OPEN) {
				continue;
			}
			Page p = page(x, y, z);
			int i = idx(x, y, z);
			p.g[i] = 0f;
			p.from[i] = 26;
			push(guess(x, y, z), c);
			any = true;
			nearCell = c;
		}
		if (!any) {
			return new Result(Status.SEALED, new long[0], 0f, 0, false, System.nanoTime() - t0);
		}
		Status status = null;
		long end = 0L;
		while (heapN > 0) {
			float f = heapF[0];
			if (f >= bestSky) {
				status = Status.SKY;
				end = skyCell;
				break;
			}
			long c = pop();
			int x = FlightGrid.x(c), y = FlightGrid.y(c), z = FlightGrid.z(c);
			Page p = page(x, y, z);
			int i = idx(x, y, z);
			if ((p.from[i] & 64) != 0) {
				continue;
			}
			p.from[i] |= 64;
			float g = p.g[i];
			if (x == rq.tx && y == rq.ty && z == rq.tz) {
				status = Status.TARGET;
				end = c;
				break;
			}
			nodes++;
			if (nodes >= rq.maxNodes || (nodes & 1023) == 0 && System.nanoTime() - t0 > rq.maxNanos) {
				status = Status.LIMIT;
				p.from[i] &= ~64; // (this one is still to do)
				push(f, c);
				break;
			}
			int info = raw(x, y, z);
			if (rq.sky >= 0f && (info & FlightGrid.SKY) != 0) {
				float over = g + Math.max(0, rq.cruiseY - y) + flat(x, z) + rq.sky;
				if (over < bestSky) {
					bestSky = over;
					skyCell = c;
				}
			}
			float near = straight(x, y, z);
			if (near < bestNear) {
				bestNear = near;
				nearCell = c;
			}
			boolean plain = (info & FlightGrid.PLAIN) != 0;
			boolean solidHere = (info & FlightGrid.KIND) != FlightGrid.OPEN;
			boolean edge = false;
			for (int d = 0; d < 26; d++) {
				if (d >= 6 && !plain) {
					break; // only straight steps out of a partly filled cell
				}
				int nx = x + DX[d], ny = y + DY[d], nz = z + DZ[d];
				int ni = weighed(nx, ny, nz);
				int kind = ni & FlightGrid.KIND;
				float step = LEN[d];
				if (kind == FlightGrid.UNKNOWN) {
					unknown = true;
					rq.edge = Math.min(rq.edge, g);
					if (!edge && rq.keep) {
						edge = true;
						if (borderN == border.length) {
							border = Arrays.copyOf(border, borderN * 2);
						}
						border[borderN++] = c;
					}
					if (d < 6) {
						if (rq.wanted != null) {
							rq.wanted.add(FlightGrid.pack(nx >> 4, 0, nz >> 4));
						}
						float e = g + 1.3f * near + tried(x, y, z);
						if (e < bestEdge && !been(x, y, z)) {
							bestEdge = e;
							edgeCell = c;
						}
					}
					continue;
				}
				if (kind == FlightGrid.SOLID) {
					if (!rq.breach || d >= 6) {
						continue;
					}
					step += (ni & FlightGrid.DOOR) != 0 ? DOOR_COST : WALL_COST;
				} else {
					if (d >= 6) {
						if ((ni & (FlightGrid.PLAIN | FlightGrid.BREAK)) != FlightGrid.PLAIN || !clear(x, y, z, d)) {
							continue;
						}
					} else if (!solidHere && (!plain || (ni & FlightGrid.PLAIN) == 0) && !grid.link(x, y, z, nx, ny, nz)) {
						if (!rq.breach) {
							continue;
						}
						step += DOOR_COST;
					}
					step = (ni & FlightGrid.HINGE) != 0 ? step + HINGE_COST : (ni & FlightGrid.BREAK) != 0 ? step + DIG_COST * FlightGrid.cost(ni) : step * FlightGrid.cost(ni);
				}
				if (rq.tried != null) {
					step += LEN[d] * tried(nx, ny, nz);
				}
				float ng = g + step;
				if (ng > DIG_MOST && !rq.breach && (ni & (FlightGrid.KIND | FlightGrid.BREAK | FlightGrid.HINGE)) == (FlightGrid.OPEN | FlightGrid.BREAK)) {
					continue; // too much to dig through
				}
				Page np = page(nx, ny, nz);
				int n = idx(nx, ny, nz);
				if (ng < np.g[n] && (np.from[n] & 64) == 0) {
					np.g[n] = ng;
					np.from[n] = (byte) d;
					push(ng + guess(nx, ny, nz), FlightGrid.pack(nx, ny, nz));
				}
			}
		}
		if (status == null) {
			if (bestSky < Float.POSITIVE_INFINITY) {
				status = Status.SKY;
				end = skyCell;
			} else {
				status = unknown ? Status.EDGE : Status.SEALED;
			}
		}
		if (status == Status.LIMIT && bestSky < Float.POSITIVE_INFINITY) {
			status = Status.SKY; // good enough: a way out is a way out
			end = skyCell;
		}
		if (status == Status.EDGE) {
			end = edgeCell != 0L ? edgeCell : nearCell;
		} else if (status == Status.LIMIT || status == Status.SEALED) {
			end = nearCell;
		}
		if (rq.keep && status == Status.EDGE || rq.keepLimit && status == Status.LIMIT) {
			before = Math.max(1, nodes);
			rq.kept = this;
		}
		if (rq.home != 0L) {
			int hx = FlightGrid.x(rq.home), hy = FlightGrid.y(rq.home), hz = FlightGrid.z(rq.home);
			rq.homeReached = (page(hx, hy, hz).from[idx(hx, hy, hz)] & 64) != 0;
		}
		long[] path = trace(end);
		int ex = FlightGrid.x(end), ey = FlightGrid.y(end), ez = FlightGrid.z(end);
		return new Result(status, path, page(ex, ey, ez).g[idx(ex, ey, ez)], nodes, unknown, System.nanoTime() - t0);
	}

	private boolean been(int x, int y, int z) {
		return rq.been != null && rq.been.contains(FlightGrid.pack(x >> 4, y >> 4, z >> 4));
	}

	private float tried(int x, int y, int z) {
		return rq.tried == null ? 0f : (float) rq.tried.applyAsDouble(FlightGrid.pack(x >> 3, y >> 3, z >> 3));
	}

	/** A diagonal step: every cell of the little box it crosses must be plain air. */
	private boolean clear(int x, int y, int z, int d) {
		int dx = DX[d], dy = DY[d], dz = DZ[d];
		return (dx == 0 || plain(x + dx, y, z)) && (dy == 0 || plain(x, y + dy, z)) && (dz == 0 || plain(x, y, z + dz))
				&& (dx == 0 || dy == 0 || plain(x + dx, y + dy, z)) && (dx == 0 || dz == 0 || plain(x + dx, y, z + dz))
				&& (dy == 0 || dz == 0 || plain(x, y + dy, z + dz));
	}

	private boolean plain(int x, int y, int z) {
		return (raw(x, y, z) & (FlightGrid.PLAIN | FlightGrid.BREAK)) == FlightGrid.PLAIN;
	}

	private long[] trace(long end) {
		long[] out = new long[64];
		int n = 0;
		int x = FlightGrid.x(end), y = FlightGrid.y(end), z = FlightGrid.z(end);
		while (true) {
			if (n == out.length) {
				out = Arrays.copyOf(out, n * 2);
			}
			out[n++] = FlightGrid.pack(x, y, z);
			int d = page(x, y, z).from[idx(x, y, z)] & 63;
			if (d >= 26) {
				break;
			}
			x -= DX[d];
			y -= DY[d];
			z -= DZ[d];
		}
		long[] path = new long[n];
		for (int i = 0; i < n; i++) {
			path[i] = out[n - 1 - i];
		}
		return path;
	}
}
