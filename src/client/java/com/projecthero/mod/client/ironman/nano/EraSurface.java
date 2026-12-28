package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * v0.18.11: the body as the five suit-ups of the Mk XVI to XX see it: its surface in quarter skin pixels, and for each of them when it changes
 * in which suit-up. The same maths (and the same random numbers) as the previews the user approved, {@code scratchpad/v01811/nanotech_era/previews_v2/EraPreview}.
 * Worked out once, on the nanotech's own thread, when the first of these suits is seen.
 */
final class EraSurface {
	/** Pictures: 64 skin pixels, four to each; side by side what is seen and the light on it. */
	static final int S = 4, WIDE = 512;
	private static final int BODY = NanoRig.BODY, HEAD = NanoRig.HEAD, T = NanoRig.T, D = NanoRig.D;

	/** Per cell: body part, face, and its place in the picture on the skin-tight and the outer layer. */
	final byte[] part, face;
	final int[] in, over;
	/** Place on the face, in the world of the model, a random number, smooth noise, and how far from the chest (0..1). */
	final float[] u, v, x, y, z, rnd, noise, far;
	/** Mk XVI: on a vein? how far from one (px, and 0..1), and how far along it that is from the heart (0..1). */
	final boolean[] onVein;
	final float[] vein, veinFar, along;
	/** Mk XIX: at the edge of its hexagon? */
	final boolean[] rim;
	/** The plate it is on ({@link NanoRig#PLATES}). */
	final short[] plate;
	/** When it changes, per suit (16 to 20), in seconds of that suit's clip. */
	final float[][] when = new float[5][];
	final int cells;

	/** Mk XIX: a hexagon: its middle, when it turns, which way the ripple crosses it, and its rows of cells as rectangles (u0, v0, u1, v1). */
	record Hex(int part, int face, float u, float v, float when, float du, float dv, float[][] rows) {
	}

	final List<Hex> hexes = new ArrayList<>();

	private static volatile EraSurface made;

	/** Null until {@link #load} has run. */
	static EraSurface get() {
		return made;
	}

	static synchronized void load() {
		if (made == null) {
			made = new EraSurface();
		}
	}

	// ---------------------------------------------------------------- how it is worked out

	private static final class Px {
		int id, part, f, i, j, hex = -1;
		double u, v, n, d, dn, vein, vs, noise, hexWhen;
		boolean isVein, edge, rim;
		double[] at;
	}

	private final List<Px> px = new ArrayList<>();
	private final int[][][][] grid = new int[6][6][][];
	private final List<List<Integer>> near = new ArrayList<>();
	private double reach, veinLimit, veinLong;

	private EraSurface() {
		surface();
		veins();
		hexagons();
		int n = cells = px.size();
		part = new byte[n];
		face = new byte[n];
		in = new int[n];
		over = new int[n];
		u = new float[n];
		v = new float[n];
		x = new float[n];
		y = new float[n];
		z = new float[n];
		rnd = new float[n];
		noise = new float[n];
		far = new float[n];
		onVein = new boolean[n];
		vein = new float[n];
		veinFar = new float[n];
		along = new float[n];
		rim = new boolean[n];
		plate = new short[n];
		for (int m = 0; m < 5; m++) {
			when[m] = new float[n];
		}
		for (Px c : px) {
			Part p = NanoRig.PARTS[c.part];
			int i = c.id;
			part[i] = (byte) c.part;
			face[i] = (byte) c.f;
			in[i] = (p.texV(c.f, false) * S + c.j) * WIDE + p.texU(c.f, false) * S + c.i;
			over[i] = (p.texV(c.f, true) * S + c.j) * WIDE + p.texU(c.f, true) * S + c.i;
			u[i] = (float) c.u;
			v[i] = (float) c.v;
			x[i] = (float) c.at[0];
			y[i] = (float) c.at[1];
			z[i] = (float) c.at[2];
			rnd[i] = (float) c.n;
			noise[i] = (float) c.noise;
			far[i] = (float) c.dn;
			onVein[i] = c.isVein;
			vein[i] = (float) c.vein;
			veinFar[i] = (float) Math.min(1, c.vein / veinLimit);
			along[i] = (float) c.vs;
			rim[i] = c.rim;
			plate[i] = (short) NanoRig.CELLS.get(NanoRig.AT[c.part][c.f][c.i / 2][c.j / 2]).plate;
			for (int m = 0; m < 5; m++) {
				when[m][i] = (float) when(16 + m, c);
			}
		}
		px.clear();
		near.clear();
		Arrays.fill(grid, null);
	}

	/** Smooth noise over the body, 0..1. */
	static double noise(double x, double y, double z) {
		int a = (int) Math.floor(x), b = (int) Math.floor(y), c = (int) Math.floor(z);
		double fx = NanoRig.sm(x - a), fy = NanoRig.sm(y - b), fz = NanoRig.sm(z - c), r = 0;
		for (int k = 0; k < 8; k++) {
			r += NanoRig.hash(a + (k & 1), b + (k >> 1 & 1), c + (k >> 2), 77) * ((k & 1) == 0 ? 1 - fx : fx) * ((k >> 1 & 1) == 0 ? 1 - fy : fy) * (k < 4 ? 1 - fz : fz);
		}
		return r;
	}

	private void flood(List<Px> from, double[] cost, double[] out, int[] parent) {
		Arrays.fill(out, 1e9);
		if (parent != null) {
			Arrays.fill(parent, -1);
		}
		PriorityQueue<double[]> q = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
		for (Px p : from) {
			out[p.id] = 0;
			q.add(new double[] { 0, p.id });
		}
		while (!q.isEmpty()) {
			double[] e = q.poll();
			int i = (int) e[1];
			if (e[0] > out[i] + 1e-9) {
				continue;
			}
			for (int k : near.get(i)) {
				double nd = e[0] + Math.max(.02, NanoRig.dist(px.get(i).at, px.get(k).at)) * (cost == null ? 1 : cost[k]);
				if (nd < out[k] - 1e-9) {
					out[k] = nd;
					if (parent != null) {
						parent[k] = i;
					}
					q.add(new double[] { nd, k });
				}
			}
		}
	}

	private void surface() {
		for (Part p : NanoRig.PARTS) {
			for (int f = 0; f < 6; f++) {
				int w = p.fw(f) * S, h = p.fh(f) * S;
				grid[p.id()][f] = new int[w][h];
				for (int i = 0; i < w; i++) {
					for (int j = 0; j < h; j++) {
						Px c = new Px();
						c.id = px.size();
						c.part = p.id();
						c.f = f;
						c.i = i;
						c.j = j;
						c.u = (i + .5) / S;
						c.v = (j + .5) / S;
						c.n = NanoRig.hash(p.id() + 9, f, i, j);
						c.at = NanoRig.pos(p, f, c.u, c.v, 0);
						c.edge = i == 0 || j == 0 || i == w - 1 || j == h - 1;
						c.noise = noise(c.at[0] * .55 + 50, c.at[1] * .55 + 50, c.at[2] * .55 + 50);
						grid[p.id()][f][i][j] = c.id;
						px.add(c);
						near.add(new ArrayList<>());
					}
				}
			}
		}
		for (Px c : px) {
			int[][] g = grid[c.part][c.f];
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					if ((a != 0 || b != 0) && c.i + a >= 0 && c.j + b >= 0 && c.i + a < g.length && c.j + b < g[0].length) {
						near.get(c.id).add(g[c.i + a][c.j + b]);
					}
				}
			}
		}
		List<Px> edge = px.stream().filter(c -> c.edge).toList();
		for (Px a : edge) {
			for (Px b : edge) {
				if (a.part == b.part && a.f != b.f && NanoRig.dist(a.at, b.at) < .3) {
					near.get(a.id).add(b.id);
				}
			}
		}
		// from part to part: over the shoulders, up the neck, down the hips
		for (Px a : px) {
			if (a.part != BODY || !(a.edge && a.at[1] > 22.6 || a.f == T || a.edge && a.at[1] < 12.2)) {
				continue;
			}
			for (Px b : px) {
				if (b.part == BODY || Math.abs(a.at[1] - b.at[1]) > .3 || NanoRig.dist(a.at, b.at) > .3) {
					continue;
				}
				if (b.part == HEAD ? a.f == T && b.f == D : b.part < NanoRig.RLEG ? a.at[1] > 22.6 && b.edge : b.edge && a.at[1] < 12.2) {
					near.get(a.id).add(b.id);
					near.get(b.id).add(a.id);
				}
			}
		}
		double[] d = new double[px.size()];
		flood(px.stream().filter(c -> c.part == BODY && c.f == NanoRig.F && Math.abs(c.u - 4) < .6 && Math.abs(c.v - 3.6) < .8).toList(), null, d, null);
		for (Px c : px) {
			c.d = d[c.id];
			reach = Math.max(reach, c.d);
		}
		for (Px c : px) {
			c.dn = c.d / reach;
		}
	}

	/** Extremis: a tree of veins, no straight line in it: the cheapest ways through a rough landscape from the heart to scattered points. */
	private void veins() {
		int n = px.size();
		double[] cost = new double[n], d = new double[n];
		int[] par = new int[n];
		for (Px c : px) {
			double a = noise(c.at[0] * 1.1 + 20, c.at[1] * 1.1 + 20, c.at[2] * 1.1 + 20);
			cost[c.id] = .25 + 5 * a * a + .5 * c.n;
		}
		flood(px.stream().filter(c -> c.part == BODY && c.f == NanoRig.F && Math.abs(c.u - 4) < .4 && Math.abs(c.v - 3.6) < .4).toList(), cost, d, par);
		Random r = new Random(16);
		List<Px> ends = new ArrayList<>(); // spread over the body: no two ends close together
		for (int k = 0; k < 6000 && ends.size() < 150; k++) {
			Px c = px.get(r.nextInt(n));
			if (c.d < 3 || c.part == HEAD && c.f == D || c.part == BODY && c.f == D) {
				continue;
			}
			if (ends.stream().noneMatch(o -> o.part == c.part && NanoRig.dist(o.at, c.at) < 2.3)) {
				ends.add(c);
			}
		}
		for (Px e : ends) {
			List<Px> way = new ArrayList<>();
			for (int i = e.id; i >= 0; i = par[i]) {
				way.add(px.get(i));
			}
			double s = 0;
			for (int i = way.size() - 1; i >= 0; i--) {
				if (i < way.size() - 1) {
					s += NanoRig.dist(way.get(i).at, way.get(i + 1).at);
				}
				Px c = way.get(i);
				if (!c.isVein) {
					c.isVein = true;
					c.vs = s;
				}
			}
		}
		double[] to = new double[n];
		int[] back = new int[n];
		flood(px.stream().filter(c -> c.isVein).toList(), null, to, back);
		for (Px c : px) {
			veinLong = c.isVein ? Math.max(veinLong, c.vs) : veinLong;
		}
		double[] at = px.stream().mapToDouble(c -> c.vs / veinLong).toArray();
		for (Px c : px) {
			c.vein = to[c.id];
			int i = c.id;
			while (back[i] >= 0) {
				i = back[i];
			}
			c.vs = at[i];
		}
		double[] s = px.stream().mapToDouble(c -> c.vein).sorted().toArray();
		veinLimit = s[(int) (s.length * .985)];
	}

	/** Model Prime: hexagons 2 px across on every face, each with the way the ripple crosses it. */
	private void hexagons() {
		double w = 2, h = w * Math.sqrt(3) / 2;
		for (Part p : NanoRig.PARTS) {
			for (int f = 0; f < 6; f++) {
				Map<Long, List<Px>> m = new LinkedHashMap<>();
				Map<Long, double[]> mid = new HashMap<>();
				for (int[] col : grid[p.id()][f]) {
					for (int id : col) {
						Px c = px.get(id);
						double b1 = 1e9, b2 = 1e9;
						long k = 0;
						double[] q = null;
						int r0 = (int) Math.floor(c.v / h);
						for (int r = r0 - 1; r <= r0 + 2; r++) {
							for (int a = -p.fw(f) / 2 - 1; a <= p.fw(f) / 2 + 1; a++) {
								double x = a * w + ((r & 1) == 0 ? 0 : w / 2) + p.fw(f) / 2., y = r * h + .4, e = Math.hypot(c.u - x, c.v - y);
								if (e < b1) {
									b2 = b1;
									b1 = e;
									k = (r + 50) * 1000L + a + 50;
									q = new double[] { x, y };
								} else {
									b2 = Math.min(b2, e);
								}
							}
						}
						c.rim = b2 - b1 < .42;
						m.computeIfAbsent(k, o -> new ArrayList<>()).add(c);
						mid.put(k, q);
					}
				}
				for (var e : m.entrySet()) {
					hexagon(p, f, mid.get(e.getKey()), e.getValue());
				}
			}
		}
	}

	private void hexagon(Part p, int f, double[] q, List<Px> of) {
		double d = 0, gu = 0, gv = 0, mu = 0, mv = 0;
		int n = of.size();
		for (Px c : of) {
			d += c.d / n;
			mu += c.u / n;
			mv += c.v / n;
		}
		for (Px c : of) {
			gu += (c.u - mu) * (c.d - d);
			gv += (c.v - mv) * (c.d - d);
		}
		double l = Math.hypot(gu, gv);
		if (l < 1e-6) {
			gu = 0;
			gv = 1;
			l = 1;
		}
		double when = p.id() == HEAD ? headRound(f, q) : .08 + .84 * Math.pow(d / reach, .9);
		// its cells row by row; rows of the same width become one rectangle
		int[] lo = new int[64], hi = new int[64];
		Arrays.fill(lo, 99);
		Arrays.fill(hi, -1);
		for (Px c : of) {
			c.hex = hexes.size();
			c.hexWhen = when;
			lo[c.j] = Math.min(lo[c.j], c.i);
			hi[c.j] = Math.max(hi[c.j], c.i);
		}
		List<float[]> rows = new ArrayList<>();
		for (int j = 0; j < 64; j++) {
			if (hi[j] < 0) {
				continue;
			}
			int e = j;
			while (e + 1 < 64 && lo[e + 1] == lo[j] && hi[e + 1] == hi[j]) {
				e++;
			}
			rows.add(new float[] { lo[j] / (float) S, j / (float) S, (hi[j] + 1) / (float) S, (e + 1) / (float) S });
			j = e;
		}
		hexes.add(new Hex(p.id(), f, (float) q[0], (float) q[1], (float) when, (float) (gu / l), (float) (gv / l), rows.toArray(new float[0][])));
	}

	/** The hexagon helmet: up the neck and the back, over the top, and the face as a ring that closes on its middle. */
	private static double headRound(int f, double[] q) {
		return switch (f) {
			case NanoRig.D -> .42;
			case NanoRig.B -> .46 + .02 * (8 - q[1]);
			case NanoRig.R -> .56 + .025 * q[0];
			case NanoRig.L -> .56 + .025 * (8 - q[0]);
			case NanoRig.T -> .62 + .022 * q[1];
			default -> .84 + .2 * (1 - Math.min(1, Math.max(Math.abs(q[0] - 4), Math.abs(q[1] - 4)) / 4));
		};
	}

	/** When a cell changes: the gold of the Mk XVI, the wave of the XVII, the metal of the XVIII, the hexagon of the XIX, the pulse of the XX. */
	private double when(int mark, Px c) {
		switch (mark) {
			case 16:
				return .85 + .60 * c.vs + .62 * Math.pow(Math.min(1, c.vein / veinLimit), .8) + .10 * c.noise;
			case 17: {
				double w;
				if (c.part == HEAD) {
					double k = switch (c.f) {
						case NanoRig.D -> 0;
						case NanoRig.B -> .10 + .45 * (8 - c.v) / 8;
						case NanoRig.R, NanoRig.L -> .16 + .45 * (8 - c.v) / 8 + .02 * Math.abs(c.u - 4);
						case NanoRig.T -> .52 + .2 * c.v / 8;
						default -> .58 + .42 * (1 - Math.abs(c.u - 4) / 4);
					};
					w = 1.52 + .52 * k;
				} else {
					w = .34 + 1.12 * Math.pow(c.dn / .82, .9);
				}
				return w + .16 * (c.noise - .5);
			}
			case 18: {
				double x = c.at[0], z = c.at[2], lead = .30 * noise(x * .9 + 40, 3, z * .9 + 40) + .12 * noise(x * 2.3 + 40, 9, z * 2.3 + 40);
				double row = c.f == D ? 12 : c.f == T ? 0 : c.v;
				return switch (c.part) {
					case NanoRig.HEAD -> c.f == T ? 1.22 + .16 * (1 - Math.max(Math.abs(c.u - 4), Math.abs(c.v - 4)) / 4)
							: c.f == D ? .66 : .72 + .50 * (8 - c.v) / 8 + .10 * (noise(x * .5 + 9, 1, z * .5 + 9) - .5);
					case NanoRig.BODY -> .12 + .74 * Math.min(1, c.d / 17) + .10 * (.5 - lead);
					case NanoRig.RARM, NanoRig.LARM -> c.f == T ? .42 : .50 + .74 * row / 12 - lead * Math.min(1, c.v / 6);
					default -> .62 + .70 * row / 12 - lead * Math.min(1, c.v / 6);
				};
			}
			case 19:
				return c.hexWhen;
			default:
				return .02 + .30 * c.dn / .9;
		}
	}
}
