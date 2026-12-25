import com.projecthero.mod.ironman.suit.flight.*;
import java.util.*;

/** v0.18.11 suit flight: the pathfinder alone, no Minecraft. Every answer is checked against a separate plain flood fill.
 *  node scratchpad/v01811/suit_flight/pure/run.js */
public class PathTests {
	/** A box world: '#' solid, unknown outside x/z when open==false. */
	static final class Box implements FlightGrid {
		final int w, h, d; final byte[] c; boolean edgeUnknown; int calls;
		Box(int w, int h, int d) { this.w = w; this.h = h; this.d = d; c = new byte[w * h * d]; }
		int i(int x, int y, int z) { return (x * d + z) * h + y; }
		boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d; }
		void set(int x, int y, int z, int v) { if (in(x, y, z)) c[i(x, y, z)] = (byte) v; }
		void fill(int x0, int y0, int z0, int x1, int y1, int z1, int v) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, v); }
		boolean solid(int x, int y, int z) { return in(x, y, z) ? c[i(x, y, z)] == 1 || c[i(x, y, z)] == 2 : y < 0 || !(y >= h && x >= 0 && z >= 0 && x < w && z < d); }
		public int info(int x, int y, int z) {
			calls++;
			if (x < 0 || z < 0 || x >= w || z >= d) return edgeUnknown ? UNKNOWN : SOLID;
			if (y < 0 || y > h + 8) return SOLID;
			if (y >= h) return FlightGrid.open(1, PLAIN | SKY);
			int v = c[i(x, y, z)];
			if (v == 1) return SOLID; if (v == 2) return SOLID | DOOR;
			boolean sky = true; for (int k = y + 1; k < h && sky; k++) sky = c[i(x, k, z)] == 0;
			return v == 5 ? FlightGrid.open(4, PLAIN | BREAK) : FlightGrid.open(v == 3 ? 40 : v == 4 ? 8 : 1, PLAIN | (sky ? SKY : 0));
		}
		public boolean link(int a, int b, int e, int f, int g, int j) { return true; }
	}
	static int ok, bad;
	static void check(boolean b, String what) { if (b) ok++; else { bad++; System.out.println("FAIL " + what); } }
	static PathSearch.Request rq(int sx, int sy, int sz, int tx, int ty, int tz) { var r = new PathSearch.Request(); r.starts = new long[] { FlightGrid.pack(sx, sy, sz) }; r.tx = tx; r.ty = ty; r.tz = tz; return r; }
	/** Independent flood: 6 ways. Returns {target reached, sky reached, component size}. */
	static int[] flood(Box b, int sx, int sy, int sz, int tx, int ty, int tz) {
		var seen = new BitSet(); int n = 0; var q = new ArrayDeque<int[]>(); q.add(new int[] { sx, sy, sz }); seen.set(key(b, sx, sy, sz)); int t = 0, sky = 0;
		if (b.solid(sx, sy, sz)) return new int[] { 0, 0, 0 };
		int[][] D = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
		while (!q.isEmpty()) { int[] c = q.poll(); n++; if (c[0] == tx && c[1] == ty && c[2] == tz) t = 1; if (c[1] >= b.h) sky = 1;
			for (int[] d : D) { int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2]; if (y > b.h + 8 || b.solid(x, y, z) || seen.get(key(b, x, y, z))) continue; seen.set(key(b, x, y, z)); q.add(new int[] { x, y, z }); } }
		return new int[] { t, sky, n };
	}
	static int key(Box b, int x, int y, int z) { return (x * b.d + z) * (b.h + 10) + y; }
	/** Every step of the path is one cell, through air, and never cuts a corner. */
	static boolean legal(Box b, long[] p) {
		for (int i = 0; i < p.length; i++) { int x = FlightGrid.x(p[i]), y = FlightGrid.y(p[i]), z = FlightGrid.z(p[i]); if (b.solid(x, y, z)) return false;
			if (i > 0) { int a = FlightGrid.x(p[i - 1]), c = FlightGrid.y(p[i - 1]), e = FlightGrid.z(p[i - 1]); if (Math.max(Math.abs(a - x), Math.max(Math.abs(c - y), Math.abs(e - z))) != 1) return false;
				for (int X = Math.min(a, x); X <= Math.max(a, x); X++) for (int Y = Math.min(c, y); Y <= Math.max(c, y); Y++) for (int Z = Math.min(e, z); Z <= Math.max(e, z); Z++) if (b.solid(X, Y, Z)) return false; } }
		return true;
	}
	static void both(String name, Box b, PathSearch.Request r, boolean wantFound) {
		var s = PathSearch.run(b, r); int[] f = flood(b, FlightGrid.x(r.starts[0]), FlightGrid.y(r.starts[0]), FlightGrid.z(r.starts[0]), r.tx, r.ty, r.tz);
		boolean truth = f[0] == 1 || r.sky >= 0 && f[1] == 1;
		check(truth == wantFound, name + ": the case itself is wrong (flood says " + truth + ")"); check(s.found() == truth, name + ": " + s.status()); check(legal(b, s.path()), name + ": illegal path");
		System.out.printf("%-28s %-6s cells %-7d cost %8.1f nodes %-8d %.1f ms%n", name, s.status(), s.path().length, s.cost(), s.nodes(), s.nanos() / 1e6);
	}
	public static void main(String[] a) {
		if (a[0].equals("hand")) { hand(); dig(); been(); } else if (a[0].equals("grow")) grow(Integer.parseInt(a[1]), Integer.parseInt(a[2])); else if (a[0].equals("hall")) hall(); else mazes(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
		System.out.println(String.join(" ", a) + ": ok " + ok + " bad " + bad); System.exit(bad == 0 ? 0 : 1);
	}
	/** Soft walls (4): as few as possible, six at most, and never while there is an open way. */
	static void dig() {
		for (int thick = 1; thick <= 8; thick++) {
			Box b = new Box(30, 10, 11); b.fill(0, 9, 0, 29, 9, 10, 1); b.fill(0, 0, 0, 29, 0, 10, 1); b.fill(10, 1, 0, 9 + thick, 8, 10, 5); var s = PathSearch.run(b, rq(3, 4, 5, 25, 4, 5));
			check(s.found() == thick <= 6, "dig " + thick + " thick: " + s.status()); if (s.found()) check(soft(b, s.path()) == thick, "dig " + thick + ": " + soft(b, s.path()) + " broken");
			b.fill(10, 1, 0, 9 + thick, 1, 0, 0); s = PathSearch.run(b, rq(3, 4, 5, 25, 4, 5)); check(s.found() && soft(b, s.path()) == 0, "an open way beside " + thick + " soft blocks wins");
		}
		Box b = new Box(30, 10, 31); b.fill(0, 9, 0, 29, 9, 30, 1); b.fill(0, 0, 0, 29, 0, 30, 1); b.fill(10, 1, 0, 15, 8, 30, 5); b.fill(10, 1, 28, 13, 8, 30, 0); var s = PathSearch.run(b, rq(3, 4, 2, 25, 4, 2));
		check(s.found() && soft(b, s.path()) == 2, "the thin place, though further: " + soft(b, s.path()));
	}
	/** A tunnel shut ahead, land not there behind: with "been" behind them they go to the shut end, not back. */
	static void been() {
		Box b = new Box(120, 5, 5); b.fill(0, 0, 0, 119, 4, 4, 1); b.fill(0, 1, 1, 110, 3, 3, 0); b.edgeUnknown = true;
		var q = rq(60, 2, 2, 118, 2, 2); var s = PathSearch.run(b, q); check(s.status() == PathSearch.Status.EDGE && FlightGrid.x(s.path()[s.path().length - 1]) == 0, "without: back to the open end");
		q = rq(60, 2, 2, 118, 2, 2); q.been = new java.util.HashSet<>(); for (int x = -1; x < 3; x++) for (int y = -1; y < 2; y++) for (int z = -1; z < 2; z++) q.been.add(FlightGrid.pack(x, y, z));
		s = PathSearch.run(b, q); check(s.status() == PathSearch.Status.EDGE && FlightGrid.x(s.path()[s.path().length - 1]) == 110, "with: up to the shut end, " + s.status());
	}
	static int soft(Box b, long[] p) { int n = 0; for (long c : p) n += b.in(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c)) && b.c[b.i(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c))] == 5 ? 1 : 0; return n; }
	static void hand() {
		for (int v : new int[] { 0, 1, -1, 2047, -2048, 33554431, -33554432 }) for (int y : new int[] { -2048, -64, 0, 319, 2047 }) { long c = FlightGrid.pack(v, y, -v - 1 < -33554432 ? 5 : -v - 1); check(FlightGrid.x(c) == v && FlightGrid.y(c) == y, "pack " + v + " " + y); }
		// U-shaped trap: straight at the target is a dead end
		Box b = new Box(60, 20, 60); b.fill(20, 0, 10, 40, 19, 10, 1); b.fill(20, 0, 10, 20, 19, 40, 1); b.fill(40, 0, 10, 40, 19, 40, 1); for (int x = 0; x < 60; x++) for (int z = 0; z < 60; z++) b.set(x, 19, z, 1);
		both("U trap", b, rq(30, 5, 30, 30, 5, 2), true);
		// a wall with one 1-block gap
		b = new Box(40, 20, 40); b.fill(20, 0, 0, 20, 19, 39, 1); b.fill(0, 19, 0, 39, 19, 39, 1); b.set(20, 3, 37, 0); both("1-block gap", b, rq(5, 5, 5, 35, 5, 5), true);
		b.set(20, 3, 37, 2); both("door shut", b, rq(5, 5, 5, 35, 5, 5), false);
		var r = rq(35, 5, 5, 5, 5, 5); r.breach = true; var s = PathSearch.run(b, r); int doors = 0, walls = 0; for (long c : s.path()) { int k = b.info(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c)); if ((k & 3) == 1) { if ((k & 32) != 0) doors++; else walls++; } } check(doors == 1 && walls == 0, "breach goes for the door, got " + doors + "/" + walls);
		// sealed room, then breach through the thin side
		b = new Box(40, 30, 40); b.fill(0, 0, 0, 39, 20, 39, 1); b.fill(10, 10, 10, 14, 13, 14, 0); r = rq(12, 11, 12, 30, 28, 30); r.sky = 0; both("sealed room", b, r, false);
		r.breach = true; s = PathSearch.run(b, r); walls = 0; for (long c : s.path()) if (b.solid(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c))) walls++; check(walls == 7, "breach takes the thinnest wall: " + walls);
		// spiral stair up out of the ground
		b = new Box(24, 60, 24); b.fill(0, 0, 0, 23, 49, 23, 1); int[][] ring = new int[16][]; int k = 0; for (int i = 0; i < 4; i++) ring[k++] = new int[] { 8 + i, 8 }; for (int i = 0; i < 4; i++) ring[k++] = new int[] { 12, 8 + i }; for (int i = 0; i < 4; i++) ring[k++] = new int[] { 12 - i, 12 }; for (int i = 0; i < 4; i++) ring[k++] = new int[] { 8, 12 - i };
		for (int i = 0; i < 48; i++) b.fill(ring[i % 16][0], 2 + i, ring[i % 16][1], ring[i % 16][0], 4 + i, ring[i % 16][1], 0); r = rq(8, 2, 8, 8, 58, 200); r.sky = 0; both("spiral stair", b, r, true);
		// overhang: the opening is under a lip
		b = new Box(50, 40, 50); b.fill(0, 0, 0, 24, 30, 49, 1); b.fill(25, 28, 0, 34, 30, 49, 1); b.fill(5, 10, 20, 24, 12, 22, 0); r = rq(6, 11, 21, 6, 38, 21); both("overhang", b, r, true);
		// ravine
		b = new Box(80, 60, 30); b.fill(0, 0, 0, 79, 49, 29, 1); for (int x = 5; x < 75; x++) { int z = 15 + (int) (5 * Math.sin(x / 7.0)); b.fill(x, 5, z, x, 49, z + 1, 0); } r = rq(6, 6, 15 + (int) (5 * Math.sin(6 / 7.0)), 74, 6, 15 + (int) (5 * Math.sin(74 / 7.0))); both("ravine", b, r, true);
		// a long, winding tunnel
		b = new Box(220, 12, 40); b.fill(0, 0, 0, 219, 11, 39, 1); int px = 2, pz = 20; var rnd = new Random(5); b.set(px, 5, pz, 0); while (px < 215) { if (rnd.nextInt(3) == 0) pz = Math.max(2, Math.min(37, pz + (rnd.nextBoolean() ? 1 : -1))); else px++; b.set(px, 5, pz, 0); } both("long tunnel", b, rq(2, 5, 20, px, 5, pz), true);
		// lava is flown round when there is a way
		b = new Box(30, 6, 30); b.fill(0, 5, 0, 29, 5, 29, 1); b.fill(10, 0, 0, 18, 4, 26, 3); s = PathSearch.run(b, rq(3, 2, 3, 26, 2, 3)); boolean lava = false; for (long c : s.path()) lava |= b.c[b.i(FlightGrid.x(c), Math.min(5, FlightGrid.y(c)), FlightGrid.z(c))] == 3; check(!lava, "round the lava"); b.fill(10, 0, 27, 18, 4, 29, 3); check(PathSearch.run(b, rq(3, 2, 3, 26, 2, 3)).found(), "through lava when nothing else");
		// a wide hole beats a crack beside it
		b = new Box(40, 16, 40); b.fill(20, 0, 0, 20, 15, 39, 1); b.fill(0, 15, 0, 39, 15, 39, 1); b.set(20, 5, 20, 0); b.fill(20, 4, 23, 20, 7, 26, 0); s = PathSearch.run(b, rq(12, 5, 20, 28, 5, 20)); boolean crack = false; for (long c : s.path()) crack |= FlightGrid.x(c) == 20 && FlightGrid.z(c) == 20; check(!crack, "wide hole beats the crack");
		// unknown edge
		b = new Box(30, 20, 30); b.fill(0, 19, 0, 29, 19, 29, 1); b.edgeUnknown = true; s = PathSearch.run(b, rq(5, 5, 5, 500, 5, 5)); check(s.status() == PathSearch.Status.EDGE && FlightGrid.x(s.path()[s.path().length - 1]) == 29, "edge toward the target: " + s.status());
	}
	/** Many seeds; a moving target in each. */
	static void mazes(int from, int to) {
		Random rnd; Box b; PathSearch.Request r; PathSearch.Result s;
		long worst = 0; int found = 0, sealed = 0;
		for (int seed = from; seed < to; seed++) {
			rnd = new Random(seed); b = new Box(33, 33, 33); double fill = 0.25 + 0.4 * rnd.nextDouble(); boolean cave = rnd.nextBoolean();
			if (cave) { b.fill(0, 0, 0, 32, 32, 32, 1); for (int worm = 0; worm < 6; worm++) { double x = rnd.nextInt(33), y = rnd.nextInt(33), z = rnd.nextInt(33), yaw = rnd.nextDouble() * 6, pitch = 0; for (int i = 0; i < 60; i++) { double rad = 0.5 + rnd.nextDouble() * 1.2; for (int X = (int) (x - rad); X <= x + rad; X++) for (int Y = (int) (y - rad); Y <= y + rad; Y++) for (int Z = (int) (z - rad); Z <= z + rad; Z++) b.set(X, Y, Z, 0); yaw += rnd.nextGaussian() * .4; pitch = pitch * .8 + rnd.nextGaussian() * .3; x += Math.cos(yaw); z += Math.sin(yaw); y += pitch; } } }
			else for (int i = 0; i < b.c.length; i++) b.c[i] = (byte) (rnd.nextDouble() < fill ? 1 : 0);
			int[] p = new int[6]; for (int j = 0; j < 2; j++) for (int tries = 0; tries < 4000; tries++) { p[j * 3] = rnd.nextInt(33); p[j * 3 + 1] = rnd.nextInt(33); p[j * 3 + 2] = rnd.nextInt(33); if (!b.solid(p[j * 3], p[j * 3 + 1], p[j * 3 + 2])) break; }
			for (int move = 0; move < 2; move++) { r = rq(p[0], p[1], p[2], p[3], p[4], p[5]); if ((seed & 1) == 0) r.sky = 5;
				s = PathSearch.run(b, r); int[] f = flood(b, p[0], p[1], p[2], p[3], p[4], p[5]); boolean truth = f[0] == 1 || r.sky >= 0 && f[1] == 1;
				check(s.found() == truth, "maze " + seed + " says " + s.status() + " truth " + truth); check(legal(b, s.path()), "maze " + seed + " path"); if (!s.found()) { check(s.status() == PathSearch.Status.SEALED, "maze " + seed + " sealed"); sealed++; } else found++; worst = Math.max(worst, s.nanos());
				p[3] = Math.min(32, p[3] + 1); }
		}
		System.out.printf("mazes: %d with a way, %d without, slowest %.1f ms%n", found, sealed, worst / 1e6);
	}
	/** An open hall of 2 million cells flooded to the end. */
	/** Land that turns up bit by bit: a look carried on from the last one must end as a fresh look over everything does, for far less work. */
	static void grow(int from, int to) {
		long resumed = 0, fresh = 0, bites = 0;
		for (int n = from; n < to; n++) {
			var rnd = new Random(n * 77L + 5); var b = new Box(96, 12 + rnd.nextInt(20), 96); double dens = 0.2 + rnd.nextDouble() * 0.25; boolean roof = rnd.nextInt(3) > 0;
			for (int i = 0; i < b.c.length; i++) b.c[i] = (byte) (rnd.nextDouble() < dens ? 1 : 0);
			if (roof) b.fill(0, b.h - 1, 0, 95, b.h - 1, 95, 1); b.fill(0, 0, 0, 95, 0, 95, 1);
			if (roof && rnd.nextInt(2) == 0) b.set(rnd.nextInt(96), b.h - 1, rnd.nextInt(96), 0);
			b.fill(47, 5, 47, 49, 6, 49, 0); int tx = rnd.nextInt(96), tz = rnd.nextInt(96), ty = 1 + rnd.nextInt(b.h - 3); b.set(tx, ty, tz, 0);
			boolean[] there = new boolean[36]; there[2 * 6 + 2] = there[2 * 6 + 3] = there[3 * 6 + 2] = there[3 * 6 + 3] = true;
			var g = new FlightGrid() {
				public int info(int x, int y, int z) { return x >= 0 && z >= 0 && x < 96 && z < 96 && !there[(x >> 4) * 6 + (z >> 4)] ? UNKNOWN : b.info(x, y, z); }
				public boolean link(int a, int q, int e, int f, int h, int j) { return true; }
			};
			PathSearch kept = null; PathSearch.Result res = null; float sky = rnd.nextBoolean() ? 0f : -1f;
			for (int round = 0; round < 40; round++) {
				if (n % 4 == 0 && round == 2) { int k; do { tx = rnd.nextInt(96); tz = rnd.nextInt(96); ty = 1 + rnd.nextInt(b.h - 3); } while (b.solid(tx, ty, tz)); } // the player walks on
				var q = rq(48, 5, 48, tx, ty, tz); q.sky = sky; q.keep = true; q.from = kept; q.wanted = new HashSet<>(); int was = b.calls;
				if (n % 2 == 0) { q.keepLimit = true; q.maxNodes = 1500; } // in small bites, each carrying on from the last
				res = PathSearch.run(g, q); kept = q.kept;
				for (int bite = 0; bite < 400 && res.status() == PathSearch.Status.LIMIT; bite++) { var m = rq(48, 5, 48, tx, ty, tz); m.sky = sky; m.keep = m.keepLimit = m.sameLand = true; m.from = kept; m.wanted = q.wanted; m.maxNodes = res.nodes() + 1500; res = PathSearch.run(g, m); kept = m.kept; bites++; }
				resumed += b.calls - was;
				check(legal(b, res.path()), "grow " + n + ": illegal path in round " + round);
				var one = rq(48, 5, 48, tx, ty, tz); one.sky = sky; was = b.calls; var all = PathSearch.run(g, one); fresh += b.calls - was;
				check(all.found() == res.found() && (all.status() == PathSearch.Status.SEALED) == (res.status() == PathSearch.Status.SEALED), "grow " + n + " round " + round + ": carried on " + res.status() + ", fresh " + all.status());
				if (all.found()) check(res.cost() < all.cost() * 2.5f + 20, "grow " + n + ": a long way round, " + res.cost() + " against " + all.cost());
				if (res.status() != PathSearch.Status.EDGE) break;
				var list = new ArrayList<>(q.wanted); Collections.sort(list); int add = 1 + rnd.nextInt(3);
				for (int i = 0; i < add && !list.isEmpty(); i++) { long w = list.remove(rnd.nextInt(list.size())); there[FlightGrid.x(w) * 6 + FlightGrid.z(w)] = true; }
			}
			int[] f = flood(b, 48, 5, 48, tx, ty, tz); check((f[0] == 1 || sky >= 0 && f[1] == 1) == res.found(), "grow " + n + ": the flood disagrees with " + res.status());
		}
		System.out.println("grow: blocks looked at " + resumed + " carried on, " + fresh + " starting over, " + bites + " more bites");
	}
	static void hall() {
		Box b = new Box(200, 60, 200); b.fill(0, 59, 0, 199, 59, 199, 1); b.fill(150, 20, 150, 152, 22, 152, 1); var r = rq(5, 5, 5, 151, 21, 151); r.maxNodes = 5_000_000; r.maxNanos = 60_000_000_000L; var s = PathSearch.run(b, r); System.out.printf("flood of %d cells: %.0f ms (%s)%n", s.nodes(), s.nanos() / 1e6, s.status()); check(s.status() == PathSearch.Status.SEALED, "hall");
	}
}
