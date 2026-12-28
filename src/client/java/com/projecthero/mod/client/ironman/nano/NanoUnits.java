package com.projecthero.mod.client.ironman.nano;

/**
 * v0.18.11 (user: "they need to look like how they look like in the movies and comics"): the chest units of the nanotech suits, which stay on the
 * breastplate as the suit's reactor. Flat, a thin frame round a big light. The Mk XVII's is the film's (Infinity War); the XVI's, XVIII's, XIX's and XX's follow
 * their suit's chest in the comics; the Mk XII has none there and is ours. Every unit is a pile of flat pieces ({@link Slab}); x to the wearer's
 * right, y up from the unit's middle, heights in px off the chest. The same file as in {@code scratchpad/v01811/nanotech_era/previews_v2}.
 */
final class NanoUnits {
	interface Slab { void at(double[][] pts, double lo, double hi, double bev, float[] colour, float[] light); }
	private static final float[] SILVER = { .42f, .47f, .52f }, STEEL = { .13f, .15f, .18f }, BLACK = { .012f, .013f, .018f }, GOLD = { .62f, .36f, .09f };

	private final Slab s; private final double y, bs, down, o; private final float lit; private final float[] hot;
	/** clear: px off the body; open 0..1: the frame's parts let go; lit: 1 = as it waits on the chest; sink 0..1: gone into the suit. */
	private NanoUnits(Slab s, double y, double clear, double open, double lit, double sink, float[] hot) { this.s = s; this.y = y; bs = clear - .05 * sink; down = sink * 1.05; o = .30 * open; this.lit = (float) lit; this.hot = hot; }

	static void draw(Slab s, int mark, double y, double clear, double open, double lit, double sink, float[] hot) {
		// two lights follow the picture and the comic instead of the suit's glow: the film unit's mint, the Endo-Sym's sky blue
		if (mark == 17) hot = new float[] { .24f, .80f, .82f }; if (mark == 18) hot = new float[] { .22f, .66f, 1f };
		NanoUnits u = new NanoUnits(s, y, clear, open, lit, sink, hot);
		switch (mark) { case 12 -> u.wraith(); case 16 -> u.extremis(); case 17 -> u.bleedingEdge(); case 18 -> u.endoSym(); case 19 -> u.modelPrime(); default -> u.godkiller(); }
	}

	private void put(double[][] p, double lo, double hi, double bev, float[] c, float[] e) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[] { p[i][0], y + p[i][1] }; s.at(q, bs + lo - down * Math.min(1, lo + .3), bs + hi - down, bev, c, e); }
	/** On the finished suit: a strip of plate over what the unit's outline leaves bare of the lamp painted on the suit's skin (nothing on two of them). */
	static void cover(Slab s, int mark, double y, double clear) {
		NanoUnits u = new NanoUnits(s, y, clear, 0, 1, 0, null);
		switch (mark) {
			case 12 -> u.strip(1.12, -2.46, -1.30, new float[] { .0103f, .0116f, .0212f });
			case 16 -> u.strip(2.20, 1.40, 1.84, new float[] { .5647f, .0194f, .0075f });
			case 17 -> u.strip(1.10, 1.30, 1.84, new float[] { .3467f, .0110f, .0065f });
			case 19 -> u.strip(1.10, 1.30, 1.84, new float[] { .6445f, .0242f, .0742f });
			default -> { }
		}
	}
	private void strip(double x, double low, double high, float[] c) { put(new double[][] { { -x, high }, { x, high }, { x, low }, { -x, low } }, -.02, .012, 0, c, null); }

	/** The same on both sides. */
	private void both(double[][] p, double lo, double hi, double bev, float[] c, float[] e) { put(p, lo, hi, bev, c, e); double[][] m = new double[p.length][]; for (int i = 0; i < p.length; i++) m[i] = new double[] { -p[p.length - 1 - i][0], p[p.length - 1 - i][1] }; put(m, lo, hi, bev, c, e); }
	/** Light: k = how strong, w = how much of it is white. */
	private float[] light(double k, double w) { float[] r = new float[3]; for (int i = 0; i < 3; i++) r[i] = (float) ((hot[i] * (1 - w) + w) * k * lit); return r; }
	private static double[][] bar(double x0, double y0, double x1, double y1, double w) { double dx = x1 - x0, dy = y1 - y0, l = Math.hypot(dx, dy), nx = -dy / l * w / 2, ny = dx / l * w / 2; return new double[][] { { x0 + nx, y0 + ny }, { x1 + nx, y1 + ny }, { x1 - nx, y1 - ny }, { x0 - nx, y0 - ny } }; }
	private static double[][] round(double cx, double cy, double r, int n) { double[][] p = new double[n][]; for (int i = 0; i < n; i++) { double a = Math.PI * 2 * (i + .5) / n; p[i] = new double[] { cx + r * Math.cos(a), cy + r * Math.sin(a) }; } return p; }
	private static double[][] shift(double[][] p, double dx, double dy) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[] { p[i][0] + dx, p[i][1] + dy }; return q; }
	/** A shield shape: half its width at the top, at the shoulder a little lower, half its width at the foot. */
	private static double[][] shield(double top, double yt, double wide, double yw, double foot, double yf) { return new double[][] { { -top, yt }, { top, yt }, { wide, yw }, { foot, yf }, { -foot, yf }, { -wide, yw } }; }

	/** Mk XVII: the film's nano unit, the user's picture. */
	private void bleedingEdge() {
		put(shield(1.85, 1.50, 2.02, 1.10, .80, -2.12), 0, .26, .06, STEEL, null);
		put(shield(1.62, 1.30, 1.76, .98, .62, -1.88), .22, .36, .04, STEEL, light(.52, .08)); // the face
		both(bar(1.13, .92, .40, -1.62, .12), .34, .41, .02, BLACK, null); // dark lines round the middle
		put(shield(.98, .98, .98, .84, .27, -1.62), .34, .48, .05, SILVER, light(.80, .42)); // the brighter middle
		put(shield(.56, .74, .56, .66, .16, -.90), .46, .52, .05, SILVER, light(.95, .62));
		put(new double[][] { { -.55, 1.56 }, { .55, 1.56 }, { 0, 1.02 } }, .30, .52, .03, BLACK, null); // the notch
		both(shift(bar(2.06, 1.00, .92, -2.10, .20), o, 0), .10, .50, .05, SILVER, null); // the rails
		both(shift(new double[][] { { 1.02, 1.28 }, { 1.86, .96 }, { 2.34, 1.34 }, { 2.30, 2.14 }, { 1.96, 2.22 }, { 1.70, 1.76 } }, o, o), .16, .58, .07, SILVER, null); // the horns
		both(shift(new double[][] { { 1.22, 1.34 }, { 1.84, 1.12 }, { 2.12, 1.40 }, { 2.06, 1.84 }, { 1.80, 1.62 } }, o, o), .54, .64, .03, STEEL, light(.50, .30));
		put(shift(bar(-.62, -2.12, .62, -2.12, .22), 0, -o), .10, .46, .05, SILVER, null);
	}

	/** Mk XVI: the Extremis comics' wide triangle. */
	private void extremis() {
		float[] red = { .20f, .018f, .012f }, dark = { .075f, .010f, .010f };
		put(new double[][] { { -2.25, 1.72 }, { 2.25, 1.72 }, { 2.62, 1.25 }, { .62, -2.02 }, { -.62, -2.02 }, { -2.62, 1.25 } }, 0, .34, .12, red, null);
		put(new double[][] { { -1.98, 1.40 }, { 1.98, 1.40 }, { 2.12, 1.12 }, { .40, -1.66 }, { -.40, -1.66 }, { -2.12, 1.12 } }, .30, .38, .03, dark, null);
		put(new double[][] { { -1.78, 1.20 }, { 1.78, 1.20 }, { 1.86, 1.02 }, { .32, -1.46 }, { -.32, -1.46 }, { -1.86, 1.02 } }, .34, .46, .05, GOLD, light(.70, .05));
		put(new double[][] { { -1.05, .82 }, { 1.05, .82 }, { .16, -.92 }, { -.16, -.92 } }, .44, .52, .05, GOLD, light(.92, .42));
		both(shift(new double[][] { { 2.42, .74 }, { 2.86, .92 }, { 2.80, .30 }, { 1.86, -.98 }, { 1.44, -1.12 } }, o, -o * .5), 0, .24, .06, dark, null); // the two brackets
	}

	/** Mk XVIII: the Endo-Sym's disc in its ring of light, the seam running through it. */
	private void endoSym() {
		float[] white = { .62f, .68f, .74f }, grey = { .22f, .26f, .31f };
		put(bar(0, 2.95 + o, 0, 1.70, .34), 0, .20, .05, grey, null); put(bar(0, -1.70, 0, -2.75 - o, .34), 0, .20, .05, grey, null);
		put(round(0, 0, 2.10, 12), 0, .28, .10, white, null);
		put(round(0, 0, 1.78, 12), .24, .34, .03, grey, light(.60, .02));
		put(round(0, 0, 1.44, 12), .30, .42, .04, white, null);
		put(round(0, 0, 1.20, 12), .38, .50, .05, grey, light(.70, .10));
		put(round(-.10, .12, .66, 12), .48, .55, .04, white, light(.90, .50));
	}

	/** Mk XIX: the Model Prime's tall hexagon on its seam; the little hexagon caps are the film's Mark 85 unit. */
	private void modelPrime() {
		double[][] h = { { 0, 2.45 }, { 1.36, 1.42 }, { 1.36, -1.42 }, { 0, -2.45 }, { -1.36, -1.42 }, { -1.36, 1.42 } };
		put(bar(0, 3.10 + o, 0, 2.30, .26), 0, .20, .04, STEEL, null); put(bar(0, -2.30, 0, -3.10 - o, .26), 0, .20, .04, STEEL, null);
		put(h, 0, .34, .10, GOLD, null); put(k(h, .80), .30, .38, .02, BLACK, null); put(k(h, .72), .34, .46, .05, SILVER, light(.72, .12)); put(k(h, .42), .44, .53, .05, SILVER, light(.92, .55));
		for (int a = -1; a <= 1; a += 2) { double[][] c = shift(k(turned(), .62), a * (1.24 + o), 1.90 + o), d = shift(k(turned(), .52), a * (1.22 + o), -1.86 - o); put(c, .04, .44, .07, GOLD, null); put(shift(k(turned(), .34), a * (1.24 + o), 1.90 + o), .42, .49, .03, STEEL, light(.55, .1)); put(d, .02, .36, .07, STEEL, null); }
	}
	private static double[][] turned() { return round(0, 0, 1, 6); }
	private static double[][] k(double[][] p, double by) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[] { p[i][0] * by, p[i][1] * by }; return q; }

	/** Mk XX: the Godkiller's rings on their chain; in the middle the white lamp of the user's Model 63 skin. */
	private void godkiller() {
		float[] red = { .36f, .012f, .016f }; float[] white = { lit * .92f, lit * .80f, lit * .62f };
		both(bar(1.9, .30, 2.95 + o, .82 + o * .4, .46), 0, .30, .05, GOLD, light(.34, 0));
		put(new double[][] { { -1.25, 2.15 }, { 1.25, 2.15 }, { 2.15, 1.25 }, { 2.15, -1.25 }, { 1.25, -2.15 }, { -1.25, -2.15 }, { -2.15, -1.25 }, { -2.15, 1.25 } }, 0, .28, .12, red, null);
		put(round(0, 0, 1.84, 12), .24, .44, .07, GOLD, light(.60, 0)); put(round(0, 0, 1.36, 12), .40, .46, .02, BLACK, null); put(round(0, 0, 1.06, 12), .42, .54, .06, SILVER, white); put(round(0, 0, .56, 12), .52, .58, .05, SILVER, new float[] { lit, lit * .97f, lit * .9f });
		for (int a = -1; a <= 1; a += 2) { double x = a * (2.98 + o), z = .82 + o * .4; put(round(x, z, .72, 8), .02, .34, .06, GOLD, light(.55, 0)); put(round(x, z, .42, 8), .32, .37, .02, BLACK, null); }
	}

	/** Mk XII: no such unit in the films or comics; ours. The film unit's outline without its horns, black, and only a red V and a slit lit. */
	private void wraith() {
		float[] blue = { .030f, .038f, .062f };
		put(new double[][] { { -1.35, 1.95 }, { 1.35, 1.95 }, { 2.08, 1.30 }, { .34, -2.45 }, { -.34, -2.45 }, { -2.08, 1.30 } }, 0, .30, .10, BLACK, null);
		both(shift(new double[][] { { .30, 1.98 }, { 1.42, 1.98 }, { 2.22, 1.28 }, { 1.72, .92 }, { 1.18, 1.44 }, { .30, 1.44 } }, o, o), .20, .46, .08, blue, null);
		both(bar(1.50, 1.02, .20, -1.95, .36), .26, .42, .04, STEEL, light(.62, .02));
		put(new double[][] { { -.62, 1.00 }, { .62, 1.00 }, { .74, .72 }, { 0, -.92 }, { -.74, .72 } }, .26, .44, .05, STEEL, light(.85, .12));
		put(new double[][] { { -.30, .70 }, { .30, .70 }, { 0, -.36 } }, .42, .50, .03, STEEL, light(1.0, .45));
	}
}
