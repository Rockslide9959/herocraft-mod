package com.projecthero.mod.client.ironman.nano;

import java.util.*;

/**
 * v0.18.11 Mk XII nanotech: the suit-up and suit-down as data and maths, no drawing (the approved preview's own engine). Works in model pixels on the in-game boxes (player model: head, body,
 * arms, legs; base layer 0.05 px out, outer layer 0.25 px, helmet 0.5 px). Everything is a function of time, so it can be scrubbed.
 *
 *   PATHS  : the frame, polylines on the box faces, each hanging off a point of its parent, all starting at the chest unit
 *   CELLS  : the body surface in half-texel scales; one Dijkstra run from the lines gives every scale its place in the growth
 *   PLATES : rectangles of the suit's own texels, each growing from one edge
 *
 * Axes: +x = the wearer's right, +y up, -z forward. Face letters R F L B T D. (u, v) = texels on that face, as in the skin texture.
 */
final class NanoRig {
	static final int SUB = 2;
	static final int R = 0, F = 1, L = 2, B = 3, T = 4, D = 5;
	static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;

	// ---- times of the suit-up (s): the tap, the skeleton, the under-armour, the armour with the helmet last (user, 2026-12-27: about 4 s, three phases) ----
	static final double TAP = .27, WAKE = .28, FRAME0 = .35, FRAME = .90, FRAME_END = FRAME0 + FRAME, UNDER0 = 1.32, PLATE0 = 2.42;
	/** The plates' timetable was drawn up for a slower suit-up: how much quicker it runs. */
	static final double PACE = .66;
	static final double FACE = PLATE0 + 1.68 * PACE, EYES = 3.75;
	// ---- times of the suit-down (s): the armour, the under-armour, the skeleton, into the unit ----
	static final double D_EYES = .12, D_BREAK = .28, D_BREAK_SPAN = .72, D_UNDER = 1.80, D_UNDER_END = 2.68, D_LINES = 2.78, D_LINES_LEN = .80, D_SHUT = 3.58;

	/** name, texture origin of base and outer layer, size, box centre, pivot, how far the wearer's own outer layer stands off */
	record Part(int id, int bu, int bv, int ou, int ov, int w, int h, int d, double cx, double cy, double cz, double px, double py, double pz, double outer) {
		/** The same part on slim arms: one pixel narrower on the outer side, the texels squeezed. */
		Part slim() { return id != RARM && id != LARM ? this : new Part(id, bu, bv, ou, ov, w, h, d, cx - Math.signum(cx) * .5, cy, cz, px, py, pz, outer); }
		int fw(int f) { return f == R || f == L ? d : w; }
		int fh(int f) { return f >= T ? d : h; }
		int texU(int f, boolean o) { int u = o ? ou : bu; return switch (f) { case R -> u; case F -> u + d; case L -> u + d + w; case B -> u + 2 * d + w; case T -> u + d; default -> u + d + w; }; }
		int texV(int f, boolean o) { return (o ? ov : bv) + (f >= T ? 0 : d); }
	}
	static final Part[] PARTS = {
		new Part(HEAD, 0, 0, 32, 0, 8, 8, 8, 0, 28, 0, 0, 24, 0, .5),
		new Part(BODY, 16, 16, 16, 32, 8, 12, 4, 0, 18, 0, 0, 24, 0, .25),
		new Part(RARM, 40, 16, 40, 32, 4, 12, 4, 6, 18, 0, 5, 22, 0, .25),
		new Part(LARM, 32, 48, 48, 48, 4, 12, 4, -6, 18, 0, -5, 22, 0, .25),
		new Part(RLEG, 0, 16, 0, 32, 4, 12, 4, 2, 6, 0, 1.9, 12, 0, .25),
		new Part(LLEG, 16, 48, 0, 48, 4, 12, 4, -2, 6, 0, -1.9, 12, 0, .25) };

	/** A point standing h off a face, exactly where a layer inflated by h puts it. */
	static double[] pos(Part p, int f, double u, double v, double h) {
		double x, y, z, a = 1 - 2 * u / p.fw(f), b = 1 - 2 * v / p.fh(f);
		switch (f) { case R -> { x = 1; y = b; z = a; } case F -> { x = a; y = b; z = -1; } case L -> { x = -1; y = b; z = -a; } case B -> { x = -a; y = b; z = 1; } case T -> { x = a; y = 1; z = b; } default -> { x = a; y = -1; z = b; } }
		return new double[] { p.cx + x * (p.w / 2. + h), p.cy + y * (p.h / 2. + h), p.cz + z * (p.d / 2. + h) };
	}

	static double cl(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
	static double sm(double x) { x = cl(x); return x * x * (3 - 2 * x); }
	static double out(double x) { x = 1 - cl(x); return 1 - x * x * x; }
	static double hash(int a, int b, int c, int d) { int h = a * 374761393 + b * 668265263 + c * 1274126177 + d * 1103515245; h = (h ^ (h >>> 13)) * 1274126177; h ^= h >>> 16; return (h & 0xffffff) / (double) 0x1000000; }

	// ================================================================ the frame
	/** One step of a line, about a quarter pixel. next = the step nearer the chest unit. */
	static final class Step { int part, f, next, path; double u, v, s, w; boolean joined; int cell; }
	static final List<Step> STEPS = new ArrayList<>();
	static final Map<String, List<Integer>> PATHS = new HashMap<>(); // name -> step index of every corner
	static double S_MAX;

	/**
	 * "name parent width : points"; a point is part.face,u,v. Face S is the strip round the four sides (R F L B in a row).
	 * Everything named with a trailing * is mirrored to the other side of the body.
	 */
	static final String[] FRAME_LINES = {
		// the trunk: out of the unit up to the throat and the collar bones, over the shoulders, down the back
		"collar* - .34 : b.F,3.0,2.2 b.F,2.0,1.2 b.F,1.2,1.2 b.F,1.2,0 b.T,1.2,4 b.T,1.2,2",
		"back* collar .34 : b.T,1.2,2 b.T,1.2,0 b.S,22.8,0 b.S,22.8,1.4 b.S,21.2,3 b.S,20.4,3 b.S,20.4,12",
		"loin* back .28 : b.S,20.4,10 b.S,21.8,11.2 b.S,21.8,12",
		"front* - .32 : b.F,3.3,5.4 b.F,3.3,8.2 b.F,1.8,9.7 b.F,1.8,12",
		"side* - .28 : b.F,2.7,4.2 b.F,1.2,4.2 b.F,0,5.4 b.S,3,6.4 b.S,2,7.4 b.S,2,12",
		"rib1* front .2 : b.F,3.3,6.4 b.F,1.6,6.4 b.F,.6,7.4 b.F,0,7.4 b.S,3.2,7.4",
		"rib2* front .2 : b.F,3.3,8.2 b.F,3.3,10.6 b.F,2.8,11.1",
		"rib3* back .2 : b.S,20.4,4.6 b.S,22.2,4.6 b.S,23,5.4 b.S,24,5.4 b.S,.8,5.4",
		"rib4* back .2 : b.S,20.4,6.8 b.S,22,6.8 b.S,23,7.8 b.S,24,7.8 b.S,.9,7.8",
		"rib5* back .2 : b.S,20.4,8.9 b.S,21.6,8.9 b.S,22.6,9.9 b.S,24,9.9 b.S,2,9.9",
		"blade* back .2 : b.S,22.8,1.4 b.S,23.3,1.9 b.S,23.3,3.4",
		"pec* collar .2 : b.F,2.0,1.2 b.F,1.0,2.2 b.F,.7,2.2 b.F,.7,3.4",
		// arms: over the shoulder, down the outside, the front and the back, to the fingers
		"arm* collar .34 : b.T,1.2,2 b.T,0,2 a.T,4,2 a.T,2,2 a.T,0,2 a.S,2,0 a.S,2,3.4 a.S,1.3,4.1 a.S,1.3,7.4 a.S,2,8.1 a.S,2,11.9",
		"armf* arm .28 : a.T,2,2 a.T,2,4 a.S,6,0 a.S,6,2.6 a.S,5.2,3.4 a.S,5.2,6.4 a.S,6,7.2 a.S,6,9",
		"armb* arm .28 : a.T,2,2 a.T,2,0 a.S,14,0 a.S,14,3.6 a.S,14.7,4.3 a.S,14.7,7 a.S,14,7.7 a.S,14,11.9",
		"cuff1* arm .2 : a.S,1.3,4.1 a.S,0,4.1 a.S,15.6,4.1",
		"cuff2* armf .2 : a.S,5.2,6.4 a.S,4,6.4 a.S,2.8,6.4",
		"cuff3* armf .2 : a.S,5.2,3.4 a.S,4.3,2.5 a.S,4,2.5 a.S,3.3,2.5",
		"inner* armf .2 : a.S,6,7.2 a.S,7.2,7.2 a.S,8,8 a.S,9.8,8 a.S,9.8,11.8",
		"fing1* armf .2 : a.S,6,9 a.S,4.6,10 a.S,4.6,11.9",
		"fing2* armf .2 : a.S,6,9 a.S,5.55,9.8 a.S,5.55,11.9",
		"fing3* armf .2 : a.S,6,9 a.S,6.5,9.8 a.S,6.5,11.9",
		"fing4* armf .2 : a.S,6,9 a.S,7.45,10 a.S,7.45,11.9",
		"knuck* arm .2 : a.S,2,8.6 a.S,3,9.6 a.S,3,11.9",
		// legs: front, outside, back, to the toes
		"leg* front .32 : b.F,1.8,12 l.S,5.8,0 l.S,5.8,2.6 l.S,6.4,3.2 l.S,6.4,4.6 l.S,5.6,5.4 l.S,5.6,8.4 l.S,6,8.8 l.S,6,11.9",
		"legs* side .28 : b.S,2,12 l.S,2,0 l.S,2,4.4 l.S,1.4,5 l.S,1.4,8 l.S,2,8.6 l.S,2,11.9",
		"legb* loin .28 : b.S,21.8,12 l.S,13.8,0 l.S,13.8,4 l.S,13.2,4.6 l.S,13.2,8 l.S,13.8,8.6 l.S,13.8,11.9",
		"knee1* leg .2 : l.S,6.4,4.6 l.S,7.2,5.4 l.S,7.2,6.8 l.S,6.6,7.4",
		"knee2* leg .2 : l.S,5.8,2.6 l.S,4.8,3.6 l.S,4,3.6 l.S,3,3.6",
		"calf* legb .2 : l.S,13.2,6.4 l.S,14.6,6.4 l.S,15.4,7.2 l.S,16,7.2 l.S,.4,7.2",
		"toe1* leg .2 : l.S,6,8.8 l.S,4.7,10.1 l.S,4.7,11.9",
		"toe2* leg .2 : l.S,6,8.8 l.S,7.2,10 l.S,7.2,11.9",
		// neck and head: chin, jaw, temples, brow, and the nape over the crown
		"throat - .3 : b.F,4,1.0 b.F,4,.5 h.S,12,8 h.S,12,7",
		"jaw* throat .26 : h.S,12,7 h.S,10.4,7 h.S,9,5.6 h.S,8,5.6 h.S,6.6,5.6 h.S,5.2,4.2 h.S,3,4.2",
		"temple* jaw .24 : h.S,5.2,4.2 h.S,5.2,1.6 h.S,4.4,.8 h.S,4.4,0 h.T,0,3.6 h.T,2.4,3.6",
		"brow* temple .24 : h.S,5.2,1.6 h.S,8,1.6 h.S,9.6,1.6 h.S,10.6,2.6 h.S,11.3,2.6",
		"cheek* jaw .18 : h.S,9,5.6 h.S,9,5.15 h.S,10.2,5.15",
		"nape back .3 : b.S,20.4,3 b.S,20,2.6 b.S,20,.4 h.S,28,8 h.S,28,0 h.T,4,0 h.T,4,8 h.S,12,0 h.S,12,1.2",
		"skull* nape .22 : h.S,28,6.2 h.S,30,6.2 h.S,31.2,5 h.S,32,5 h.S,1.4,5 h.S,2.2,4.2",
		"crown* nape .22 : h.S,28,2.6 h.S,29.8,2.6 h.S,30.8,1.6 h.S,32,1.6 h.S,2,1.6 h.S,2.8,.8",
		"cap* nape .2 : h.T,4,5.6 h.T,2.4,5.6 h.T,1.4,6.6 h.T,1.4,8 h.S,9.4,0 h.S,9.4,.8" };

	private static int partOf(char c, boolean right) { return switch (c) { case 'h' -> HEAD; case 'b' -> BODY; case 'a' -> right ? RARM : LARM; default -> right ? RLEG : LLEG; }; }

	private static void buildFrame() {
		for (String def : FRAME_LINES) {
			String[] hb = def.split(" : "), h = hb[0].trim().split(" +"); boolean mir = h[0].endsWith("*"); String base = h[0].replace("*", "");
			for (int m = 0; m < (mir ? 2 : 1); m++) {
				String par = h[1].equals("-") ? null : PATHS.containsKey(h[1] + "/" + m) ? h[1] + "/" + m : h[1] + "/0";
				List<double[]> pts = new ArrayList<>();
				for (String q : hb[1].trim().split(" +")) {
					String[] c = q.substring(4).split(","); double u = Double.parseDouble(c[0]), v = Double.parseDouble(c[1]); int part = partOf(q.charAt(0), m == 0); Part p = PARTS[part];
					double fc = p.d + p.w / 2.; char f = q.charAt(2);
					if (f == 'S') { if (m == 1) u = 2 * fc - u; pts.add(new double[] { part, -1, u, v }); } else { if (m == 1) u = p.w - u; if (f == 'F') pts.add(new double[] { part, -1, u + p.d, v }); else pts.add(new double[] { part, f == 'T' ? T : D, u, v }); }
				}
				addPath(base + "/" + m, par, Double.parseDouble(h[2]), pts);
			}
		}
		for (Step s : STEPS) S_MAX = Math.max(S_MAX, s.s);
	}

	private static void addPath(String name, String parent, double w, List<double[]> pts) {
		List<Integer> marks = new ArrayList<>(); int pathId = PATHS.size(), prev = -1; double s = 0;
		if (parent != null) { // hang off the parent's step nearest to our first point
			double[] a = pts.get(0); Part p = PARTS[(int) a[0]]; double[] w0 = at(p, a); double best = 1e9;
			for (int i = 0; i < STEPS.size(); i++) { Step q = STEPS.get(i); if (q.path != PATHS.get(parent).get(0)) continue; double[] c = pos(PARTS[q.part], q.f, q.u, q.v, 0); double d = dist(c, w0); if (d < best - 1e-6) { best = d; prev = i; } }
			if (best > .8) throw new IllegalStateException(name + " is " + best + " px off its parent " + parent);
			s = STEPS.get(prev).s + best;
		}
		marks.add(pathId); PATHS.put(name, marks);
		for (int i = 0; i + 1 < pts.size() || i == 0; i++) {
			double[] a = pts.get(i), b = pts.get(i + 1); Part p = PARTS[(int) a[0]];
			if (a[0] != b[0] || a[1] != b[1]) { double g = dist(at(PARTS[(int) a[0]], a), at(PARTS[(int) b[0]], b)); if (g > 2.4) throw new IllegalStateException(name + " jumps " + g + " px at point " + i); s += g; prev = -prev - 2; continue; }
			double P = 2 * (p.w + p.d), du = b[2] - a[2]; if (a[1] < 0) { if (du > P / 2) du -= P; if (du < -P / 2) du += P; }
			double len = Math.hypot(du, b[3] - a[3]); int n = Math.max(1, (int) Math.ceil(len / .25));
			for (int k = (i == 0 || prev < 0) ? 0 : 1; k <= n; k++) {
				double u = a[2] + du * k / n, v = a[3] + (b[3] - a[3]) * k / n; Step q = new Step(); q.part = (int) a[0]; q.path = pathId; q.w = w; q.s = s + len * k / n; q.v = v;
				if (a[1] >= 0) { q.f = (int) a[1]; q.u = u; } else { double mid = a[2] + du * Math.min(Math.max((k - .5) / n, 1e-4), 1 - 1e-4); mid = ((mid % P) + P) % P; u = ((u % P) + P) % P; int f = mid < p.d ? R : mid < p.d + p.w ? F : mid < 2 * p.d + p.w ? L : B; double o = f == R ? 0 : f == F ? p.d : f == L ? p.d + p.w : 2 * p.d + p.w; q.f = f; q.u = u - o; if (q.u > p.fw(f) + .3) q.u -= P; if (q.u < -.3) q.u += P; }
				boolean fresh = prev < 0; q.next = prev == -1 ? -1 : fresh ? -prev - 2 : prev; q.joined = !fresh && !(k == 0); prev = STEPS.size(); STEPS.add(q);
				// round a corner of the box: the step also exists on the new face, so the line has no gap
				Step o = q.next >= 0 ? STEPS.get(q.next) : null;
				if (o != null && q.joined && o.part == q.part && o.f != q.f) {
					Step e = new Step(); e.part = q.part; e.path = pathId; e.w = w; e.s = o.s; e.v = o.v; e.f = q.f; boolean fwd = (o.f + 1) % 4 == q.f; e.u = fwd ? 0 : p.fw(q.f); e.next = q.next;
					STEPS.set(prev, e); q.next = prev; prev = STEPS.size(); STEPS.add(q);
				}
			}
			s += len;
		}
	}
	private static double[] at(Part p, double[] a) { if (a[1] >= 0) return pos(p, (int) a[1], a[2], a[3], 0); double P = 2 * (p.w + p.d), u = ((a[2] % P) + P) % P; int f = u < p.d ? R : u < p.d + p.w ? F : u < 2 * p.d + p.w ? L : B; double o = f == R ? 0 : f == F ? p.d : f == L ? p.d + p.w : 2 * p.d + p.w; return pos(p, f, u - o, a[3], 0); }
	static double dist(double[] a, double[] b) { return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])); }

	/** When the growing tip reaches a step: quick out of the unit, every end of the body reached in the same moment. */
	static double lineTime(double s) { return FRAME0 + FRAME * Math.pow(s / S_MAX, .85); }

	// ================================================================ the scales
	static final class Cell { int id, part, f, iu, iv, step, parent = -1, plate = -1; double u, v, d = 1e9, s, n, along, tUnder, tBreak, tBack; int dir; }
	static final List<Cell> CELLS = new ArrayList<>();
	static final int[][][][] AT = new int[6][6][][];
	static double D_MAX;

	private static void buildCells() {
		for (Part p : PARTS) for (int f = 0; f < 6; f++) {
			AT[p.id][f] = new int[p.fw(f) * SUB][p.fh(f) * SUB];
			for (int i = 0; i < p.fw(f) * SUB; i++) for (int j = 0; j < p.fh(f) * SUB; j++) { Cell c = new Cell(); c.id = CELLS.size(); c.part = p.id; c.f = f; c.iu = i; c.iv = j; c.u = (i + .5) / SUB; c.v = (j + .5) / SUB; c.n = hash(p.id, f, i, j); AT[p.id][f][i][j] = c.id; CELLS.add(c); }
		}
		int N = CELLS.size(); List<List<Integer>> near = new ArrayList<>(); for (int i = 0; i < N; i++) near.add(new ArrayList<>());
		for (Cell c : CELLS) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if ((a != 0 || b != 0) && c.iu + a >= 0 && c.iv + b >= 0 && c.iu + a < AT[c.part][c.f].length && c.iv + b < AT[c.part][c.f][0].length) near.get(c.id).add(AT[c.part][c.f][c.iu + a][c.iv + b]);
		List<Cell> rim = CELLS.stream().filter(c -> c.iu == 0 || c.iv == 0 || c.iu == AT[c.part][c.f].length - 1 || c.iv == AT[c.part][c.f][0].length - 1).toList();
		for (Cell a : rim) for (Cell b : rim) if (a.part == b.part && a.f != b.f && dist(at(a), at(b)) < .45 / SUB * 2) near.get(a.id).add(b.id);
		PriorityQueue<double[]> q = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
		for (int i = 0; i < STEPS.size(); i++) { Step s = STEPS.get(i); int[][] g = AT[s.part][s.f]; int a = Math.min(g.length - 1, Math.max(0, (int) (s.u * SUB))), b = Math.min(g[0].length - 1, Math.max(0, (int) (s.v * SUB))); s.cell = g[a][b]; Cell c = CELLS.get(s.cell); if (c.d > 0 || STEPS.get(c.step).s > s.s) { c.d = 0; c.step = i; c.s = s.s; q.add(new double[] { 0, c.id }); } }
		while (!q.isEmpty()) { double[] e = q.poll(); Cell c = CELLS.get((int) e[1]); if (e[0] > c.d + 1e-9) continue; for (int k : near.get(c.id)) { Cell o = CELLS.get(k); double nd = c.d + dist(at(c), at(o)) * (.62 + .76 * o.n); if (nd < o.d - 1e-9) { o.d = nd; o.parent = c.id; o.step = c.step; o.s = c.s; q.add(new double[] { nd, k }); } } }
		for (Cell c : CELLS) if (c.d < 1e8) D_MAX = Math.max(D_MAX, c.d);
		for (Cell c : CELLS) { if (c.d > 1e8) { c.d = D_MAX; c.step = 0; } c.tUnder = UNDER0 + .22 * c.s / S_MAX + .55 * Math.pow(c.d / D_MAX, .8); }
	}
	static double[] at(Cell c) { return pos(PARTS[c.part], c.f, c.u, c.v, 0); }

	// ================================================================ the plates
	/** A rectangle of the suit's texels, growing from one edge: dir 0 left to right (+u), 1 right to left, 2 downwards (+v), 3 upwards. */
	record Plate(int id, int part, int f, int u0, int v0, int u1, int v1, int dir, double t, double grow, double settle) {
		double len() { return dir < 2 ? u1 - u0 : v1 - v0; }
		double along(double u, double v) { return switch (dir) { case 0 -> u - u0; case 1 -> u1 - u; case 2 -> v - v0; default -> v1 - v; }; }
		double end() { return t + grow + settle; }
	}
	static final List<Plate> PLATES = new ArrayList<>();
	private static void plate(int part, int f, int u0, int v0, int u1, int v1, int dir, double t, double grow) { PLATES.add(new Plate(PLATES.size(), part, f, u0, v0, u1, v1, dir, PLATE0 + (t - PLATE0) * PACE, grow * PACE, .24 * PACE)); }
	/** both sides of the body at once: (part, face) on the wearer's right, mirrored on the left */
	private static void pair(int part, int f, int u0, int v0, int u1, int v1, int dir, double t, double grow) {
		plate(part, f, u0, v0, u1, v1, dir, t, grow); Part p = PARTS[part]; int w = p.fw(f), op = part >= RARM ? part + 1 : part, of = f == R ? L : f == L ? R : f; plate(op, of, w - u1, v0, w - u0, v1, dir < 2 ? 1 - dir : dir, t + .035, grow);
	}

	private static void buildPlates() {
		double t = PLATE0;
		// chest, out from the unit; the two middle columns are the reactor strip the unit sinks into
		pair(BODY, F, 1, 1, 3, 5, 1, t, .2); pair(BODY, F, 3, 0, 4, 2, 3, t + .08, .16); pair(BODY, F, 0, 0, 3, 1, 1, t + .13, .2); pair(BODY, F, 0, 1, 1, 5, 1, t + .16, .16);
		pair(BODY, F, 3, 2, 4, 7, 2, t + .17, .24); pair(BODY, F, 1, 5, 3, 7, 2, t + .16, .16); pair(BODY, F, 0, 5, 1, 9, 2, t + .22, .2); pair(BODY, F, 1, 7, 4, 9, 2, t + .27, .16); pair(BODY, F, 0, 9, 4, 12, 2, t + .37, .2);
		pair(BODY, T, 0, 2, 4, 4, 3, t + .16, .16); pair(BODY, T, 0, 0, 4, 2, 3, t + .26, .16);
		pair(BODY, R, 0, 0, 4, 4, 1, t + .2, .18); pair(BODY, R, 0, 4, 4, 8, 1, t + .28, .18); pair(BODY, R, 0, 8, 4, 12, 1, t + .38, .18);
		pair(BODY, B, 4, 0, 8, 3, 2, t + .36, .2); pair(BODY, B, 4, 3, 6, 7, 2, t + .46, .2); pair(BODY, B, 6, 3, 8, 7, 0, t + .5, .16); pair(BODY, B, 4, 7, 8, 9, 2, t + .58, .16); pair(BODY, B, 4, 9, 8, 12, 2, t + .66, .18); plateD(BODY, t + .6);
		// arms, shoulder to wrist, then the hands
		pair(RARM, T, 0, 0, 4, 4, 1, t + .28, .2);
		int[] rows = { 0, 3, 6, 9 };
		for (int k = 0; k < 3; k++) { double a = t + .4 + k * .17; pair(RARM, F, 0, rows[k], 4, rows[k + 1], 2, a, .18); pair(RARM, R, 0, rows[k], 4, rows[k + 1], 2, a + .05, .18); pair(RARM, B, 0, rows[k], 4, rows[k + 1], 2, a + .09, .18); pair(RARM, L, 0, rows[k], 4, rows[k + 1], 2, a + .03, .18); }
		double hand = t + .98; for (int k = 0; k < 2; k++) { pair(RARM, F, k * 2, 9, k * 2 + 2, 12, 2, hand + k * .05, .18); pair(RARM, B, k * 2, 9, k * 2 + 2, 12, 2, hand + .05 + k * .05, .18); } pair(RARM, R, 0, 9, 4, 12, 2, hand + .04, .18); pair(RARM, L, 0, 9, 4, 12, 2, hand + .02, .18); pair(RARM, D, 0, 0, 4, 4, 3, hand + .2, .16);
		// legs, hip to ankle, then the boots
		int[] lr = { 0, 3, 6, 9 };
		for (int k = 0; k < 3; k++) { double a = t + .5 + k * .18; pair(RLEG, F, 0, lr[k], 4, lr[k + 1], 2, a, .19); pair(RLEG, R, 0, lr[k], 4, lr[k + 1], 2, a + .05, .19); pair(RLEG, B, 0, lr[k], 4, lr[k + 1], 2, a + .1, .19); pair(RLEG, L, 0, lr[k], 4, lr[k + 1], 2, a + .03, .19); }
		pair(RLEG, T, 0, 0, 4, 4, 2, t + .5, .16);
		double foot = t + 1.12; pair(RLEG, F, 0, 9, 2, 12, 2, foot, .18); pair(RLEG, F, 2, 9, 4, 12, 2, foot + .05, .18); pair(RLEG, R, 0, 9, 4, 12, 2, foot + .05, .18); pair(RLEG, L, 0, 9, 4, 12, 2, foot + .03, .18); pair(RLEG, B, 0, 9, 4, 12, 2, foot + .09, .18); pair(RLEG, D, 0, 0, 4, 4, 3, foot + .16, .14);
		// helmet: up from the nape over the crown, round the sides, then the face closes from its edges to the middle
		double hm = t + 1.02; plate(HEAD, D, 0, 0, 8, 8, 2, hm, .2);
		pair(HEAD, B, 4, 5, 8, 8, 3, hm, .17); pair(HEAD, B, 4, 2, 8, 5, 3, hm + .1, .17); pair(HEAD, B, 4, 0, 8, 2, 3, hm + .2, .14);
		pair(HEAD, R, 0, 4, 4, 8, 0, hm + .14, .18); pair(HEAD, R, 0, 0, 4, 4, 0, hm + .2, .18); pair(HEAD, R, 4, 5, 8, 8, 0, hm + .26, .18); pair(HEAD, R, 4, 2, 8, 5, 0, hm + .31, .18); pair(HEAD, R, 4, 0, 8, 2, 0, hm + .3, .16);
		pair(HEAD, T, 0, 0, 4, 3, 2, hm + .20, .16); pair(HEAD, T, 0, 3, 4, 6, 2, hm + .27, .16); pair(HEAD, T, 0, 6, 4, 8, 2, hm + .34, .14);
		double face = t + 1.68; pair(HEAD, F, 0, 0, 4, 2, 2, face - .42, .2); pair(HEAD, F, 0, 6, 4, 8, 3, face - .38, .2); pair(HEAD, F, 0, 2, 2, 6, 0, face - .36, .2); pair(HEAD, F, 2, 2, 4, 6, 0, face - .16, .2);
		for (Plate p : PLATES) for (int i = p.u0 * SUB; i < p.u1 * SUB; i++) for (int j = p.v0 * SUB; j < p.v1 * SUB; j++) { Cell c = CELLS.get(AT[p.part][p.f][i][j]); if (c.plate >= 0) throw new IllegalStateException("two plates on a texel: " + p + " / " + PLATES.get(c.plate)); c.plate = p.id; c.along = p.along(c.u, c.v); }
		for (Cell c : CELLS) if (c.plate < 0) throw new IllegalStateException("no plate: part " + c.part + " face " + c.f + " " + c.u + "," + c.v);
	}
	private static void plateD(int part, double t) { plate(part, D, 0, 0, 8, 4, 3, t, .2); }

	/** How far (px) a plate's edge has grown, and how settled it is. */
	static double grown(Plate p, double t) { double k = cl((t - p.t) / p.grow); return p.len() * (k * (1.6 - .6 * k)); }
	static double settled(Plate p, double t) { double k = cl((t - p.t - p.grow * .75) / (p.settle + p.grow * .25)); double c = 1.2; k -= 1; return k * k * ((c + 1) * k + c) + 1; } // with a small press past its seat
	static final double LIFT = .68;
	/** How high the plate stands over its seat at a point: the growing edge rides highest. */
	static double lift(Plate p, double t, double along) { double q = settled(p, t); return Math.max(-.04, LIFT * (1 - q) * (.22 + .78 * along / p.len())); }

	// ================================================================ suit-down
	/** When a scale of the plates breaks loose: the face first, then from the ends of the body towards the chest. */
	static double breakTime(Cell c) { return c.tBreak; }
	private static double breaks(Cell c) {
		double far = 1 - Math.min(1, c.s / S_MAX), t = D_BREAK + D_BREAK_SPAN * far + .10 * c.n;
		if (c.part == HEAD) { double front = c.f == F ? Math.hypot(c.u - 4, c.v - 4) / 5.7 * .16 : .2 + (c.f == R ? (8 - c.u) / 8 * .14 : c.f == L ? c.u / 8 * .14 : c.f == B ? .2 : .1); t = D_BREAK - .12 + front + .06 * c.n; }
		return t;
	}
	/** Distance the scale has run along scales and lines towards the unit. */
	static double run(Cell c, double t) { double tb = breakTime(c) + .10, total = c.s + c.d + .5, k = cl((t - tb) / (.42 + .62 * c.s / S_MAX)); return total * (.35 * k + .65 * k * k); }
	/** The furthest from a line go first, and the chest last. */
	private static double back(Cell c) { return D_UNDER_END - .16 * c.s / S_MAX - .56 * Math.pow(c.d / D_MAX, .6); }
	/** 0..1: how much of the under-armour there is at this spot. */
	static double grown(Cell c, double t, boolean down) { return down ? 1 - sm((t - c.tBack) / .10) : cl((t - c.tUnder) / .10); }
	/** Does a plate lie over this spot? */
	static boolean plated(Cell c, double t, boolean down) { return down ? t < c.tBreak : NanoRig.grown(PLATES.get(c.plate), t) >= c.along + .24; }
	/** Is this spot an eye opening (the wearer looks out until the faceplate shuts)? */
	static boolean eye(Cell c) { return c.part == HEAD && c.f == F && (c.iv >> 1) == 4 && ((c.iu >> 1) == 1 || (c.iu >> 1) == 2 || (c.iu >> 1) == 5 || (c.iu >> 1) == 6); }
	/** How far out (s) the lines still reach. */
	static double lineReach(double t) { double k = cl((t - D_LINES) / D_LINES_LEN); return S_MAX * (1 - Math.pow(k, 1.25)); }

	/** Row k: each step's ancestor 2^k steps nearer the unit, or -1. */
	private static int[][] JUMPS;
	private static void buildJumps() {
		int n = STEPS.size(); JUMPS = new int[12][n]; for (int i = 0; i < n; i++) JUMPS[0][i] = STEPS.get(i).next;
		for (int k = 1; k < JUMPS.length; k++) for (int i = 0; i < n; i++) { int j = JUMPS[k - 1][i]; JUMPS[k][i] = j < 0 ? -1 : JUMPS[k - 1][j]; }
	}
	/** Down the strand from a step that lies further out than {@code goal}: the last one that still does and has another after it. */
	static int before(int step, double goal) {
		for (int k = JUMPS.length - 1; k >= 0; k--) for (int j = JUMPS[k][step]; j >= 0 && STEPS.get(j).s > goal && STEPS.get(j).next >= 0; j = JUMPS[k][step]) step = j;
		return step;
	}

	static { buildFrame(); buildJumps(); buildCells(); buildPlates(); for (Cell c : CELLS) { c.tBreak = breaks(c); c.tBack = back(c); } }

	/** Builds the tables (a few hundred milliseconds): called off the render thread when the game starts. */
	static void load() {
	}
}
