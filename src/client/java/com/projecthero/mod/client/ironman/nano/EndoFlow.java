package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;
import com.projecthero.mod.ironman.endosym.EndoSymClip.Touch;

import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * v0.18.11 Mk XVIII (the film the user approved): when which half pixel of the wearer's skin turns to metal, from the spot the living suit took hold of. A
 * patch round that spot, dark veins from it to both hands and both feet, the gauntlets and the boots, then everything else, the hood, and
 * the face last; if it lands on the head, the head at once. Worked out once a clip, on the nanotech's own thread, from the spot and a seed:
 * the same for every viewer. Times are the film's seconds from the touch; {@link #pace} turns the clip's own into them.
 */
final class EndoFlow {
	static final int N = NanoRig.CELLS.size();
	private static final double VEIN = 30, PATCH = 7, GLOVES = 15, REST = 11;

	/** The body's half pixels as a net: the neighbours of cell i are {@code to[from[i]] .. to[from[i + 1] - 1]}, {@code cost} the way there. */
	private static float[] x, y, z;
	private static int[] from, to;
	private static float[] cost;
	/** Is this one of the hood's (the open helmet), and how late the metal gets to it as the face shuts. */
	static boolean[] hood;
	static float[] helm;

	/** When it turns to metal, when a vein reaches it, how far that is from the touch. */
	final float[] at = new float[N], vein = new float[N], far;
	/** The head's hood is done; all is done; and the film's seconds in one of the clip's. */
	final double hooded, end, pace;
	/** Four fifths of either arm are metal, in the same seconds: the elbow end, right at the lens in first person, goes last. */
	final double arms;
	private final Touch touch;
	private final int seed;

	/** A tendril that whips off the metal as it spreads: in the space of its part (px). */
	record Whip(int part, double x, double y, double z, double[] d, double[] e, double from, double till, double length, double curl, double wide, int k, boolean dark) {
	}

	final Whip[] whips;

	boolean fits(Touch t, int s) {
		return seed == s && touch.equals(t);
	}

	EndoFlow(Touch touch, int seed, double clip) {
		net();
		this.touch = touch;
		this.seed = seed;
		int start = cell(touch.part(), touch.face(), touch.u(), touch.v());
		int[] back = new int[N];
		float[] none = new float[N];
		Arrays.fill(none, 1e9f);
		none[start] = 0f;
		far = spread(none, 1, back);
		Arrays.fill(at, 1e9f);
		Arrays.fill(vein, 1e9f);
		int[] ends = new int[4];
		for (int i = 0; i < 4; i++) {
			ends[i] = cell(NanoRig.RARM + i, NanoRig.D, 2, 2);
			vein(ends[i], 99, back);
		}
		for (int q = 0; q < 16; q++) {
			int i = (int) (NanoRig.hash(q, seed, 1, 18) * N);
			vein(i, far[i] * .92, back);
		}
		for (int i = 0; i < N; i++) {
			if (far[i] < 5) {
				at[i] = (float) (far[i] / PATCH);
			}
		}
		double done = 0;
		for (int k = 0; k < 4; k++) { // the gauntlets and the boots
			int e = ends[k];
			double first = .05 + far[e] / VEIN, top = k < 2 ? 17.5 : 5.5;
			for (int i = 0; i < N; i++) {
				if (NanoRig.CELLS.get(i).part == NanoRig.RARM + k && y[i] < top) {
					double dx = (x[i] - x[e]) * .5, dy = y[i] - y[e], dz = z[i] * .5;
					double a = first + Math.sqrt(dx * dx + dy * dy + dz * dz) / GLOVES + (NanoRig.hash(i, 4, seed, 6) - .5) * .12;
					at[i] = (float) Math.min(at[i], a);
					done = Math.max(done, a);
				}
			}
		}
		boolean head = touch.part() == NanoRig.HEAD;
		float[] src = new float[N];
		for (int i = 0; i < N; i++) {
			src[i] = at[i] > 1e8f ? 1e9f : (float) Math.max(at[i], far[i] < 5 && head ? at[i] : done * .8);
		}
		float[] all = spread(src, REST, null);
		double body = 0, hoodDone = 0;
		int count = 0;
		float[] sleeve = new float[N];
		for (int i = 0; i < N; i++) {
			at[i] = Math.min(at[i], all[i]);
			if (NanoRig.CELLS.get(i).part != NanoRig.HEAD) {
				body = Math.max(body, at[i]);
				if (NanoRig.CELLS.get(i).part == NanoRig.RARM || NanoRig.CELLS.get(i).part == NanoRig.LARM) {
					sleeve[count++] = at[i];
				}
			} else if (hood[i]) {
				hoodDone = Math.max(hoodDone, at[i]);
			}
		}
		if (head) {
			hoodDone = Math.min(hoodDone, body);
		} else {
			hoodDone += .12;
			for (int i = 0; i < N; i++) {
				if (NanoRig.CELLS.get(i).part == NanoRig.HEAD && !hood[i]) {
					at[i] = (float) (hoodDone + helm[i] * .55);
				}
			}
		}
		hooded = hoodDone;
		java.util.Arrays.sort(sleeve, 0, count);
		arms = sleeve[count * 4 / 5] + .15;
		end = Math.max(body, hoodDone + .6);
		pace = (end + .55) / clip;
		whips = new Whip[70];
		for (int q = 0; q < whips.length; q++) {
			whips[q] = whip(q);
		}
	}

	private Whip whip(int q) {
		int i = (int) (r(q, 7) * N);
		Cell c = NanoRig.CELLS.get(i);
		if (c.part == NanoRig.HEAD && r(q, 2) > .3 || c.f >= NanoRig.T) {
			return null;
		}
		double[] d = { (r(q, 3) - .5) * .8, (r(q, 4) - .3) * .9, (r(q, 5) - .5) * .8 };
		boolean side = c.f == NanoRig.R || c.f == NanoRig.L;
		d[side ? 0 : 2] += c.f == NanoRig.R || c.f == NanoRig.B ? 1 : -1;
		double[] e = side ? new double[] { 0, .3 + r(q, 6), z[i] > 0 ? -1 : 1 } : new double[] { x[i] > 0 ? -1 : 1, .4, .2 };
		double t0 = at[i] - .05;
		return new Whip(c.part, x[i], y[i], z[i], d, e, t0, t0 + .5 + r(q, 7) * .6, 6 + r(q, 8) * 13, 2.6 + r(q, 9) * 2.4, .2 + r(q, 10) * .32, q + seed * 9, q % 5 == 0);
	}

	/** The line of a tendril at the film's second {@code s}, {@code g} of it out, into {@code line}; returns the two directions across it. */
	static double[] bend(Whip w, double g, double s, int steps, double[][] line) {
		double[] d = w.d(), e = w.e();
		double dl = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), dx = d[0] / dl, dy = d[1] / dl, dz = d[2] / dl, k = e[0] * dx + e[1] * dy + e[2] * dz;
		double ex = e[0] - dx * k, ey = e[1] - dy * k, ez = e[2] - dz * k, el = Math.max(1e-6, Math.sqrt(ex * ex + ey * ey + ez * ez));
		ex /= el;
		ey /= el;
		ez /= el;
		double ux = dy * ez - dz * ey, uy = dz * ex - dx * ez, uz = dx * ey - dy * ex, step = w.length() * g / steps;
		line[0][0] = w.x();
		line[0][1] = w.y();
		line[0][2] = w.z();
		for (int i = 0; i < steps; i++) {
			double u = i / (double) steps, th = w.curl() * g * Math.pow(u, 1.35) + .32 * Math.sin(u * 5 - s * 6.5 + w.k() * 2.1) * u, a = Math.cos(th), b = Math.sin(th),
					c = .35 * Math.sin(u * 4 + s * 5 + w.k()), l = step / Math.sqrt(1 + c * c);
			line[i + 1][0] = line[i][0] + (dx * a + ex * b + ux * c) * l;
			line[i + 1][1] = line[i][1] + (dy * a + ey * b + uy * c) * l;
			line[i + 1][2] = line[i][2] + (dz * a + ez * b + uz * c) * l;
		}
		return new double[] { ex, ey, ez, ux, uy, uz };
	}

	private double r(int q, int n) {
		return NanoRig.hash(q, n, seed, 41);
	}

	/** Back along the way from the touch to cell {@code i}: the vein, and the odd pixel beside it. */
	private void vein(int i, double stop, int[] back) {
		for (; i >= 0; i = back[i]) {
			if (far[i] > stop) {
				continue;
			}
			vein[i] = (float) Math.min(vein[i], .05 + far[i] / VEIN);
			if (far[i] < stop * .75) {
				int f = NanoRig.CELLS.get(i).f;
				for (int k = from[i]; k < from[i + 1]; k++) {
					int j = to[k];
					if (NanoRig.CELLS.get(j).f == f && NanoRig.hash(j, 1, 2, 3) > .72) {
						vein[j] = (float) Math.min(vein[j], .09 + far[i] / VEIN);
					}
				}
			}
		}
	}

	private static int cell(int part, int face, double u, double v) {
		int[][] g = NanoRig.AT[part][face];
		return g[Math.max(0, Math.min(g.length - 1, (int) (u * 2)))][Math.max(0, Math.min(g[0].length - 1, (int) (v * 2)))];
	}

	/** The quickest way to every cell from those that have a time already ({@code begin} below 1e8), {@code rate} px a second. */
	private static float[] spread(float[] begin, double rate, int[] back) {
		float[] d = begin.clone();
		if (back != null) {
			Arrays.fill(back, -1);
		}
		PriorityQueue<Long> q = new PriorityQueue<>();
		for (int i = 0; i < N; i++) {
			if (d[i] < 1e8f) {
				q.add((long) (d[i] * 1e6) << 13 | i);
			}
		}
		while (!q.isEmpty()) {
			long e = q.poll();
			int i = (int) (e & 8191);
			if ((e >> 13) > (long) (d[i] * 1e6)) {
				continue;
			}
			for (int k = from[i]; k < from[i + 1]; k++) {
				int j = to[k];
				float n = (float) (d[i] + cost[k] / rate);
				if (n < d[j] - 1e-5f) {
					d[j] = n;
					if (back != null) {
						back[j] = i;
					}
					q.add((long) (n * 1e6) << 13 | j);
				}
			}
		}
		return d;
	}

	/** The net and the hood, once a game. */
	static synchronized void net() {
		if (from != null) {
			return;
		}
		x = new float[N];
		y = new float[N];
		z = new float[N];
		hood = new boolean[N];
		helm = new float[N];
		java.util.Map<Integer, java.util.List<Integer>> near = new java.util.HashMap<>();
		for (int i = 0; i < N; i++) {
			Cell c = NanoRig.CELLS.get(i);
			double[] p = NanoRig.at(c);
			x[i] = (float) p[0];
			y[i] = (float) p[1];
			z[i] = (float) p[2];
			near.computeIfAbsent(box(x[i], y[i], z[i], 0, 0, 0), k -> new java.util.ArrayList<>()).add(i);
			if (c.part == NanoRig.HEAD) {
				hood[i] = hood(c.f, c.u, c.v);
				helm[i] = (float) late(c.f, c.u, c.v);
			}
		}
		int[] first = new int[N + 1], all = new int[N * 48];
		float[] w = new float[all.length];
		int n = 0;
		for (int i = 0; i < N; i++) {
			first[i] = n;
			double rough = .45 + 1.5 * EraSurface.noise(x[i] * .8 + 30, y[i] * .6, z[i] * .8 + 30);
			for (int k = 0; k < 27; k++) {
				for (int j : near.getOrDefault(box(x[i], y[i], z[i], k % 3 - 1, k / 3 % 3 - 1, k / 9 - 1), java.util.List.of())) {
					double a = x[i] - x[j], b = y[i] - y[j], c = z[i] - z[j], e = Math.sqrt(a * a + b * b + c * c);
					if (j != i && e < .75 && n < all.length) {
						all[n] = j;
						w[n++] = (float) ((e + .05) * rough);
					}
				}
			}
		}
		first[N] = n;
		to = Arrays.copyOf(all, n);
		cost = Arrays.copyOf(w, n);
		from = first;
	}

	private static int box(float x, float y, float z, int a, int b, int c) {
		return ((int) Math.floor(x) + a + 40) << 14 | ((int) Math.floor(y) + b + 10) << 7 | (int) Math.floor(z) + c + 40;
	}

	// ---------------------------------------------------------------- the hood

	/**
	 * Does the open helmet cover this spot of the head (u, v in skin pixels)? A solid hood on the back and the sides, a thin edge over the brow, a small
	 * square over the hair, the front of the cheeks open and the hair on top bare. The shape is the helmet's of KKLuke's Superior Iron Man skin
	 * (planetminecraft.com, skin 5486667), in our suit's own colours.
	 */
	static boolean hood(int f, double u, double v) {
		double up = 8 - v, side = Math.abs(u - 4);
		return switch (f) {
			case NanoRig.T -> false;
			case NanoRig.D -> true;
			case NanoRig.F -> up > 7 ? side < 1 : up > 6.5 || up < 1 || side > 3.5;
			case NanoRig.B -> up <= 7;
			default -> up <= 7 && !(front(f, u) < 1 && up > 3 && up < 6);
		};
	}

	/** On a side of the head: how far from the face (px). */
	private static double front(int f, double u) {
		return f == NanoRig.R ? 8 - u : u;
	}

	/** 0..1: the metal shuts the face from the edges to the middle, the top from the rim. */
	static double late(int f, double u, double v) {
		if (f == NanoRig.F) {
			return NanoRig.cl((3.6 - Math.max(Math.abs(u - 4), Math.abs(8 - v - 3.6) * 1.15)) / 3.6) * .75 + .12;
		}
		return f == NanoRig.T ? NanoRig.cl(.3 + (4 - Math.max(Math.abs(u - 4), Math.abs(v - 4))) / 8) : .25;
	}

	private static final int[] METAL = { 0x222226, 0x677788, 0x899BB6, 0xACBCD0, 0xBECEDE, 0xD6E0EA };

	/** The hood's own colour here (RGB), with 1 in the top byte where it is one of its lights: a U on each ear, one under the chin, two at the back. */
	static int hoodPaint(int f, double u, double v) {
		double y = 8 - v, ax = Math.abs(u - 4), front = front(f, u) - 4;
		boolean side = f == NanoRig.R || f == NanoRig.L;
		if (side && (Math.abs(front) > 1 && Math.abs(front) < 1.5 && y > 2.5 && y < 5 || Math.abs(front) < 1.5 && y > 2 && y < 2.5)
				|| f == NanoRig.F && y < .75 && ax < 1 || f == NanoRig.B && ax < 1 && (y > 3 && y < 3.5 || y > 1 && y < 1.5)) {
			return 0x1CCEFFF;
		}
		int k;
		if (f == NanoRig.F) {
			k = y > 7 ? 5 : y > 6.5 ? 4 : y < .5 ? 2 : 3;
		} else if (f == NanoRig.B) {
			k = y > 5.5 ? 4 : ax > 1 && ax < 2 ? 2 : ax > 3 ? 4 : 3;
		} else {
			k = y > 6 ? 4 : y < 1 ? 2 : front < -2.5 ? 4 : front > 2.5 ? 2 : 3;
		}
		int h = (int) ((NanoRig.hash(f, (int) u, (int) v, 5) - .5) * 12), c = METAL[k];
		return clamp((c >> 16 & 255) + h) << 16 | clamp((c >> 8 & 255) + h) << 8 | clamp((c & 255) + h);
	}

	private static int clamp(int c) {
		return Math.max(0, Math.min(255, c));
	}

	// ---------------------------------------------------------------- living metal

	/** Slow folds of light and dark, never a sweep over the suit (0..255). */
	static double chrome(double x, double y, double z, double t) {
		double a = EraSurface.noise(x * .55 + 40 + Math.sin(t * 1.7) * .4, y * .42 + 90 - t * 1.5, z * .55 + 43), b = EraSurface.noise(x * 1.3 + 49, y * 1.1 + 90 - t * 2.1, z * 1.3 + 40);
		return 66 + 172 * NanoRig.cl((a * .75 + b * .4 - .22) * 1.35);
	}

	/** The black it comes as. */
	static double goo(double x, double y, double z, double t) {
		double a = EraSurface.noise(x * .7 + 40, y * .5 + 90 - t * 1.4, z * .7 + 40);
		return a > .68 ? 70 : a > .55 ? 34 : 17;
	}

	/** The metal {@code age} seconds after it came, over the colour (ABGR) it sets into. */
	static int wet(int i, double age, int suit, double t) {
		double k = NanoRig.sm((age - .2) / .42);
		if (k >= 1) {
			return suit;
		}
		double g = 0, r, gr, b;
		if (age < .24) {
			g = goo(x[i], y[i], z[i], t);
		}
		if (age < .16) {
			r = g;
			gr = g * 1.04;
			b = g * 1.18;
		} else {
			double c = chrome(x[i], y[i], z[i], t), m = age < .24 ? (age - .16) / .08 : 1;
			r = g + (c * .93 - g) * m;
			gr = g * 1.04 + (c * .97 - g * 1.04) * m;
			b = g * 1.18 + (c * 1.03 - g * 1.18) * m;
		}
		return 0xFF000000 | mix(b, suit >> 16 & 255, k) << 16 | mix(gr, suit >> 8 & 255, k) << 8 | mix(r, suit & 255, k);
	}

	static int mix(double a, double b, double k) {
		return (int) Math.max(0, Math.min(255, a + (b - a) * k));
	}

	/** A vein under the skin: a beat runs along it to the hands and feet. */
	int pulse(int i, double t) {
		double p = Math.sin(far[i] * 1.1 - t * 24);
		return p > .55 ? 0xFFE4D4C8 : p > .2 ? 0xFF807068 : 0xFF181312;
	}

	static Part part(int i) {
		return NanoRig.PARTS[NanoRig.CELLS.get(i).part];
	}
}
