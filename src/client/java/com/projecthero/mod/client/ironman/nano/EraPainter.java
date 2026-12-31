package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nano.NanoRig.Part;
import com.projecthero.mod.client.ironman.nano.NanoRig.Plate;

import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * v0.18.11 (user: "every one of them should have a different suit up"): the five suit-ups of the Mk XVI to XX, as in the previews the user approved.
 * Extremis comes up through glowing veins, the Bleeding Edge is a dark wave out of the unit, the Endo-Sym flows from where it touched its wearer ({@link EndoFlow}),
 * the Model Prime turns over in hexagons, the Godkiller's plates slam on. Taking a suit off is the same backwards.
 *
 * <p>Almost all of it is pixels of one picture ({@link EraMesh}) on two layers round the body, which are the suit's own. Only the crest of the
 * Mk XVII's wave, the hexagons that turn just now and the Mk XX's 148 plates are pieces of their own, for a moment each.
 */
final class EraPainter extends NanoPainter {
	private static final int LIGHT = EraMesh.WIDE / 2, UNDER = EraMesh.WIDE * EraMesh.HIGH;
	private static final int HEAD = NanoRig.HEAD, BODY = NanoRig.BODY;
	/** Seconds each takes, when its eyes light, and when the unit begins to rise onto the breastplate and how long that takes. */
	private static final double[] LONG = { 3.5, 2.5, 3.6, 1.5, 1.0 }, EYES = { 3.18, 2.22, 3.15, 1.26, .86 }, RIDE = { 1.75, .42, .22, .14, .40 }, RIDES = { .45, .22, .3, .2, .10 };
	/** The gold of the Extremis under-skin (linear). */
	private static final float[] GOLD = { lin(0xC9), lin(0xA2), lin(0x4A) };
	private static final double TURN = .24, LAND = .46;

	private EraSurface at;
	private int m;
	private int[] to;
	private float[] when;
	private final double[] grow = new double[6], lamp = new double[6], top = new double[6], low = new double[6];

	/** The suit and the wearer's clothes on every cell (ABGR; 0: nothing there), and whose they are. */
	private int[] suitIn, suitOver, glowIn, glowOver, cloth;
	private int[] forSuit, forGlow, forSkin;
	private boolean[] forShown;
	private boolean forSlim;
	private int forMark;
	private IntBuffer under;
	/** Extremis: how bright the gold is here. */
	private float[] gold;
	/** Mk XVIII: this clip's way over the body. */
	EndoFlow path;
	/** ... and it is driving the Extremis out of them. */
	boolean virus;

	EraPainter() {
		whiteU = EraMesh.WHITE;
		whiteV = EraMesh.WHITE_DOWN;
	}

	static boolean draws(NanoLook look) {
		return look.mark >= 16 && look.mark <= 20;
	}

	/** A clip of these suits in its own seconds, 0 the bare wearer: {@code t} is on the Mk XII's clock (4 s), and a suit-down runs back. */
	static double seconds(NanoLook look, double t, boolean down) {
		double k = NanoRig.cl(t / com.projecthero.mod.ironman.nano.NanoClip.UP_DONE);
		return LONG[look.mark - 16] * (down ? 1 - k : k);
	}

	static double length(NanoLook look) {
		return length(look.mark);
	}

	static double length(int mark) {
		return LONG[mark - 16];
	}

	static double eyes(NanoLook look) {
		return EYES[look.mark - 16];
	}

	/** {@code pixels} false: the picture of the other view of the same player does for this one. */
	void draw(boolean pixels) {
		EraSurface.load();
		at = EraSurface.get();
		m = look.mark - 16;
		when = at.when[m];
		t = seconds(look, t, down);
		haloGain = 0f; // the picture brings its own light
		super.lamp = true; // and all colours are right already
		prepare();
		for (int i = 0; i < 6; i++) {
			low[i] = .05;
			top[i] = parts[i].outer();
			lamp[i] = lamps(i);
		}
		if (m == 0) {
			for (int i = 0; i < 6; i++) { // swells past its size, then sits
				double k = NanoRig.cl((t - redAt(i)) / .82);
				grow[i] = .2 + .8 * NanoRig.sm(k) + .7 * Math.sin(Math.PI * k) * k;
				if (k > 0) {
					top[i] *= grow[i];
					low[i] *= Math.max(.8, grow[i]);
				}
			}
		} // (user: the Mk XVIII is as thin as the worn suit from its first patch on: both layers stand exactly where the worn ones do)
		if (pixels) {
			to = ((EraMesh) out).cells();
			switch (m) {
				case 0 -> extremis();
				case 1 -> bleedingEdge();
				case 2 -> endoSym();
				case 3 -> modelPrime();
				default -> godkiller();
			}
			((EraMesh) out).done(under);
		}
		out.painted = true;
		layers();
		switch (m) {
			case 1 -> crest();
			case 2 -> whips();
			case 3 -> turning();
			case 4 -> flying();
			default -> {
			}
		}
	}

	// ---------------------------------------------------------------- what lies ready

	private static int texel(int[] image, Part p, int f, double u, double v, boolean outer) {
		return image[(p.texV(f, outer) + (int) v) * 64 + p.texU(f, outer) + (int) u];
	}

	private void prepare() {
		int n = at.cells;
		if (forSuit != suit || forGlow != glow || forMark != look.mark) {
			suitIn = new int[n];
			suitOver = new int[n];
			glowIn = new int[n];
			glowOver = new int[n];
			for (int i = 0; i < n; i++) {
				Part p = NanoRig.PARTS[at.part[i]];
				int f = at.face[i], a = texel(suit, p, f, at.u[i], at.v[i], false), b = texel(suit, p, f, at.u[i], at.v[i], true);
				suitIn[i] = 0xFF000000 | NanoBody.abgr(a);
				suitOver[i] = b >>> 24 > 128 ? 0xFF000000 | NanoBody.abgr(b) : 0;
				a = texel(glow, p, f, at.u[i], at.v[i], false);
				b = texel(glow, p, f, at.u[i], at.v[i], true);
				glowIn[i] = a >>> 24 >= 100 ? 0xFF000000 | NanoBody.abgr(a) : 0;
				glowOver[i] = b >>> 24 >= 100 ? 0xFF000000 | NanoBody.abgr(b) : 0;
			}
			under();
			forSuit = suit;
			forGlow = glow;
			forMark = look.mark;
		}
		if (cloth == null || forSkin != skin || forShown == null || !Arrays.equals(forShown, shown) || forSlim != slim) {
			cloth = new int[n];
			for (int i = 0; skin != null && i < n; i++) {
				Part p = NanoRig.PARTS[at.part[i]];
				int f = at.face[i], a = (int) at.u[i], x = p.texU(f, true);
				if (!shown[p.id()]) {
					continue;
				}
				if (slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM) && f != NanoRig.R) {
					x = p.ou() + (f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4);
					a = f == NanoRig.L ? a : (int) (at.u[i] * .75);
				}
				int c = skin[(p.texV(f, true) + (int) at.v[i]) * 64 + x + a];
				cloth[i] = c >>> 24 > 25 ? 0xFF000000 | NanoBody.abgr(c) : 0;
			}
			forSkin = skin;
			forShown = shown.clone();
			forSlim = slim;
		}
		if (gold == null && m == 0) {
			gold = new float[n];
			for (int i = 0; i < n; i++) {
				gold[i] = (float) (.42 + .16 * NanoRig.hash(at.part[i], at.face[i] * 7, (int) at.u[i], (int) at.v[i])
						+ .75 * Math.pow(.5 + .5 * Math.sin(at.y[i] * .55 + at.noise[i] * 4 + at.x[i] * .3), 3)) * (at.onVein[i] ? .4f : 1f);
			}
		}
	}

	/** The half of the picture that does not change: the finished suit where the pieces that fly are cut from it, and the back of a hexagon. */
	private void under() {
		int[] to = new int[UNDER];
		int back = abgr(.02f, .05f, .07f), edge = abgr(look.hot[0] * .5f, look.hot[1] * .5f, look.hot[2] * .5f);
		for (int i = 0; i < at.cells; i++) {
			int c = suitOver[i] != 0 ? suitOver[i] : suitIn[i], in = at.in[i], over = at.over[i];
			boolean rim = look.mark == 19 && at.rim[i];
			to[in] = rim ? dim(c, .4f) : look.mark == 20 && gold(c) ? dim(c, .35f) : c;
			to[over] = back;
			if (rim) {
				to[in + LIGHT] = to[over + LIGHT] = edge;
			}
		}
		for (int y = 124; y < 132; y++) {
			Arrays.fill(to, y * EraMesh.WIDE + 236, y * EraMesh.WIDE + 244, -1);
		}
		IntBuffer b = BufferUtils.createIntBuffer(UNDER);
		b.put(to).flip();
		under = b;
	}

	private static int dim(int c, float k) {
		return 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
	}

	private static boolean gold(int abgr) {
		int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
		return r > 90 && g > r * .55 && b < r * .5;
	}

	/** When the red comes up on a part of the Extremis. */
	private static double redAt(int part) {
		return switch (part) {
			case NanoRig.BODY -> 1.72;
			case NanoRig.RARM, NanoRig.LARM -> 1.86;
			case NanoRig.HEAD -> 2.34;
			default -> 1.96;
		};
	}

	/** How far a part's lights are up: the eyes last, and with a flicker. */
	private double lamps(int part) {
		if (m == 2) {
			return NanoRig.sm((t * path.pace - path.end + .3) / .4);
		}
		if (part != HEAD) {
			double done = switch (m) {
				case 0 -> redAt(part) + .75;
				case 1 -> 1.5;
				case 3 -> 1.1;
				default -> .74;
			};
			return NanoRig.sm((t - done) / .15);
		}
		double k = t - EYES[m];
		return k < 0 ? 0 : k < .04 ? 1 : k < .07 && !down ? .2 : 1;
	}

	// ---------------------------------------------------------------- one cell

	private void light(int spot, float r, float g, float b) {
		if (r > .003f || g > .003f || b > .003f) {
			to[spot + LIGHT] = abgr(r, g, b);
		}
	}

	/** The wearer's own clothes, with the clip's light on them (the skin under them is the game's own). */
	private void own(int i, double e) {
		if (cloth[i] != 0) {
			to[at.over[i]] = cloth[i];
		}
		if (e > .003) {
			light(cloth[i] != 0 ? at.over[i] : at.in[i], (float) (look.hot[0] * e), (float) (look.hot[1] * e), (float) (look.hot[2] * e));
			if (cloth[i] == 0) { // light needs something to lie on: the picture is drawn only where it has a pixel
				to[at.in[i]] = bare(i);
			}
		}
	}

	/** The wearer's own skin at this cell. */
	private int bare(int i) {
		if (skin == null) {
			return 0;
		}
		Part p = NanoRig.PARTS[at.part[i]];
		int f = at.face[i], a = (int) at.u[i], x = p.texU(f, false);
		if (slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM) && f != NanoRig.R) {
			x = p.bu() + (f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4);
			a = f == NanoRig.L ? a : (int) (at.u[i] * .75);
		}
		return 0xFF000000 | NanoBody.abgr(skin[(p.texV(f, false) + (int) at.v[i]) * 64 + x + a]);
	}

	/** The finished suit at this cell, its lamps as far up as this part's are; {@code e}: light on top; {@code dim}: how dark it still is. */
	private void suit(int i, float er, float eg, float eb, float dim) {
		double on = lampAt(i);
		int in = at.in[i], over = at.over[i], a = suitIn[i], b = suitOver[i];
		if (m != 2 && reactor(i)) { // dark until the unit goes in: a corner of it can stick out from under the unit
			dim *= .3f + .7f * (float) on;
		}
		if (dim < .995f) {
			a = dim(a, dim);
			b = b == 0 ? 0 : dim(b, dim);
		}
		to[in] = a;
		if (b != 0) {
			to[over] = b;
		}
		boolean lit = er > .003f || eg > .003f || eb > .003f;
		if (b == 0 && (glowIn[i] != 0 || lit)) {
			glow(in, glowIn[i], on, er, eg, eb);
		} else if (b != 0 && (glowOver[i] != 0 || lit)) {
			glow(over, glowOver[i], on, er, eg, eb);
		}
	}

	/** Is this cell of the lamp painted where the unit sits? */
	private boolean reactor(int i) {
		return at.part[i] == BODY && at.face[i] == NanoRig.F && at.u[i] >= 1 && at.u[i] < 7 && at.v[i] >= 1 && at.v[i] < 5 && (suitOver[i] != 0 ? glowOver[i] : glowIn[i]) != 0;
	}

	private double lampAt(int i) {
		return m != 2 && reactor(i) ? NanoRig.sm((sunk() - .35) / .5) : lamp[at.part[i]];
	}

	/** 0..1: how far the unit has gone into the finished breastplate, in the last moments as the eyes light up. */
	private double sunk() {
		double from = EYES[m] - .1 * LONG[m] / 2;
		return built(BODY) ? NanoRig.sm((t - from) / (LONG[m] - .03 - from)) : 0;
	}

	private void glow(int spot, int g, double on, float er, float eg, float eb) {
		if (g != 0 && on > .003) {
			if (on > .995 && er <= .003f && eg <= .003f && eb <= .003f) {
				to[spot + LIGHT] = g;
				return;
			}
			float k = (float) on;
			er += lin(g) * k;
			eg += lin(g >> 8) * k;
			eb += lin(g >> 16) * k;
		}
		light(spot, er, eg, eb);
	}

	/** A colour mixed into the suit. */
	private static int mix(int c, float r, float g, float b, float k) {
		float j = 1 - k;
		return abgr(lin(c) * j + r * k, lin(c >> 8) * j + g * k, lin(c >> 16) * j + b * k);
	}

	// ---------------------------------------------------------------- the five

	/** Orange veins under the skin, a thin gold skin out of them, the red armour swelling out of the gold. */
	private void extremis() {
		float[] h = look.hot;
		for (int i = 0; i < at.cells; i++) {
			int part = at.part[i];
			if (!built(part)) {
				continue;
			}
			double vn = at.veinFar[i], vs = at.along[i], red = redAt(part) + .56 * (1 - vn) + .16 * at.noise[i] + (at.onVein[i] ? .05 : 0);
			if (t >= red) {
				double age = t - red;
				if (age > .7) {
					suit(i, 0, 0, 0, 1);
				} else {
					double hot = Math.exp(-age * 9) * .8;
					suit(i, (float) (h[0] * hot), (float) (h[1] * hot * .55), (float) (h[2] * hot * .4), (float) (1 - .6 * hot));
				}
				continue;
			}
			double tip = .08 + 1.12 * vs, wave = Math.sin(t * 9 - vs * 16);
			if (t >= when[i]) { // the gold skin: the veins still show through it
				double fresh = Math.exp(-(t - when[i]) * 11), near = NanoRig.cl(1 - (red - t) / .22);
				double seam = (at.onVein[i] ? .55 + .35 * wave : at.vein[i] < .3 ? .10 : 0) + near * near * .5;
				float g = gold[i];
				to[at.in[i]] = abgr(GOLD[0] * g, GOLD[1] * g * .78f, GOLD[2] * g * .5f);
				light(at.in[i], (float) (h[0] * (fresh * .7 + seam)), (float) (h[1] * (fresh * .42 + seam * .42)), (float) (h[2] * (fresh * .25 + seam * .2)));
				continue;
			}
			double k = NanoRig.sm((t - tip) / .10);
			own(i, 0);
			if (k <= 0 || !at.onVein[i] && at.vein[i] > 2.5f) {
				continue;
			}
			double beat = .62 + .38 * wave;
			int spot = cloth[i] != 0 ? at.over[i] : at.in[i];
			if (at.onVein[i]) {
				double q = (t - tip - .05) / .07, e = k * beat + Math.exp(-q * q) * 1.2;
				to[spot] = abgr(.5f, .16f, .04f);
				light(spot, (float) (h[0] * e), (float) (h[1] * e * .5), (float) (h[2] * e * .22));
			} else { // the light under the skin
				double e = .16 * k * beat * Math.exp(-at.vein[i] * 1.5);
				if (e > .006) {
					if (cloth[i] == 0) {
						to[spot] = bare(i);
					}
					light(spot, (float) (h[0] * e), (float) (h[1] * e * .4), (float) (h[2] * e * .15));
				}
			}
		}
	}

	private static final double BAND = .22;

	/** A dark wave of nanites out of the unit, the finished suit behind it. */
	private void bleedingEdge() {
		int tick = (int) Math.floor(t * 30);
		float[] h = look.hot;
		for (int i = 0; i < at.cells; i++) {
			if (!built(at.part[i])) {
				continue;
			}
			double a = t - when[i];
			if (a >= BAND) {
				double e = a > BAND + .35 ? 0 : Math.exp(-(a - BAND) * 16) * .55;
				suit(i, (float) (h[0] * e), (float) (h[1] * e), (float) (h[2] * e), (float) (1 - .5 * e));
				continue;
			}
			if (a < 0) {
				double q = (a + .12) / .12;
				if (q <= 0 || NanoRig.hash(i, tick / 2, 4, 4) >= q * q * .8) { // single ones run ahead
					own(i, 0);
					continue;
				}
			}
			double n = NanoRig.hash(i, 3, tick, 8);
			float g = (float) (.022 + .115 * n * n);
			to[at.in[i]] = abgr(g, g * 1.03f, g * 1.12f);
			if (n > .992) {
				light(at.in[i], h[0] * .6f, h[1] * .6f, h[2] * .6f);
			}
		}
	}

	/** The crest of the wave stands up from the body: loose pieces, only there. */
	private void crest() {
		if (far || t > 2.2) {
			return;
		}
		float[] h = look.hot;
		metal = .22f;
		shine = 16;
		for (int i = 0; i < at.cells; i++) {
			double n = at.rnd[i], a = t - when[i];
			if (n > .075 || a <= -.02 || a >= BAND || away[at.part[i]][at.face[i]] || !built(at.part[i])) {
				continue;
			}
			double tall = .10 + (.35 + 10 * n) * Math.sin(Math.PI * Math.pow(NanoRig.cl((a + .1) / (BAND + .1)), .8)) * (.55 + .9 * at.noise[i]), q = .24;
			float s = (float) (.05 + .16 * at.noise[i]);
			block(parts[at.part[i]], at.face[i], at.u[i] - q, at.v[i] - q, at.u[i] + q, at.v[i] + q, Math.max(.03, tall - .3), tall, tall, tall, tall, .04, true, LOOSE,
					s, s * 1.03f, s * 1.14f, n < .003 ? h[0] : 0, n < .003 ? h[1] : 0, n < .003 ? h[2] : 0);
		}
	}

	/** Where the four quarter pixels of a half pixel begin in {@link EraSurface}, by body part and face: they lie there column by column. */
	private int[] quarter;

	private void quarters() {
		if (quarter != null) {
			return;
		}
		int[][] first = new int[6][6];
		for (int i = at.cells - 1; i >= 0; i--) {
			first[at.part[i]][at.face[i]] = i;
		}
		quarter = new int[EndoFlow.N];
		for (NanoRig.Cell c : NanoRig.CELLS) {
			quarter[c.id] = first[c.part][c.f] + c.iu * 2 * NanoRig.PARTS[c.part].fh(c.f) * EraSurface.S + c.iv * 2;
		}
	}

	private void four(int spot, int colour) {
		to[spot] = to[spot + 1] = to[spot + EraMesh.WIDE] = to[spot + EraMesh.WIDE + 1] = colour;
	}

	/**
	 * The Mk XVIII, half pixel by half pixel: dark veins run under the skin to the hands and feet, black metal comes up where {@link EndoFlow}
	 * says, turns to flowing silver and sets into the suit; the outer layer follows. The head stays an open hood until the face shuts.
	 */
	private void endoSym() {
		quarters();
		double s = t * path.pace, late = Math.max(0, s - path.end - .25) * 4, shut = NanoRig.sm((s - path.hooded - .25) / .35);
		for (int i = 0; i < EndoFlow.N; i++) {
			NanoRig.Cell c = NanoRig.CELLS.get(i);
			if (!built(c.part)) {
				continue;
			}
			int q = quarter[i], in = at.in[q], over = at.over[q];
			double a = s - path.at[i];
			if (a <= 0) {
				if (virus && s > .1 && a > -1.1) { // the Extremis under the skin, driven on ahead of the metal
					double n = EraSurface.noise(c.u * .8 + c.part * 7 + 20, c.v * .45 + c.f * 5 + 20 + s * .7, s * .5 + 20), glow = NanoRig.sm((s - .1) / .3) * NanoRig.sm((a + 1.1) / .5) * NanoRig.cl(1 - Math.abs(2 * n - 1) * 5.5); // thin branches of it
					if (glow > .04 && s <= path.vein[i]) {
						int spot = cloth[q] != 0 ? over : in;
						four(spot, mix(cloth[q] != 0 ? cloth[q] : bare(q), .85f, .2f, .02f, (float) Math.min(.8, glow)));
						four(spot + LIGHT, abgr((float) (.6 * glow), (float) (.17 * glow), (float) (.01 * glow)));
						continue;
					}
				}
				if (s > path.vein[i]) {
					four(cloth[q] != 0 ? over : in, path.pulse(i, s));
				} else if (cloth[q] != 0) {
					four(over, cloth[q]);
				}
				continue;
			}
			a += late;
			double on = lamp[c.part] * NanoRig.sm((NanoRig.sm((a - .2) / .42) - .5) / .5);
			int own = glowIn[q] == 0 || on > .995 ? suitIn[q] : dim(suitIn[q], (float) (.4 + .6 * on));
			if (glowIn[q] != 0) {
				own = calm(own, on);
			}
			boolean head = c.part == HEAD, open = head && shut < 1 && EndoFlow.hood[i];
			if (open) {
				int h = EndoFlow.hoodPaint(c.f, c.u, c.v);
				float k = h >>> 24 != 0 ? .4f : 1f;
				int hr = (int) ((h >> 16 & 255) * k), hg = (int) ((h >> 8 & 255) * k), hb = (int) ((h & 255) * k);
				own = 0xFF000000 | EndoFlow.mix(hb, own >> 16 & 255, shut) << 16 | EndoFlow.mix(hg, own >> 8 & 255, shut) << 8 | EndoFlow.mix(hr, own & 255, shut);
			}
			four(in, EndoFlow.wet(i, a, own, s));
			boolean outer = suitOver[q] != 0 && a > .3 && (!head || shut > .97);
			if (outer) {
				int top = glowOver[q] == 0 || on > .995 ? suitOver[q] : dim(suitOver[q], (float) (.4 + .6 * on));
				four(over, EndoFlow.wet(i, a - .3, glowOver[q] == 0 ? top : calm(top, on), s));
			}
			int lit = outer ? glowOver[q] : open ? 0 : glowIn[q];
			if (lit != 0 && on > .01) {
				four((outer ? over : in) + LIGHT, calm(dim(lit, (float) on * .6f), 1));
			}
		}
	}

	/** A lamp in the blue the worn suit gives it ({@code EndoTint.CALM}). */
	private static int calm(int abgr, double on) {
		int tint = com.projecthero.mod.client.ironman.endosym.EndoTint.CALM;
		int r = (int) ((abgr & 255) * net.minecraft.util.Mth.lerp(on, 1, (tint >> 16 & 255) / 255.0)), g = (int) ((abgr >> 8 & 255) * net.minecraft.util.Mth.lerp(on, 1, (tint >> 8 & 255) / 255.0));
		return abgr & 0xFFFF0000 | g << 8 | r;
	}

	private final double[][] line = new double[13][3];

	/** The tendrils that whip off it as it spreads: the only part of this suit-up that is not painted. */
	private void whips() {
		if (far) {
			return;
		}
		double s = t * path.pace;
		metal = 0f;
		for (EndoFlow.Whip w : path.whips) {
			if (w == null || s <= w.from() || s >= w.till() + .4 || !built(w.part())) {
				continue;
			}
			double g = NanoRig.sm((s - w.from()) / .4) * (1 - NanoRig.sm((s - w.till()) / .4));
			if (g > .02) {
				strand(parts[w.part()], w, g, s, 10);
			}
		}
	}

	private void strand(Part p, EndoFlow.Whip w, double g, double s, int steps) {
		double[] a = EndoFlow.bend(w, g, s, steps, line);
		double wide = w.wide() * (.55 + .45 * g);
		for (int i = 0; i <= steps; i++) { // four sides, drawn as one tube
			double r = wide * (1 - .8 * i / steps);
			for (int n = 0; n < 4; n++) {
				double u = n == 0 ? r : n == 2 ? -r : 0, v = n == 1 ? r : n == 3 ? -r : 0;
				local(p, line[i][0] + a[0] * u + a[3] * v, line[i][1] + a[1] * u + a[4] * v, line[i][2] + a[2] * u + a[5] * v, (i & 1) * 4 + n);
			}
			if (i == 0) {
				continue;
			}
			float v = w.dark() ? .017f : .5f + .09f * (i % 3);
			int now = (i & 1) * 4, was = 4 - now;
			for (int n = 0; n < 4; n++) {
				int o = n + 1 & 3;
				quad(was + n, was + o, now + o, now + n, v * .92f, v * .98f, v * 1.06f, 0, 0, 0);
			}
		}
	}

	/** Behind the ripple the suit, its hexagons' edges still bright; before it the wearer. */
	private void modelPrime() {
		float[] h = look.hot;
		for (int i = 0; i < at.cells; i++) {
			if (!built(at.part[i])) {
				continue;
			}
			double k = (t - when[i]) / TURN;
			if (k >= 1) {
				double age = (k - 1) * TURN, e = age > .45 ? 0 : Math.exp(-age * 11), s = (at.rim[i] ? .5 : .02) * e;
				suit(i, (float) (h[0] * s), (float) (h[1] * s), (float) (h[2] * s), (float) (1 - (at.rim[i] ? .6 : 0) * e));
			} else if (k < .75) {
				own(i, 0);
			}
		}
	}

	/** The hexagons that turn over just now, each over the edge that lies across the ripple. */
	private void turning() {
		metal = .16f;
		shine = 18;
		for (EraSurface.Hex x : at.hexes) {
			double k = (t - x.when()) / TURN;
			int f = x.face();
			if (k <= 0 || k >= 1 || away[x.part()][f] || !built(x.part()) || x.part() == HEAD && f == NanoRig.D) {
				continue;
			}
			Part p = parts[x.part()];
			double th = Math.PI * (1 - (k < .5 ? 2 * k * k : 1 - 2 * (1 - k) * (1 - k))), cs = Math.cos(th), sn = Math.sin(th), size = .35 + .65 * NanoRig.sm(k / .35);
			double base = p.outer() + .02 + .30 * sn;
			int u0 = p.texU(f, cs < 0), v0 = p.texV(f, cs < 0) + 64; // its back is in the outer layer's place
			for (float[] r : x.rows()) {
				for (int c = 0; c < 4; c++) {
					double u = ((c == 1 || c == 2 ? r[2] : r[0]) - x.u()) * size, v = ((c >= 2 ? r[3] : r[1]) - x.v()) * size;
					double al = u * x.du() + v * x.dv(), ac = -u * x.dv() + v * x.du();
					point(p, f, x.u() + al * cs * x.du() - ac * x.dv(), x.v() + al * cs * x.dv() + ac * x.du(), Math.max(.06, base + al * sn * .62), c);
				}
				tu0 = (u0 + r[0]) / 128f;
				tu1 = (u0 + r[2]) / 128f;
				tv0 = (v0 + r[1]) / 128f;
				tv1 = (v0 + r[3]) / 128f;
				quad(0, 1, 2, 3, 1f, 1f, 1f, 0, 0, 0);
			}
		}
		untextured();
	}

	private static double lands(int plate) {
		return LAND + .035 * NanoRig.hash(plate, 5, 5, 5);
	}

	/** A pulse of gold over the wearer; then the plates are there, and last their gold lights up. */
	private void godkiller() {
		float[] h = look.hot;
		for (int i = 0; i < at.cells; i++) {
			if (!built(at.part[i])) {
				continue;
			}
			if (t < lands(at.plate[i])) {
				double a = t - when[i], q = (a - .015) / .02;
				own(i, Math.abs(q) > 3.5 && a < 0 ? 0 : Math.exp(-q * q) * .85 + (a > 0 ? .05 * Math.exp(-a * 8) : 0));
				continue;
			}
			int c = suitOver[i] != 0 ? suitOver[i] : suitIn[i];
			if (gold(c)) {
				double on = .52 + .22 * at.far[i] / .9, e = t < on || t > on + .4 ? 0 : 1.5 * Math.exp(-(t - on) * 13);
				suit(i, (float) (h[0] * e), (float) (h[1] * e), (float) (h[2] * e), t < on ? .35f : 1f);
			} else {
				suit(i, 0, 0, 0, 1);
			}
		}
	}

	/** The plates on their way in, each one piece. */
	private void flying() {
		if (t < LAND - .19 || t > LAND + .04) {
			return;
		}
		for (Plate pl : NanoRig.PLATES) {
			double land = lands(pl.id()), k = (t - land + .19) / .19;
			if (k <= 0 || k >= 1 || !built(pl.part())) {
				continue;
			}
			Part p = parts[pl.part()];
			int f = pl.f(), iu = (pl.u0() + pl.u1()) / 2, iv = (pl.v0() + pl.v1()) / 2;
			boolean ou = texel(suit, p, f, iu, iv, true) >>> 24 > 128;
			double hh = (ou ? p.outer() : .05) + 2.1 * (1 - k * k * k), size = .25 + .75 * NanoRig.sm(k / .55), mu = (pl.u0() + pl.u1()) / 2., mv = (pl.v0() + pl.v1()) / 2.;
			double a = mu + (pl.u0() - mu) * size, b = mu + (pl.u1() - mu) * size, c = mv + (pl.v0() - mv) * size, d = mv + (pl.v1() - mv) * size;
			int x = texel(suit, p, f, iu, iv, ou);
			float r = lin(x >> 16) * .5f, g = lin(x >> 8) * .5f, bl = lin(x) * .5f;
			metal = .1f;
			shine = 20;
			point(p, f, a, c, hh - .3, 0);
			point(p, f, b, c, hh - .3, 1);
			point(p, f, b, d, hh - .3, 2);
			point(p, f, a, d, hh - .3, 3);
			point(p, f, a, c, hh, 4);
			point(p, f, b, c, hh, 5);
			point(p, f, b, d, hh, 6);
			point(p, f, a, d, hh, 7);
			quad(0, 1, 5, 4, r, g, bl, 0, 0, 0);
			quad(1, 2, 6, 5, r, g, bl, 0, 0, 0);
			quad(2, 3, 7, 6, r, g, bl, 0, 0, 0);
			quad(3, 0, 4, 7, r, g, bl, 0, 0, 0);
			if (away[pl.part()][f]) {
				quad(0, 1, 2, 3, r * .3f, g * .3f, bl * .3f, 0, 0, 0); // its inside
			}
			tu0 = (p.texU(f, false) + pl.u0()) / 128f;
			tu1 = (p.texU(f, false) + pl.u1()) / 128f;
			tv0 = (p.texV(f, false) + pl.v0() + 64) / 128f;
			tv1 = (p.texV(f, false) + pl.v1() + 64) / 128f;
			quad(4, 5, 6, 7, 1f, 1f, 1f, 0, 0, 0);
			untextured();
		}
	}

	// ---------------------------------------------------------------- the two layers

	/** Whole faces of the body, or from inside small tiles: those too near the eye are left out one by one. */
	private void layers() {
		metal = 0f;
		for (Part p : parts) {
			if (!built(p.id())) {
				continue;
			}
			for (int f = 0; f < 6; f++) {
				if (away[p.id()][f]) {
					continue;
				}
				int w = p.fw(f), h = p.fh(f), step = near ? 2 : 99;
				for (int layer = 0; layer < 2; layer++) {
					double high = layer == 1 ? top[p.id()] : low[p.id()];
					int u0 = p.texU(f, layer == 1), v0 = p.texV(f, layer == 1);
					for (int j = 0; j < h; j += step) {
						for (int i = 0; i < w; i += step) {
							int a = Math.min(w, i + step), b = Math.min(h, j + step);
							point(p, f, i, j, high, 0);
							point(p, f, a, j, high, 1);
							point(p, f, a, b, high, 2);
							point(p, f, i, b, high, 3);
							tu0 = (u0 + i) / 128f;
							tu1 = (u0 + a) / 128f;
							tv0 = (v0 + j) / 128f;
							tv1 = (v0 + b) / 128f;
							quad(0, 1, 2, 3, 1f, 1f, 1f, 0, 0, 0);
						}
					}
				}
			}
		}
		untextured();
	}

	// ---------------------------------------------------------------- the chest unit

	/** It waits lit, opens, and as the breastplate comes it rides up on it and closes; at the very end it sinks in and the suit's own reactor lights up. */
	@Override
	void unit(double clear, boolean idle) {
		if (idle) {
			super.unit(clear, true);
			return;
		}
		if (m == 2) {
			return; // the living suit has none: it stays outside
		}
		double up = NanoRig.sm((t - RIDE[m]) / RIDES[m]), wake = m == 1 ? .26 : .02, k = NanoRig.sm((t - wake) / .12), q = (t - wake - .08) / .06;
		double open = k * (1 - up), lit = .82 + .18 * k + .6 * Math.exp(-q * q);
		if (!built(BODY)) { // too few nanites for a breastplate: the unit stays where it is
			open = k * (1 - NanoRig.sm((t - LONG[m] * .7) / .2));
			up = 0;
		}
		double high = REST + (WORN - REST) * up + clear;
		if (m == 0) {
			high += up * Math.max(0, top[BODY] - parts[BODY].outer()); // with the chest that swells under it
		} else if (m == 1 && !down) {
			q = (t - .24) / .03;
			high -= .10 * Math.exp(-q * q); // the tap
		}
		unit(high, open, lit, sunk());
	}
}
