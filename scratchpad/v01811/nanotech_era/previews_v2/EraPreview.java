import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;

/**
 * Five different nanotech suit-ups for the Mk XVI to XX, drawn without Minecraft on the small renderer of the Mk XII's preview (NanoFilm).
 * Only what the game can do cheaply is used:
 *   - pixels changing on the wearer's skin (4 to a skin pixel, 256 x 256) and on the suit's own texture; a pixel is there or not, or shines
 *   - the suit's own boxes, inflated a little more or less, a whole body part at a time
 *   - few loose pieces, only for a moment: XVII the crest of the wave, XIX the hexagons that turn just now, XX the 148 plates
 * Every clip is a function of time, so taking it off is the same backwards.
 *   java -cp out EraPreview still <tex dir> <skin> <16..20> <out.png> <t>...
 *   java -cp out EraPreview film  <tex dir> <skin> <16..20> <out.rgb|->       (plan prints the captions' times)
 *   java -cp out EraPreview side  <tex dir> <skin> <16..20> <out.rgb|->       one of the five side by side
 */
class EraPreview extends NanoFilm {
	static final int S = 4;
	static final int HEAD = NanoRig.HEAD, BODY = NanoRig.BODY, RARM = NanoRig.RARM, LARM = NanoRig.LARM, RLEG = NanoRig.RLEG;
	static final int R = NanoRig.R, F = NanoRig.F, L = NanoRig.L, B = NanoRig.B, T = NanoRig.T, D = NanoRig.D;
	static int mark; static double DUR; static float[] HOT, PLATE, DARK;
	static double sm(double x) { return NanoRig.sm(x); } static double cl(double x) { return NanoRig.cl(x); }

	// ================================================================ the surface
	static final class Px {
		int id, part, f, i, j; double u, v, n, d = 1e9, dn, vein = 1e9, vs; int from = -1; boolean isVein; double[] at; double when, noise;
		int hex; double hu, hv; boolean rim;
	}
	static final List<Px> PX = new ArrayList<>(); static final int[][][][] AT = new int[6][6][][]; static List<List<Integer>> NEAR = new ArrayList<>();
	static double REACH, VEIN_FAR, VEIN_LONG;
	/** Smooth noise over the body, 0..1. */
	static double noise(double x, double y, double z) {
		int a = (int) Math.floor(x), b = (int) Math.floor(y), c = (int) Math.floor(z); double fx = sm(x - a), fy = sm(y - b), fz = sm(z - c), r = 0;
		for (int k = 0; k < 8; k++) r += NanoRig.hash(a + (k & 1), b + (k >> 1 & 1), c + (k >> 2), 77) * ((k & 1) == 0 ? 1 - fx : fx) * ((k >> 1 & 1) == 0 ? 1 - fy : fy) * (k < 4 ? 1 - fz : fz); return r;
	}
	static void flood(List<Px> from, double[] cost, double[] out, int[] parent) {
		Arrays.fill(out, 1e9); if (parent != null) Arrays.fill(parent, -1); PriorityQueue<double[]> q = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0])); for (Px p : from) { out[p.id] = 0; q.add(new double[] { 0, p.id }); }
		while (!q.isEmpty()) { double[] e = q.poll(); int i = (int) e[1]; if (e[0] > out[i] + 1e-9) continue; for (int k : NEAR.get(i)) { double nd = e[0] + Math.max(.02, NanoRig.dist(PX.get(i).at, PX.get(k).at)) * (cost == null ? 1 : cost[k]); if (nd < out[k] - 1e-9) { out[k] = nd; if (parent != null) parent[k] = i; q.add(new double[] { nd, k }); } } }
	}
	static void surface() {
		for (NanoRig.Part p : NanoRig.PARTS) for (int f = 0; f < 6; f++) { int w = p.fw(f) * S, h = p.fh(f) * S; AT[p.id()][f] = new int[w][h]; for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
			Px c = new Px(); c.id = PX.size(); c.part = p.id(); c.f = f; c.i = i; c.j = j; c.u = (i + .5) / S; c.v = (j + .5) / S; c.n = NanoRig.hash(p.id() + 9, f, i, j); c.at = NanoRig.pos(p, f, c.u, c.v, 0); c.rim = i == 0 || j == 0 || i == w - 1 || j == h - 1; c.noise = noise(c.at[0] * .55 + 50, c.at[1] * .55 + 50, c.at[2] * .55 + 50); AT[p.id()][f][i][j] = c.id; PX.add(c); NEAR.add(new ArrayList<>()); } }
		for (Px c : PX) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int[][] g = AT[c.part][c.f]; if ((a != 0 || b != 0) && c.i + a >= 0 && c.j + b >= 0 && c.i + a < g.length && c.j + b < g[0].length) NEAR.get(c.id).add(g[c.i + a][c.j + b]); }
		List<Px> rim = PX.stream().filter(c -> c.rim).toList(); for (Px a : rim) for (Px b : rim) if (a.part == b.part && a.f != b.f && NanoRig.dist(a.at, b.at) < .3) NEAR.get(a.id).add(b.id);
		// from part to part: over the shoulders, up the neck, down the hips
		for (Px a : PX) { if (a.part != BODY || !(a.rim && a.at[1] > 22.6 || a.f == T || a.rim && a.at[1] < 12.2)) continue; for (Px b : PX) { if (b.part == BODY || NanoRig.dist(a.at, b.at) > .3) continue; boolean ok = b.part == HEAD ? a.f == T && b.f == D : b.part < RLEG ? a.at[1] > 22.6 && b.rim : b.rim && a.at[1] < 12.2; if (ok) { NEAR.get(a.id).add(b.id); NEAR.get(b.id).add(a.id); } } }
		double[] d = new double[PX.size()]; flood(PX.stream().filter(c -> c.part == BODY && c.f == F && Math.abs(c.u - 4) < .6 && Math.abs(c.v - 3.6) < .8).toList(), null, d, null);
		for (Px c : PX) { c.d = d[c.id]; if (c.d > 1e8) throw new IllegalStateException("not reached: " + c.part + " " + c.f); REACH = Math.max(REACH, c.d); } for (Px c : PX) c.dn = c.d / REACH;
	}
	/** Extremis: a tree of veins, no straight line in it: the cheapest ways through a rough landscape from the heart to scattered points. */
	static void veins() {
		int n = PX.size(); double[] cost = new double[n], d = new double[n]; int[] par = new int[n]; for (Px c : PX) { double a = noise(c.at[0] * 1.1 + 20, c.at[1] * 1.1 + 20, c.at[2] * 1.1 + 20); cost[c.id] = .25 + 5 * a * a + .5 * c.n; }
		flood(PX.stream().filter(c -> c.part == BODY && c.f == F && Math.abs(c.u - 4) < .4 && Math.abs(c.v - 3.6) < .4).toList(), cost, d, par);
		Random r = new Random(16); List<Px> ends = new ArrayList<>(); // spread over the body: no two ends close together
		for (int k = 0; k < 6000 && ends.size() < 150; k++) { Px c = PX.get(r.nextInt(n)); if (c.d < 3 || c.part == HEAD && c.f == D || c.part == BODY && c.f == D) continue; boolean ok = true; for (Px o : ends) if (o.part == c.part && NanoRig.dist(o.at, c.at) < 2.3) { ok = false; break; } if (ok) ends.add(c); }
		for (Px e : ends) { List<Px> way = new ArrayList<>(); for (int i = e.id; i >= 0; i = par[i]) way.add(PX.get(i)); double s = 0; for (int i = way.size() - 1; i >= 0; i--) { if (i < way.size() - 1) s += NanoRig.dist(way.get(i).at, way.get(i + 1).at); Px c = way.get(i); if (!c.isVein) { c.isVein = true; c.vs = s; } } }
		double[] near = new double[n]; int[] p2 = new int[n]; flood(PX.stream().filter(c -> c.isVein).toList(), null, near, p2);
		for (Px c : PX) if (c.isVein) VEIN_LONG = Math.max(VEIN_LONG, c.vs);
		double[] far = PX.stream().mapToDouble(c -> c.vs / VEIN_LONG).toArray(); for (Px c : PX) { c.vein = near[c.id]; int i = c.id; while (p2[i] >= 0) i = p2[i]; c.vs = far[i]; } double[] s = PX.stream().mapToDouble(c -> c.vein).sorted().toArray(); VEIN_FAR = s[(int) (s.length * .985)];
	}
	/** Model Prime: hexagons 2 px across on every face, each with the way the ripple crosses it. */
	record Hex(int id, int part, int f, double u, double v, double when, double du, double dv, List<Px> px) { }
	static final List<Hex> HEXES = new ArrayList<>();
	static void hexes() {
		double w = 2, h = w * Math.sqrt(3) / 2;
		for (NanoRig.Part p : NanoRig.PARTS) for (int f = 0; f < 6; f++) { Map<Long, List<Px>> m = new LinkedHashMap<>(); Map<Long, double[]> mid = new HashMap<>();
			for (int[] col : AT[p.id()][f]) for (int id : col) { Px c = PX.get(id); double b1 = 1e9, b2 = 1e9; long k = 0; double[] q = null; int r0 = (int) Math.floor(c.v / h); for (int r = r0 - 1; r <= r0 + 2; r++) for (int a = -p.fw(f) / 2 - 1; a <= p.fw(f) / 2 + 1; a++) { double x = a * w + ((r & 1) == 0 ? 0 : w / 2) + p.fw(f) / 2., y = r * h + .4, e = Math.hypot(c.u - x, c.v - y); if (e < b1) { b2 = b1; b1 = e; k = (r + 50) * 1000L + a + 50; q = new double[] { x, y }; } else b2 = Math.min(b2, e); }
				c.rim = b2 - b1 < .42; m.computeIfAbsent(k, z -> new ArrayList<>()).add(c); mid.put(k, q); }
			for (var e : m.entrySet()) { double[] q = mid.get(e.getKey()); double d = 0, gu = 0, gv = 0, mu = 0, mv = 0; int n = e.getValue().size(); for (Px c : e.getValue()) { d += c.d / n; mu += c.u / n; mv += c.v / n; } for (Px c : e.getValue()) { gu += (c.u - mu) * (c.d - d); gv += (c.v - mv) * (c.d - d); } double l = Math.hypot(gu, gv); if (l < 1e-6) { gu = 0; gv = 1; l = 1; }
				double dn = d / REACH, when = p.id() == HEAD ? headRound(e.getValue().get(0), q) : .08 + .84 * Math.pow(dn, .9); Hex x = new Hex(HEXES.size(), p.id(), f, q[0], q[1], when, gu / l, gv / l, e.getValue()); HEXES.add(x); for (Px c : e.getValue()) { c.hex = x.id; c.when = when; } } }
	}
	/** The hexagon helmet: up the neck and the back, over the top, and the face as a ring that closes on its middle. */
	static double headRound(Px c, double[] q) { return switch (c.f) { case D -> .42; case B -> .46 + .02 * (8 - q[1]); case R -> .56 + .025 * q[0]; case L -> .56 + .025 * (8 - q[0]); case T -> .62 + .022 * q[1]; default -> .84 + .2 * (1 - Math.min(1, Math.max(Math.abs(q[0] - 4), Math.abs(q[1] - 4)) / 4)); }; }
	static int[] PLATE_OF;

	static void times() {
		for (Px c : PX) { double w; NanoRig.Part p = NanoRig.PARTS[c.part]; switch (mark) {
			case 16 -> w = .85 + .60 * c.vs + .62 * Math.pow(Math.min(1, c.vein / VEIN_FAR), .8) + .10 * c.noise; // when the gold is there
			case 17 -> { if (c.part == HEAD) { double k = switch (c.f) { case D -> 0; case B -> .10 + .45 * (8 - c.v) / 8; case R, L -> .16 + .45 * (8 - c.v) / 8 + .02 * Math.abs(c.u - 4); case T -> .52 + .2 * c.v / 8; default -> .58 + .42 * (1 - Math.abs(c.u - 4) / 4); }; w = 1.52 + .52 * k; } else w = .34 + 1.12 * Math.pow(c.dn / .82, .9); w += .16 * (c.noise - .5); }
			case 18 -> { double x = c.at[0], z = c.at[2], run = noise(x * .9 + 40, 3, z * .9 + 40), thin = noise(x * 2.3 + 40, 9, z * 2.3 + 40), lead = .30 * run + .12 * thin; w = switch (c.part) {
				case HEAD -> c.f == T ? 1.22 + .16 * (1 - Math.max(Math.abs(c.u - 4), Math.abs(c.v - 4)) / 4) : c.f == D ? .66 : .72 + .50 * (8 - c.v) / 8 + .10 * (noise(x * .5 + 9, 1, z * .5 + 9) - .5);
				case BODY -> .12 + .74 * Math.min(1, c.d / 17) + .10 * (.5 - lead); case RARM, LARM -> c.f == T ? .42 : .50 + .74 * (c.f == D ? 12 : c.v) / 12 - lead * Math.min(1, c.v / 6); default -> .62 + .70 * (c.f == D ? 12 : c.f == T ? 0 : c.v) / 12 - lead * Math.min(1, c.v / 6); }; }
			case 19 -> w = c.when; default -> w = .02 + .30 * c.dn / .9; } c.when = w; }
	}

	// ================================================================ the clips
	double clock; boolean off; final double[] grow = new double[6];
	/** Extremis: when the red comes up on a part. */
	static double redAt(int part) { return switch (part) { case BODY -> 1.72; case RARM, LARM -> 1.86; case HEAD -> 2.34; default -> 1.96; }; }
	static final double[] DURS = { 3.5, 2.5, 2.0, 1.5, 1.0 }, EYES = { 3.18, 2.22, 1.72, 1.26, .86 }; // the eyes last
	static float mix(float a, float b, double k) { return (float) (a + (b - a) * k); }

	/** One small square of a layer, h px over the body. */
	void sq(Px c, double hh, float r, float g, float b, float er, float eg, float eb) { NanoRig.Part p = NanoRig.PARTS[c.part]; double q = .5 / S; quad(wp(p, c.f, c.u - q, c.v - q, hh), wp(p, c.f, c.u + q, c.v - q, hh), wp(p, c.f, c.u + q, c.v + q, hh), wp(p, c.f, c.u - q, c.v + q, hh), r, g, b, er, eg, eb); }
	void own(Px c, boolean outer, double li) {
		NanoRig.Part p = NanoRig.PARTS[c.part]; metal = 0; int b = px(skin, p.texU(c.f, outer) + (int) c.u, p.texV(c.f, outer) + (int) c.v); if (outer && (b >>> 24) < 128) return; float l = (float) li;
		sq(c, outer ? p.outer() : 0, lin(b >> 16 & 255), lin(b >> 8 & 255), lin(b & 255), HOT[0] * l, HOT[1] * l, HOT[2] * l);
	}
	static boolean gold(int c) { int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255; return r > 90 && g > r * .55 && b < r * .5; }
	/** The suit's own pixels here: kk = how far its boxes are inflated (1 = as worn); tint mixes a colour in, e = light on top; on = its lamps. */
	void suit(Px c, double kk, double lift, float tr, float tg, float tb, double tint, float er, float eg, float eb, double on, double dim) {
		NanoRig.Part p = NanoRig.PARTS[c.part]; for (int k = 0; k < 2; k++) { boolean ou = k == 1; int x = suitTex(p, c.f, c.u, c.v, ou); if (ou && (x >>> 24) < 128) return; float br = mark == 18 ? .78f : 1.2f, r = lin(x >> 16 & 255) * br + .004f, g = lin(x >> 8 & 255) * br + .004f, b = lin(x & 255) * br + .006f, R1 = er, G1 = eg, B1 = eb;
			int gl = px(glow, p.texU(c.f, ou) + (int) c.u, p.texV(c.f, ou) + (int) c.v); metal = .04f + (float) (.14 * tint); shine = 22;
			if ((gl >>> 24) >= 100) { float o = (float) on; R1 += r * o * .9f; G1 += g * o * .9f; B1 += b * o * .9f; r *= .35f; g *= .35f; b *= .35f; metal = 0; }
			if (mark == 20 && gold(x)) { double at = .52 + .22 * c.dn / .9, l = t < at ? .10 : 1, fl = t < at ? 0 : 1.5 * Math.exp(-(t - at) * 13); r *= l; g *= l; b *= l; R1 += HOT[0] * fl; G1 += HOT[1] * fl; B1 += HOT[2] * fl; }
			float D1 = (float) dim; r = mix(r * D1, tr, tint); g = mix(g * D1, tg, tint); b = mix(b * D1, tb, tint); sq(c, (ou ? p.outer() : .05) * kk + lift, r, g, b, R1, G1, B1); }
	}
	double lamps(int part, double done) { double e = EYES[mark - 16]; if (part != HEAD) return sm((t - done) / .15); double k = t - e; return k < 0 ? 0 : k < .04 ? 1 : k < .07 && !off ? .2 : 1 + (off ? 0 : .7 * Math.exp(-(k - .07) * 12)); }

	void extremis() {
		for (int i = 0; i < 6; i++) { double k = cl((t - redAt(i)) / .82); grow[i] = .2 + .8 * sm(k) + .7 * Math.sin(Math.PI * k) * k; } // swells past its size, then sits
		for (Px c : PX) {
			double vn = Math.min(1, c.vein / VEIN_FAR), tip = .08 + 1.12 * c.vs, li = c.vein < .8 ? 1 : 0, red = redAt(c.part) + .56 * (1 - vn) + .16 * c.noise; if (c.isVein) red += .05;
			if (t >= red) { double hot = Math.exp(-(t - red) * 9) * .8; suit(c, grow[c.part], 0, 0, 0, 0, 0, (float) (HOT[0] * hot), (float) (HOT[1] * hot * .55), (float) (HOT[2] * hot * .4), lamps(c.part, redAt(c.part) + .75), 1 - .6 * Math.min(1, hot)); continue; }
			if (t >= c.when) { // the gold skin: thin, close to the body, the veins still showing through it
				double new_ = Math.exp(-(t - c.when) * 11), br = .42 + .16 * NanoRig.hash(c.part, c.f * 7, (int) c.u, (int) c.v) + .75 * Math.pow(.5 + .5 * Math.sin(c.at[1] * .55 + c.noise * 4 + c.at[0] * .3), 3), seam = c.isVein ? .55 + .35 * Math.sin(t * 9 - c.vs * 16) : c.vein < .3 ? .10 : 0, near = cl(1 - (red - t) / .22); seam += near * near * .5; metal = .16f; shine = 14;
				float g = (float) (br * (c.isVein ? .4 : 1)); sq(c, .04, PLATE[0] * g, PLATE[1] * g * .78f, PLATE[2] * g * .5f, (float) (HOT[0] * (new_ * .7 + seam)), (float) (HOT[1] * (new_ * .42 + seam * .42)), (float) (HOT[2] * (new_ * .25 + seam * .2))); continue; }
			double k = sm((t - tip) / .10), beat = .62 + .38 * Math.sin(t * 9 - c.vs * 16), tipHot = Math.exp(-sq((t - tip - .05) / .07)); // the light under the skin
			if (c.isVein && k > 0) { double e = k * beat + tipHot * 1.2; metal = 0; NanoRig.Part vp = NanoRig.PARTS[c.part]; boolean cloth = (px(skin, vp.texU(c.f, true) + (int) c.u, vp.texV(c.f, true) + (int) c.v) >>> 24) > 128; sq(c, cloth ? vp.outer() + .01 : .02, .5f, .16f, .04f, (float) (HOT[0] * e), (float) (HOT[1] * e * .5), (float) (HOT[2] * e * .22)); }
			own(c, false, 0); if (k > 0 && !c.isVein) { double e = .16 * k * beat * Math.exp(-c.vein * 1.5); int b = px(skin, NanoRig.PARTS[c.part].texU(c.f, false) + (int) c.u, NanoRig.PARTS[c.part].texV(c.f, false) + (int) c.v); metal = 0; sq(c, .01, lin(b >> 16 & 255), lin(b >> 8 & 255), lin(b & 255), (float) (HOT[0] * e), (float) (HOT[1] * e * .4), (float) (HOT[2] * e * .15)); }
			own(c, true, k > 0 && !c.isVein ? .12 * k * beat * Math.exp(-c.vein * 1.5) : 0);
		}
	}

	void bleedingEdge() {
		int tick = (int) Math.floor(t * 30);
		for (Px c : PX) {
			double a = t - c.when, band = .22; boolean early = a > -.12 && a < 0 && NanoRig.hash(c.id, tick / 2, 4, 4) < Math.pow((a + .12) / .12, 2) * .8;
			if (a >= band) { double e = Math.exp(-(a - band) * 16) * .55; suit(c, 1, 0, 0, 0, 0, 0, (float) (HOT[0] * e), (float) (HOT[1] * e), (float) (HOT[2] * e), lamps(c.part, 1.5), 1 - .5 * e); continue; }
			if (a < 0 && !early) { own(c, false, 0); own(c, true, 0); continue; }
			double k = cl(a / band), n = NanoRig.hash(c.id, 3, tick, 8); float g = (float) (.018 + .085 * n * n); metal = .22f; shine = 16; NanoRig.Part p = NanoRig.PARTS[c.part];
			sq(c, .06, g, g * 1.03f, g * 1.12f, 0, 0, 0); // the crest stands up from the body: loose pieces, only here
			if (c.n < .17) { double hh = .08 + (.35 + .75 * c.n / .17) * Math.sin(Math.PI * Math.pow(cl((a + .1) / (band + .1)), .8)) * (.55 + .9 * c.noise), q = .85 / S; float s = g * 1.5f + .01f, spark = n > .965 ? .9f : 0; block(p, c.f, c.u - q, c.v - q, c.u + q, c.v + q, h4(Math.max(.03, hh - .22)), h4(hh), .03, s, s * 1.03f, s * 1.14f, HOT[0] * spark, HOT[1] * spark, HOT[2] * spark); }
		}
	}

	/** Running metal: light and dark bands that flow down the body, like a mirror that is not still. */
	float chrome(Px c) { double x = c.at[0], y = c.at[1], z = c.at[2], w = y * .19 + x * .05 + noise(x * .20 + 30, y * .13 + 30 + t * 1.5, z * .20 + 30) * 1.7 + t * .8, q = w - Math.floor(w); // one reflection: a dark horizon, brighter and brighter, a hard gleam, and round again
		double v = q < .55 ? .07 + .22 * sm(q / .55) : q < .78 ? .29 + .55 * sm((q - .55) / .23) : q < .84 ? .84 : .84 - .77 * sm((q - .84) / .16); return (float) (v * .9); }
	void endoSym() {
		for (Px c : PX) {
			double a = t - c.when; if (a < 0) { own(c, false, 0); own(c, true, 0); continue; }
			double hard = cl((a - .24) / .30), k = sm(hard), edge = Math.exp(-a * 22), m = chrome(c); float g = (float) Math.min(1.1, m + edge * .22), h = (float) (.10 + .10 * edge);
			if (hard <= 0) { metal = .12f; shine = 10; sq(c, h, g * .93f, g * .98f, g * 1.06f, 0, 0, 0); continue; }
			suit(c, .4 + .6 * k, (1 - k) * .08, g * .93f, g * .98f, g * 1.06f, 1 - k, 0, 0, 0, lamps(c.part, 1.45), 1);
		}
	}

	static final double TURN = .24;
	void modelPrime() {
		for (Hex x : HEXES) {
			double k = (t - x.when) / TURN; NanoRig.Part p = NanoRig.PARTS[x.part]; if (k >= 1) { double e = Math.exp(-(k - 1) * TURN * 11); for (Px c : x.px) { double s = (c.rim ? .5 : .02) * e; suit(c, 1, 0, 0, 0, 0, 0, (float) (HOT[0] * s), (float) (HOT[1] * s), (float) (HOT[2] * s), lamps(c.part, x.when + TURN), 1 - (c.rim ? .85 : 0) * e); } continue; }
			for (Px c : x.px) { own(c, false, 0); if (k < .75) own(c, true, 0); } if (k <= 0 || x.part == HEAD && x.f == D) continue;
			double th = Math.PI * (1 - (k < .5 ? 2 * k * k : 1 - 2 * (1 - k) * (1 - k))), cs = Math.cos(th), sn = Math.sin(th), size = .35 + .65 * sm(k / .35), q = .5 / S * 1.02; boolean back = cs < 0; // turns over the edge that lies across the ripple
			for (Px c : x.px) { double[][] w = new double[4][]; for (int i = 0; i < 4; i++) { double u = ((i == 1 || i == 2 ? c.u + q : c.u - q) - x.u) * size, v = ((i >= 2 ? c.v + q : c.v - q) - x.v) * size, al = u * x.du + v * x.dv, ac = -u * x.dv + v * x.du; double base = (suitTex(p, c.f, c.u, c.v, true) >>> 24) > 128 ? p.outer() : .06; w[i] = wp(p, x.f, x.u + al * cs * x.du - ac * x.dv, x.v + al * cs * x.dv + ac * x.du, base + .10 + .30 * sn + al * sn * .62); }
				double e = c.rim ? .5 : back ? .05 : 0; float r, g, b; if (back) { r = .02f; g = .05f; b = .07f; metal = .3f; } else { boolean ou = (suitTex(p, c.f, c.u, c.v, true) >>> 24) > 128; int s = suitTex(p, c.f, c.u, c.v, ou); r = lin(s >> 16 & 255) * 1.25f; g = lin(s >> 8 & 255) * 1.25f; b = lin(s & 255) * 1.25f; metal = .16f; if (c.rim) { r *= .15f; g *= .15f; b *= .15f; } } shine = 18; quad(w[0], w[1], w[2], w[3], r, g, b, (float) (HOT[0] * e), (float) (HOT[1] * e), (float) (HOT[2] * e)); }
		}
	}

	void godkiller() {
		double land = .46;
		for (Px c : PX) {
			double lt = land + .035 * NanoRig.hash(PLATE_OF[c.id], 5, 5, 5);
			if (t >= lt) { double e = Math.exp(-(t - lt) * 22) * .02; suit(c, 1, 0, 0, 0, 0, 0, (float) (HOT[0] * e), (float) (HOT[1] * e), (float) (HOT[2] * e), lamps(c.part, .74), 1); continue; }
			double a = t - c.when, ring = Math.exp(-sq((a - .015) / .02)) * .85, after = a > 0 ? .05 * Math.exp(-a * 8) : 0; own(c, false, ring + after); own(c, true, ring + after); // the pulse
		}
		for (NanoRig.Plate pl : NanoRig.PLATES) { double lt = land + .035 * NanoRig.hash(pl.id(), 5, 5, 5), st = lt - .19, k = (t - st) / (lt - st); if (k <= 0 || k >= 1) continue; NanoRig.Part p = NanoRig.PARTS[pl.part()]; double far = 2.1 * (1 - k * k * k), size = .25 + .75 * sm(k / .55), mu = (pl.u0() + pl.u1()) / 2., mv = (pl.v0() + pl.v1()) / 2.; metal = .2f; shine = 20;
			for (int i = pl.u0(); i < pl.u1(); i++) for (int j = pl.v0(); j < pl.v1(); j++) { boolean ou = (suitTex(p, pl.f(), i, j, true) >>> 24) > 128; int s = suitTex(p, pl.f(), i, j, ou); float g = gold(s) ? .1f : 1.25f, e = 0; double hh = (ou ? p.outer() : .05) + far, U0 = mu + (i - mu) * size, U1 = mu + (i + 1 - mu) * size, V0 = mv + (j - mv) * size, V1 = mv + (j + 1 - mv) * size; block(p, pl.f(), U0, V0, U1, V1, h4(hh - .3), h4(hh), 0, lin(s >> 16 & 255) * g + .004f, lin(s >> 8 & 255) * g + .004f, lin(s & 255) * g + .005f, HOT[0] * e, HOT[1] * e, HOT[2] * e); } }
	}

	// ---------------------------------------------------------------- the chest unit, in the suit's colours
	/** The unit as the films and comics have it (NanoUnits). It waits lit, opens, and as the breastplate grows it rides up on it and closes: it is the suit's reactor. */
	void chestUnit() {
		double[] in = switch (mark) { case 16 -> new double[] { 1.75, .45 }; case 17 -> new double[] { .42, .22 }; case 18 -> new double[] { .22, .3 }; case 19 -> new double[] { .14, .2 }; default -> new double[] { .40, .10 }; };
		double up = sm((t - in[0]) / in[1]), wake = mark == 17 ? .26 : .02, k = sm((t - wake) / .12);
		unit2(mark, .24 + .38 * up - (mark == 17 && !off ? .1 * Math.exp(-sq((t - .24) / .03)) : 0), k * (1 - up), .82 + .18 * k + .6 * Math.exp(-sq((t - wake - .08) / .06)), 0);
	}
	void unit2(int m, double clear, double open, double lit, double sink) { NanoUnits.draw((p, lo, hi, bev, c, e) -> { metal = e == null ? .30f : .04f; shine = 26; float a = e == null ? 0 : 1; if (e == null) e = c; slab(p, lo, hi, bev, a > 0 ? .1f : c[0], a > 0 ? .1f : c[1], a > 0 ? .1f : c[2], a * e[0], a * e[1], a * e[2]); }, m, 20.4, clear, open, lit, sink, HOT); }
	/** Version 1, only for the comparison sheet. */
	void chestUnitOld() {
		double[] in = switch (mark) { case 16 -> new double[] { 1.75, .45 }; case 17 -> new double[] { .42, .22 }; case 18 -> new double[] { .22, .3 }; case 19 -> new double[] { .14, .2 }; default -> new double[] { .40, .10 }; };
		double sink = sm((t - in[0]) / in[1]); if (sink >= 1) return; double wake = mark == 17 ? .26 : .02, open = sm((t - wake) / .12) * (mark == 17 ? 1 : .5), lit = .12 + .88 * sm((t - wake) / .1) + .8 * Math.exp(-sq((t - wake - .08) / .06)), y = 20.4, dn = sink * 1.35, bs = .22 - dn * .35; float l = (float) lit, a = HOT[0], b = HOT[1], c = HOT[2]; metal = .30f; shine = 26; if (off && t < .02) { l = .12f; }
		if (mark == 17 && !off) bs -= .1 * Math.exp(-sq((t - .24) / .03));
		if (open > .02) slab(oct(0, y, 1.62, 2.42, .85), bs, bs + .16 - dn * .2, .02, .1f * a, .1f * b, .1f * c, (float) (.8 * open) * a, (float) (.8 * open) * b, (float) (.8 * open) * c);
		float[] P = { PLATE[0] * .5f, PLATE[1] * .5f, PLATE[2] * .5f }, K = { DARK[0] * .7f, DARK[1] * .7f, DARK[2] * .7f };
		for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) { double o = .34 * open; slab(new double[][] { { sx * (.55 + o), y + sy * (2.62 + o) }, { sx * (1.12 + o), y + sy * (2.62 + o) }, { sx * (1.86 + o), y + sy * (1.80 + o) }, { sx * (1.86 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (1.35 + o) }, { sx * (.55 + o), y + sy * (2.05 + o) } }, bs + .12 * open, bs + .42 + .16 * open - dn * .6, .10, P[0], P[1], P[2], 0, 0, 0); }
		slab(oct(0, y, 1.38, 2.18, .72), bs, bs + .62 - dn * .8, .14, K[0], K[1], K[2], 0, 0, 0);
		slab(new double[][] { { -.55, y + 2.0 }, { .55, y + 2.0 }, { .98, y + 1.55 }, { .98, y - .9 }, { .5, y - 1.98 }, { -.5, y - 1.98 }, { -.98, y - .9 }, { -.98, y + 1.55 } }, bs + .5 - dn * .6, bs + .82 - dn, .10, K[0] * 1.8f, K[1] * 1.8f, K[2] * 1.8f, 0, 0, 0);
		metal = .04f; slab(oct(0, y + .55, .60, .60, .25), bs + .8 - dn, bs + 1.03 - dn * 1.12, .06, .1f * a, .1f * b, .1f * c, a * l, b * l, c * l);
		slab(new double[][] { { -.34, y - 1.02 }, { .34, y - 1.02 }, { .22, y - 1.52 }, { -.22, y - 1.52 } }, bs + .7 - dn * .9, bs + .93 - dn * 1.05, .05, .1f * a, .1f * b, .1f * c, a * l, b * l, c * l);
	}

	void stand() {
		double u = t / DUR, breath = Math.sin(clock * 1.9) * .012, mid = Math.pow(Math.sin(Math.PI * cl(u)), .7), open, chin, tap = 0, turnIn = 0;
		switch (mark) { case 16 -> { open = 1.0 * mid; chin = .26 * bump(t, .1, .5, 1.5, 2.1) - .22 * bump(t, 1.9, 2.5, 2.9, 3.4); } case 17 -> { open = .75 * mid; chin = .10 * bump(t, .02, .2, .4, .7); if (!off) tap = bump(t, .0, .24, .34, .72); } case 18 -> { open = .85 * mid; chin = -.14 * mid; } case 19 -> { open = .4 * mid; chin = 0; } default -> { open = .55 * mid; chin = -.08 * mid; } }
		double ox = .10 + .30 * open, oz = -.03 - .16 * open; double[] to = { -.74, -.17, -.65 };
		M[RARM] = turn(new double[] { ox + (to[0] - ox) * tap, -1 + (to[1] + 1) * tap, oz + breath + (to[2] - oz) * tap - Math.sin(Math.PI * tap) * .35 }, 0); for (int i = 0; i < 3; i++) M[RARM][9 + i] = -3.1 * tap * to[i];
		M[LARM] = turn(new double[] { -ox, -1, oz - breath }, 0); M[RLEG] = turn(new double[] { .055, -1, .03 }, 0); M[NanoRig.LLEG] = turn(new double[] { -.055, -1, -.05 }, 0); M[HEAD] = euler(-chin + breath * .5, 0); M[BODY] = euler(0, 0);
	}

	/** For stills (UnitSheet): begin, draw something, end. */
	void begin(double time, double[] cam) { t = time; off = false; clock = 0; Arrays.fill(z, 0); Arrays.fill(col, 0); Arrays.fill(emi, 0); stand(); camera(new double[] { cam[0], cam[1], cam[2] }, cam[3], cam[4], cam[5], cam[6]); shadows(); }
	byte[] end() { down = true; byte[] b = finish(); down = false; return b; }
	byte[] draw(double time, boolean away, double clk, double[] cam) {
		t = time; off = away; clock = clk; Arrays.fill(z, 0); Arrays.fill(col, 0); Arrays.fill(emi, 0); stand(); camera(new double[] { cam[0], cam[1], cam[2] }, cam[3], cam[4], cam[5], cam[6]); shadows();
		switch (mark) { case 16 -> extremis(); case 17 -> bleedingEdge(); case 18 -> endoSym(); case 19 -> modelPrime(); default -> godkiller(); } chestUnit(); down = true; return finish(); // "down": without the Mk XII's cloak at the end
	}

	// ================================================================ the shots
	/** How long (s), from which moment of the clip to which, off?, caption. */
	record Shot(double len, double a, double b, boolean off, String text) { }
	static List<Shot> shots(boolean side) {
		List<Shot> s = new ArrayList<>(); double E = DUR + .5;
		if (side) for (int k = 0; k < 2; k++) { s.add(new Shot(.4, 0, 0, false, "")); s.add(new Shot(DUR, 0, DUR, false, "")); s.add(new Shot(3.9 - DUR, DUR, DUR + 3.9 - DUR, false, "")); s.add(new Shot(DUR, DUR, 0, true, "")); s.add(new Shot(3.9 - DUR, 0, 0, true, "")); }
		else { double slow = new double[] { 1.6, 2, 2.5, 3, 4 }[mark - 16]; String on = "Suit-up, real speed (" + DUR + " s)", of = "Suit-down, real speed"; s.add(new Shot(.4, 0, 0, false, on)); s.add(new Shot(DUR, 0, DUR, false, on)); s.add(new Shot(.6, DUR, DUR + .6, false, on)); s.add(new Shot(DUR, DUR, 0, true, of)); s.add(new Shot(.5, 0, 0, true, of));
			String sl = "Suit-up, slow motion (" + slow + "x slower)"; s.add(new Shot(DUR * slow, 0, DUR, false, sl)); s.add(new Shot(.6, DUR, DUR + .6, false, sl)); if (mark >= 18) { s.add(new Shot(DUR * slow, DUR, 0, true, "Suit-down, slow motion")); s.add(new Shot(.4, 0, 0, true, "Suit-down, slow motion")); } }
		return s;
	}
	static double[] view(boolean side) { double d = Math.toRadians(1); return new double[] { 0, 16.3, 0, 30 * d, 8 * d, side ? 78 : 70, 30 * d }; }

	static int[][] LOOKS = { { 0xC9A24A, 0x3A3436, 0xFFB050 }, { 0x9F1B13, 0x4A4A52, 0x89CFFF }, { 0xC4D2E0, 0x343A44, 0xE8FBFF }, { 0xE0AC50, 0x7A1430, 0x35E8FF }, { 0xDC1F23, 0x333439, 0xFAD058 } };
	static void look(int m) { float[][] cs = new float[3][3]; for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) cs[i][k] = lin(LOOKS[m - 16][i] >> (16 - 8 * k) & 255); PLATE = cs[0]; DARK = cs[1]; HOT = cs[2]; }

	public static void main(String[] a) throws Exception {
		mark = Integer.parseInt(a[3]); DUR = DURS[mark - 16]; boolean side = a[0].equals("side");
		if (a[0].equals("plan")) { double at = 0; String last = ""; for (Shot s : shots(false)) { if (!s.text.equals(last)) System.out.println(at + "|" + s.text); last = s.text; at += s.len; } System.out.println(at + "|"); return; }
		suit = ImageIO.read(new File(a[1], "mark_" + mark + ".png")); glow = ImageIO.read(new File(a[1], "mark_" + mark + "_glowmask.png")); skin = ImageIO.read(new File(a[2]));
		look(mark);
		surface(); if (mark == 16) veins(); if (mark == 19) hexes(); times(); PLATE_OF = new int[PX.size()]; for (NanoRig.Plate p : NanoRig.PLATES) for (int i = p.u0() * S; i < p.u1() * S; i++) for (int j = p.v0() * S; j < p.v1() * S; j++) PLATE_OF[AT[p.part()][p.f()][i][j]] = p.id();
		System.err.println("mark " + mark + ": last pixel at " + PX.stream().mapToDouble(c -> c.when).max().getAsDouble() + " of " + DUR + ", " + HEXES.size() + " hexagons, veins " + PX.stream().filter(c -> c.isVein).count() + " far " + VEIN_FAR);
		int th = Integer.getInteger("threads", 6); ExecutorService ex = Executors.newFixedThreadPool(th); ThreadLocal<EraPreview> f = ThreadLocal.withInitial(EraPreview::new); double[] cam = view(side);
		if (a[0].equals("still")) { int n = a.length - 5, cw = Integer.getInteger("crop", 400), iw = W - 2 * cw, cols = Math.min(n, 6), rows = (n + cols - 1) / cols; BufferedImage o = new BufferedImage(iw * cols, H * rows, 1); List<Future<?>> all = new ArrayList<>(); for (int i = 0; i < n; i++) { int I = i; all.add(ex.submit(() -> { double q = Double.parseDouble(a[5 + I]); byte[] b = f.get().draw(Math.abs(q), q < 0, 0, cam); synchronized (o) { for (int y = 0; y < H; y++) for (int x = 0; x < iw; x++) { int p = (y * W + x + cw) * 3; o.setRGB(I % cols * iw + x, I / cols * H + y, (b[p] & 255) << 16 | (b[p + 1] & 255) << 8 | b[p + 2] & 255); } } })); } for (Future<?> q : all) q.get(); ex.shutdown(); ImageIO.write(o, "png", new File(a[4])); return; }
		List<double[]> fr = new ArrayList<>(); double carry = 0, at = 0; for (Shot s : shots(side)) { at += s.len; while (fr.size() / 60. < at - 1e-9) { double k = 1 - (at - fr.size() / 60.) / s.len; fr.add(new double[] { s.a + (s.b - s.a) * k, s.off ? 1 : 0 }); } }
		ArrayDeque<Future<byte[]>> q = new ArrayDeque<>(); try (OutputStream o = new BufferedOutputStream(a[4].equals("-") ? System.out : new FileOutputStream(a[4]), 1 << 22)) { for (int i = 0; i < fr.size() || !q.isEmpty();) { while (i < fr.size() && q.size() < th * 2) { double[] s = fr.get(i); double clk = i++ / 60.; q.add(ex.submit(() -> f.get().draw(s[0], s[1] > 0, clk, cam))); } o.write(q.poll().get()); } } ex.shutdown();
	}
}
