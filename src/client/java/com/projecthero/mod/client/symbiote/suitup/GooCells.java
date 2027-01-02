package com.projecthero.mod.client.symbiote.suitup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.IntPredicate;

/**
 * v0.18.12: the body cut into half-pixel squares -- what the goo of the Symbiote suit-ups grows on. Body space: x to the wearer's left,
 * y up from the feet, the front is -z, all in model pixels. Every square knows its place, its texels on the player-skin layout (at 128 px)
 * and its four neighbours, also round the edges of a box. Built once, pure maths.
 */
final class GooCells {
	static final int HEAD = 0, BODY = 1, R_ARM = 2, L_ARM = 3, R_LEG = 4, L_LEG = 5;
	/** Box corner and size. */
	static final float[][] BOX = { { -4, 24, -4, 8, 8, 8 }, { -4, 12, -2, 8, 12, 4 }, { -8, 12, -2, 4, 12, 4 }, { 4, 12, -2, 4, 12, 4 },
			{ -4, 0, -2, 4, 12, 4 }, { 0, 0, -2, 4, 12, 4 } };
	static final float[][] PIVOT = { { 0, 24, 0 }, { 0, 24, 0 }, { -5, 22, 0 }, { 5, 22, 0 }, { -2, 12, 0 }, { 2, 12, 0 } };
	private static final int[][] UV = { { 0, 0 }, { 16, 16 }, { 40, 16 }, { 32, 48 }, { 0, 16 }, { 16, 48 } };
	private static final int[][] SHELL_UV = { { 32, 0 }, { 16, 32 }, { 40, 32 }, { 48, 48 }, { 0, 32 }, { 0, 48 } };
	/** Faces: 0 top, 1 bottom, 2 right (-x), 3 front (-z), 4 left (+x), 5 back. */
	static final float[][] NORMAL = { { 0, 1, 0 }, { 0, -1, 0 }, { -1, 0, 0 }, { 0, 0, -1 }, { 1, 0, 0 }, { 0, 0, 1 } };
	/** The two corners of each edge (left, up, right, down). */
	static final int[] EDGE_A = { 0, 0, 1, 2 }, EDGE_B = { 3, 1, 2, 3 };

	final int n;
	final byte[] part, face;
	final float[] x, y, z;
	/** Texel at 128 px: the suit's base layer, and its raised layer. */
	final int[] base, shell;
	/** Neighbours: left, up, right, down (4 per cell). */
	final int[] nb;
	/** Corners (relative to the part's pivot) at height 0, and how they move per px of height: 4 x 3 per cell. */
	final float[] corner, grow;
	/** Every square, and only the first of each block of 2 x 2 (for wearers further off), with those blocks' neighbours. */
	final int[] all, leads, lead, nbLead;
	/** Small lumps, big swells, how round the goo is near a box edge. */
	final float[] lump, ridge, round;
	final int[] first = new int[7];
	/** Unit directions along a face's rows and columns, per face. */
	final float[][] along = new float[6][], down = new float[6][];
	private final int[][] links;
	private final float[][] linkLength;

	private static GooCells instance;

	static synchronized GooCells get() {
		if (instance == null) {
			instance = new GooCells();
		}
		return instance;
	}

	/** Where a point (a, b) of a face's texture sits in the box (0..1 each way): the vanilla skin unwrap. */
	private static float[] par(int f, float a, float b) {
		return switch (f) {
			case 0 -> new float[] { a, 1, 1 - b };
			case 1 -> new float[] { a, 0, 1 - b };
			case 2 -> new float[] { 0, 1 - b, 1 - a };
			case 3 -> new float[] { a, 1 - b, 0 };
			case 4 -> new float[] { 1, 1 - b, a };
			default -> new float[] { 1 - a, 1 - b, 1 };
		};
	}

	private static int[] region(int[] uv, float[] box, int f) {
		int sx = (int) box[3], sy = (int) box[4], sz = (int) box[5], u = uv[0], v = uv[1];
		return switch (f) {
			case 0 -> new int[] { u + sz, v, sx, sz };
			case 1 -> new int[] { u + sz + sx, v, sx, sz };
			case 2 -> new int[] { u, v + sz, sz, sy };
			case 3 -> new int[] { u + sz, v + sz, sx, sy };
			case 4 -> new int[] { u + sz + sx, v + sz, sz, sy };
			default -> new int[] { u + 2 * sz + sx, v + sz, sx, sy };
		};
	}

	private GooCells() {
		int total = 0;
		for (float[] b : BOX) {
			total += (int) (8 * (b[3] * b[5] + b[4] * b[5] + b[3] * b[4]));
		}
		n = total;
		part = new byte[n];
		face = new byte[n];
		x = new float[n];
		y = new float[n];
		z = new float[n];
		base = new int[n];
		shell = new int[n];
		nb = new int[n * 4];
		Arrays.fill(nb, -1);
		corner = new float[n * 12];
		grow = new float[n * 12];
		lump = new float[n];
		ridge = new float[n];
		round = new float[n];
		int k = 0;
		int[][] start = new int[6][6];
		int[] wide = new int[n], high = new int[n], ci = new int[n], cj = new int[n];
		for (int p = 0; p < 6; p++) {
			first[p] = k;
			float[] q = BOX[p];
			for (int f = 0; f < 6; f++) {
				start[p][f] = k;
				int[] a = region(UV[p], q, f), s = region(SHELL_UV[p], q, f);
				int w = a[2] * 2, h = a[3] * 2;
				if (along[f] == null) {
					float[] o = par(f, 0, 0), r = par(f, 1, 0), d = par(f, 0, 1);
					along[f] = new float[] { r[0] - o[0], r[1] - o[1], r[2] - o[2] };
					down[f] = new float[] { d[0] - o[0], d[1] - o[1], d[2] - o[2] };
				}
				for (int j = 0; j < h; j++) {
					for (int i = 0; i < w; i++, k++) {
						part[k] = (byte) p;
						face[k] = (byte) f;
						ci[k] = i;
						cj[k] = j;
						wide[k] = w;
						high[k] = h;
						base[k] = (a[1] * 2 + j) * 128 + a[0] * 2 + i;
						shell[k] = (s[1] * 2 + j) * 128 + s[0] * 2 + i;
						float[] c = par(f, (i + .5f) / w, (j + .5f) / h);
						x[k] = q[0] + c[0] * q[3];
						y[k] = q[1] + c[1] * q[4];
						z[k] = q[2] + c[2] * q[5];
						float[][] cr = { par(f, i / (float) w, j / (float) h), par(f, (i + 1) / (float) w, j / (float) h),
								par(f, (i + 1) / (float) w, (j + 1) / (float) h), par(f, i / (float) w, (j + 1) / (float) h) };
						for (int e = 0; e < 4; e++) {
							for (int m = 0; m < 3; m++) {
								corner[k * 12 + e * 3 + m] = q[m] + cr[e][m] * q[m + 3] - PIVOT[p][m];
								grow[k * 12 + e * 3 + m] = 2 * cr[e][m] - 1;
							}
						}
						lump[k] = Goo.vn(x[k] * .55f + 9, y[k] * .55f, z[k] * .55f + 4) * .9f + Goo.hash(i, j, f + p * 7) * .1f;
						ridge[k] = 1 - 2 * Math.abs(Goo.vn(x[k] * .3f + 40, y[k] * .3f + 7, z[k] * .3f + 3) - .5f);
						int d = Math.min(Math.min(i, w - 1 - i), Math.min(j, h - 1 - j));
						round[k] = d == 0 ? .5f : d == 1 ? .72f : d == 2 ? .88f : 1f;
					}
				}
			}
		}
		first[6] = k;
		// neighbours in the face, and over the box's edges: the closest square of another face to the middle of this edge
		int[] di = { -1, 0, 1, 0 }, dj = { 0, -1, 0, 1 };
		for (int c = 0; c < n; c++) {
			int p = part[c], f = face[c], w = wide[c];
			for (int e = 0; e < 4; e++) {
				int i = ci[c] + di[e], j = cj[c] + dj[e];
				if (i >= 0 && j >= 0 && i < w && j < high[c]) {
					nb[c * 4 + e] = start[p][f] + j * w + i;
					continue;
				}
				float[] m = new float[3];
				for (int q = 0; q < 3; q++) {
					m[q] = (corner[c * 12 + EDGE_A[e] * 3 + q] + corner[c * 12 + EDGE_B[e] * 3 + q]) / 2 + PIVOT[p][q];
				}
				float best = .6f;
				for (int o = first[p]; o < first[p + 1]; o++) {
					if (face[o] != f) {
						float d = Goo.len(x[o] - m[0], y[o] - m[1], z[o] - m[2]);
						if (d < best) {
							best = d;
							nb[c * 4 + e] = o;
						}
					}
				}
			}
		}
		all = new int[n];
		lead = new int[n];
		leads = new int[n / 4];
		nbLead = new int[n * 4];
		int l4 = 0;
		for (int c = 0; c < n; c++) {
			all[c] = c;
			lead[c] = c - (ci[c] & 1) - (cj[c] & 1) * wide[c];
			if (lead[c] == c) {
				leads[l4++] = c;
			}
		}
		for (int c : leads) {
			for (int e = 0; e < 4; e++) {
				int o = nb[(e < 2 ? c : e == 2 ? c + 1 : c + wide[c]) * 4 + e];
				nbLead[c * 4 + e] = o < 0 ? -1 : lead[o];
			}
		}
		// the graph the goo spreads along: neighbours, corners, and hops at the shoulders, hips and neck
		List<List<float[]>> g = new ArrayList<>();
		for (int c = 0; c < n; c++) {
			List<float[]> l = new ArrayList<>();
			g.add(l);
			for (int e = 0; e < 4; e++) {
				int o = nb[c * 4 + e];
				if (o >= 0) {
					l.add(new float[] { o, Math.max(.5f, apart(c, o)) });
					int o2 = nb[o * 4 + (e + 1) % 4];
					if (face[o] == face[c] && o2 >= 0 && o2 != c) {
						l.add(new float[] { o2, apart(c, o2) });
					}
				}
			}
		}
		hop(g, c -> part[c] == BODY && y[c] > 20, c -> (part[c] == R_ARM || part[c] == L_ARM) && y[c] > 20, 1f);
		hop(g, c -> part[c] == BODY && y[c] < 13, c -> part[c] >= R_LEG && y[c] > 11, 1f);
		hop(g, c -> part[c] == BODY && face[c] == 0, c -> part[c] == HEAD && face[c] == 1, .9f);
		hop(g, c -> part[c] == BODY && y[c] > 23.4f, c -> part[c] == HEAD && y[c] < 24.6f, 2.2f);
		links = new int[n][];
		linkLength = new float[n][];
		for (int c = 0; c < n; c++) {
			List<float[]> l = g.get(c);
			links[c] = new int[l.size()];
			linkLength[c] = new float[l.size()];
			for (int i = 0; i < l.size(); i++) {
				links[c][i] = (int) l.get(i)[0];
				linkLength[c][i] = l.get(i)[1];
			}
		}
	}

	private float apart(int a, int b) {
		return Goo.len(x[a] - x[b], y[a] - y[b], z[a] - z[b]);
	}

	private int[] where(IntPredicate f) {
		return java.util.stream.IntStream.range(0, n).filter(f).toArray();
	}

	private void hop(List<List<float[]>> g, IntPredicate a, IntPredicate b, float reach) {
		int[] to = where(b);
		for (int p : where(a)) {
			for (int q : to) {
				float d = apart(p, q);
				if (d < reach) {
					g.get(p).add(new float[] { q, d + .3f });
					g.get(q).add(new float[] { p, d + .3f });
				}
			}
		}
	}

	interface Cost {
		float of(int from, int to, float length);
	}

	/** Arrival time, way travelled and the square it came from, spreading from {@code sources} (-1 = not a source, else its start time). */
	static final class Spread {
		float[] time, way;
		int[] from;
		float far;
	}

	Spread spread(float[] sources, Cost cost) {
		Spread s = new Spread();
		s.time = new float[n];
		s.way = new float[n];
		s.from = new int[n];
		Arrays.fill(s.time, 1e9f);
		Arrays.fill(s.from, -1);
		PriorityQueue<float[]> q = new PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
		for (int k = 0; k < n; k++) {
			if (sources[k] >= 0) {
				s.time[k] = sources[k];
				q.add(new float[] { sources[k], k });
			}
		}
		while (!q.isEmpty()) {
			float[] top = q.poll();
			int k = (int) top[1];
			if (top[0] > s.time[k]) {
				continue;
			}
			s.far = Math.max(s.far, top[0]);
			for (int i = 0; i < links[k].length; i++) {
				int o = links[k][i];
				float w = top[0] + cost.of(k, o, linkLength[k][i]);
				if (w < s.time[o]) {
					s.time[o] = w;
					s.way[o] = s.way[k] + linkLength[k][i];
					s.from[o] = k;
					q.add(new float[] { w, o });
				}
			}
		}
		return s;
	}

	int nearest(float px, float py, float pz, IntPredicate f) {
		float b = 1e9f;
		int r = 0;
		for (int k = 0; k < n; k++) {
			if (f == null || f.test(k)) {
				float dx = x[k] - px, dy = y[k] - py, dz = z[k] - pz, d = dx * dx + dy * dy + dz * dz;
				if (d < b) {
					b = d;
					r = k;
				}
			}
		}
		return r;
	}

	/** {@code count} squares picked at random (always the same ones for a seed) from those {@code f} allows. */
	int[] pick(int count, IntPredicate f, int seed) {
		int[] l = where(f), r = new int[count];
		for (int i = 0; i < count; i++) {
			r[i] = l[(int) Math.floor(Goo.hash(i, seed) * l.length)];
		}
		return r;
	}
}
