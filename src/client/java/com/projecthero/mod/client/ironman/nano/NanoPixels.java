package com.projecthero.mod.client.ironman.nano;

import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * v0.18.11 Mk XII nanotech, drawn as nothing but Minecraft skins (user: "make it look like a normal minecraft skin ... pixel skeleton and
 * then pixel underarmour and then the suit on top"). For a moment of the clip this paints two ordinary 64 x 64 textures: the wearer's own
 * skin with the pixel skeleton and the under-armour on it, and the suit's texture as far as the suit has come. The game then draws both the
 * way it always draws a skin and a worn suit, so light, hurt flash and shadows are the game's own.
 *
 * <p>Every texel has its place on the body and its distance from the chest unit along the body; that distance is the order things grow in.
 * No game classes in here: the preview tool runs the same code. Colours are ARGB.
 */
public final class NanoPixels {
	/** The clip's moments (seconds). */
	public static final double TAP = .38, WAKE = .40, FRAME0 = .58, FRAME = .95, UNDER0 = 1.40, PLATE0 = 2.42, HELMET = 3.52, FACE = 4.10, EYES = 4.44, CLOAK0 = 4.74;
	/** Suit-down: the eyes go out, the suit runs back, the under-armour, the skeleton, the unit shuts. */
	public static final double D_EYES = .12, D_SUIT = .20, D_SUIT_SPAN = .95, D_UNDER = 1.00, D_UNDER_SPAN = .85, D_LINES = 1.72, D_LINES_SPAN = .70, D_SHUT = 2.46;
	private static final double NEVER = 1e9;

	private static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
	/** x, y, z (px, y down, the front is -z), w, h, d, and where the part starts in the skin: first and second layer. */
	private static final int[][] WIDE = { { -4, -8, -4, 8, 8, 8, 0, 0, 32, 0 }, { -4, 0, -2, 8, 12, 4, 16, 16, 16, 32 }, { -8, 0, -2, 4, 12, 4, 40, 16, 40, 32 },
			{ 4, 0, -2, 4, 12, 4, 32, 48, 48, 48 }, { -4, 12, -2, 4, 12, 4, 0, 16, 0, 32 }, { 0, 12, -2, 4, 12, 4, 16, 48, 0, 48 } };

	private static final int TIP = 0xFFD5DADF, FRESH = 0xFF99A0A8, EDGE = 0xFFC92A2A;

	/** Texel by texel of the first layer (index = y * 64 + x); -1 where the skin has none. */
	private final int[] part = new int[4096], outer = new int[4096];
	private final double[] x = new double[4096], y = new double[4096], z = new double[4096];
	private final double[] body = new double[4096], line = new double[4096], near = new double[4096];
	/** When the skeleton, the under-armour and the suit reach a texel; and when they leave it. */
	private final double[] boneUp = new double[4096], underUp = new double[4096], suitUp = new double[4096], boneDown = new double[4096], underDown = new double[4096],
			suitDown = new double[4096];
	private final int[] bones, under;
	/** The texels round each texel, over the edges of the body and on to the next part too. */
	private final int[][] beside = new int[4096][];

	public NanoPixels(int[] bones, int[] under, boolean slim) {
		this.bones = bones;
		this.under = under;
		Arrays.fill(part, -1);
		for (int p = 0; p < 6; p++) {
			int[] b = WIDE[p].clone();
			if (slim && (p == RARM || p == LARM)) {
				b[3] = 3;
				b[0] = p == RARM ? -7 : 4;
			}
			lay(p, b);
		}
		boolean[] all = new boolean[4096], drawn = new boolean[4096];
		for (int i = 0; i < 4096; i++) {
			all[i] = part[i] >= 0;
			drawn[i] = all[i] && bones[i] >>> 24 > 127;
		}
		neighbours();
		boolean[] unit = new boolean[4096];
		for (int i = 0; i < 4096; i++) {
			unit[i] = all[i] && part[i] == BODY && z[i] < -1.9 && Math.abs(x[i]) < 2 && y[i] > 1 && y[i] < 5;
		}
		walk(unit, all, body);
		walk(unit, drawn, line);
		walk(drawn, all, near);
		order();
	}

	private void lay(int p, int[] b) {
		int w = b[3], h = b[4], d = b[5];
		for (int f = 0; f < 6; f++) {
			int fw = f == 0 || f == 2 ? d : w, fh = f < 4 ? h : d;
			int u0 = switch (f) { case 0 -> 0; case 1, 4 -> d; case 2, 5 -> d + w; default -> 2 * d + w; }, v0 = f < 4 ? d : 0;
			for (int v = 0; v < fh; v++) {
				for (int u = 0; u < fw; u++) {
					int i = (b[7] + v0 + v) * 64 + b[6] + u0 + u;
					double a = u + .5, c = v + .5;
					part[i] = p;
					outer[i] = (b[9] + v0 + v) * 64 + b[8] + u0 + u;
					x[i] = b[0] + switch (f) { case 0 -> 0; case 2 -> w; case 3 -> w - a; default -> a; };
					y[i] = b[1] + switch (f) { case 4 -> 0; case 5 -> h; default -> c; };
					z[i] = b[2] + switch (f) { case 0 -> d - a; case 1 -> 0; case 2 -> a; case 3 -> d; default -> d - c; };
				}
			}
		}
	}

	private void neighbours() {
		int[] found = new int[64];
		for (int i = 0; i < 4096; i++) {
			int n = 0;
			for (int k = 0; k < 4096 && part[i] >= 0; k++) {
				double dx = x[k] - x[i], dy = y[k] - y[i], dz = z[k] - z[i];
				if (k != i && part[k] >= 0 && dx * dx + dy * dy + dz * dz < 2.3) { // the one next to it, the one across an edge, the part next door
					found[n++] = k;
				}
			}
			beside[i] = Arrays.copyOf(found, n);
		}
	}

	/** Has something reached this texel ({@code at}) but not yet every texel round it? Only texels of the same part count. */
	private boolean edge(double[] at, int i, double t, boolean up) {
		for (int k : beside[i]) {
			if (part[k] == part[i] && Math.abs(at[k]) < NEVER && (up ? t < at[k] : t >= at[k]) && square(i, k)) {
				return true;
			}
		}
		return false;
	}

	/** Side by side, not corner to corner. */
	private boolean square(int i, int k) {
		double dx = x[k] - x[i], dy = y[k] - y[i], dz = z[k] - z[i];
		return dx * dx + dy * dy + dz * dz < 1.1;
	}

	/** Shortest way over the body from any of {@code from}; leaving the {@code easy} texels costs a lot. */
	private void walk(boolean[] from, boolean[] easy, double[] out) {
		Arrays.fill(out, NEVER);
		PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		for (int i = 0; i < 4096; i++) {
			if (from[i]) {
				out[i] = 0;
				open.add(new double[] { 0, i });
			}
		}
		while (!open.isEmpty()) {
			double[] q = open.poll();
			int i = (int) q[1];
			if (q[0] > out[i]) {
				continue;
			}
			for (int k : beside[i]) {
				double dx = x[k] - x[i], dy = y[k] - y[i], dz = z[k] - z[i];
				double to = q[0] + Math.sqrt(dx * dx + dy * dy + dz * dz) * (easy[k] ? 1 : 6);
				if (to < out[k] - 1e-6) {
					out[k] = to;
					open.add(new double[] { to, k });
				}
			}
		}
	}

	private static double hash(int a, int b) {
		int h = a * 374761393 + b * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffffff) / (double) 0x1000000;
	}

	private void order() {
		double far = 0, longest = 0, neck = NEVER, crown = 0;
		for (int i = 0; i < 4096; i++) {
			if (part[i] < 0) {
				continue;
			}
			far = Math.max(far, body[i]);
			if (bones[i] >>> 24 > 127) {
				longest = Math.max(longest, line[i]);
			}
			if (part[i] == HEAD) {
				neck = Math.min(neck, body[i]);
				crown = Math.max(crown, body[i]);
			}
		}
		for (int i = 0; i < 4096; i++) {
			if (part[i] < 0) {
				continue;
			}
			// uneven in little clumps as well as texel by texel, so the edge creeps instead of marching
			double n = hash(i, 5) * .6 + hash((int) Math.floor(x[i] / 2 + 40) * 64 + (int) Math.floor(y[i] / 2 + 40), (int) Math.floor(z[i] / 2 + 9)) * .4;
			double b = body[i] / far, l = Math.min(1, line[i] / longest);
			boolean bone = bones[i] >>> 24 > 127;
			boneUp[i] = bone ? FRAME0 + FRAME * Math.pow(l, .85) : NEVER;
			boneDown[i] = bone ? D_LINES + D_LINES_SPAN * (1 - Math.pow(l, .85)) : -NEVER;
			double gap = Math.min(3, near[i]) / 3;
			underUp[i] = UNDER0 + .50 * b + .30 * gap + .14 * n;
			underDown[i] = D_UNDER + D_UNDER_SPAN * ((1 - b) * .62 + (1 - gap) * .24 + n * .14);
			if (part[i] == HEAD) {
				double k = (body[i] - neck) / (crown - neck);
				boolean face = z[i] < -3.9;
				double edge = Math.max(Math.abs(x[i]), Math.abs(y[i] + 4) + .5); // the face shuts from its rim to the eyes
				suitUp[i] = face ? FACE - .30 + .30 * (1 - edge / 4) + .05 * n : HELMET + .46 * k + .10 * n;
				suitDown[i] = face ? D_SUIT + .16 * (1 - edge / 4) + .03 * n : D_SUIT + .14 + .30 * (1 - k) + .08 * n;
			} else {
				suitUp[i] = PLATE0 + 1.32 * b + .10 * n;
				suitDown[i] = D_SUIT + .12 + (D_SUIT_SPAN - .12) * ((1 - b) * .86 + .14 * n);
			}
		}
	}

	// ================================================================ a moment

	/** The step of the clock the picture belongs to: nothing changes between two of them. */
	public static int frame(double t) {
		return (int) Math.floor(t * 40);
	}

	/**
	 * The wearer's skin at clip time {@code t}. {@code skin} is their own; a second-layer texel ({@code shown}: is that part's second layer
	 * switched on?) carries the skeleton if there is one, and is gone as soon as the under-armour has its place.
	 */
	public void skin(double t, boolean up, int[] skin, boolean[] shown, int[] out) {
		System.arraycopy(skin, 0, out, 0, 4096);
		for (int i = 0; i < 4096; i++) {
			int p = part[i];
			if (p < 0) {
				continue;
			}
			int o = outer[i];
			if (!shown[p]) {
				out[o] = 0;
			}
			double u = up ? t - underUp[i] : underDown[i] - t, s = up ? t - boneUp[i] : boneDown[i] - t;
			boolean armoured = up ? t >= suitUp[i] : t < suitDown[i];
			if (u >= 0 || armoured) {
				if (under[i] >>> 24 > 127) {
					out[i] = !armoured && edge(up ? underUp : underDown, i, t, up) ? FRESH : under[i];
					out[o] = 0;
				} else if (armoured) {
					out[o] = 0; // the eyes: the wearer's own, until the helmet is over them
				}
			} else if (s >= 0) {
				int c = edge(up ? boneUp : boneDown, i, t, up) ? TIP : bones[i];
				out[i] = c;
				if (out[o] >>> 24 > 127) {
					out[o] = c;
				}
			}
		}
	}

	/** The suit's texture and its lights at clip time {@code t}: whole texels, a thin red line where it is growing. */
	public void suit(double t, boolean up, int[] suit, int[] lights, int[] out, int[] outLights) {
		Arrays.fill(out, 0);
		Arrays.fill(outLights, 0);
		boolean eyes = up ? t >= EYES || t > EYES - .16 && t < EYES - .11 : t < D_EYES;
		for (int i = 0; i < 4096; i++) {
			if (part[i] < 0) {
				continue;
			}
			double on = up ? t - suitUp[i] : suitDown[i] - t;
			if (on < 0) {
				continue;
			}
			int o = outer[i];
			boolean lit = part[i] != HEAD || eyes;
			if (edge(up ? suitUp : suitDown, i, t, up)) {
				out[i] = outLights[i] = EDGE;
			} else {
				out[i] = lit || lights[i] >>> 24 == 0 ? suit[i] : dark(suit[i]);
				out[o] = lit || lights[o] >>> 24 == 0 ? suit[o] : dark(suit[o]);
				if (lit) {
					outLights[i] = lights[i];
					outLights[o] = lights[o];
				}
			}
		}
	}

	private static int dark(int c) {
		return c & 0xFF000000 | (c >> 16 & 0xFF) / 4 << 16 | (c >> 8 & 0xFF) / 4 << 8 | (c & 0xFF) / 4;
	}

	/** Is the unit still in sight, or has the suit's own reactor taken its place? */
	public static boolean unit(double t, boolean up) {
		return up ? t < PLATE0 + .02 : t > D_SUIT + D_SUIT_SPAN - .12;
	}
}
