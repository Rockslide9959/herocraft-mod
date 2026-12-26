package com.projecthero.mod.client.ironman.nano;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * v0.18.11 Mk XII nanotech: the under-armour between the skeleton and the plates, an engineered undersuit. A dark hex mesh is drawn tight
 * to the body (waist, elbows, wrists, knees and ankles pulled in), ribbed bands sit on every joint, and hard gunmetal panels slide out
 * along the strands and lock on top of it, with joint actuators, connectors and a few dim red lights. The suit's plates press the panels
 * down as they close over them. Data and geometry only: whoever draws it is the {@link Sink}. The preview and the game share this file.
 */
final class NanoUndersuit {
	/** Takes flat pieces as four points (u, v, height in px) on one face of a body part; colours are linear, e = the piece's own light. */
	interface Sink {
		boolean away(int part, int face);

		void quad(int part, int face, double u0, double v0, double h0, double u1, double v1, double h1, double u2, double v2, double h2, double u3, double v3,
				double h3, float r, float g, float b, float er, float metal);

		/** How far the wearer's own clothes stand off the body at this spot: 0 on bare skin. */
		double cloth(int part, int face, double u, double v);
	}

	private static final float SEAM = .006f, MESH = .020f, RIB = .040f, MID = .046f, LIGHT = .100f;
	/** The panels lie close to the body, so the outline stays a player's. */
	private static final double LOW = .58;
	private static final int PANEL = 0, RIBS = 1, JOINT = 2, LAMP = 3;

	/** One thing on the suit. t0: when it comes in; press0..press1: when the plates over it start and are home; b0, b1, back: the same, going. */
	private static final class Piece {
		int kind, part, f;
		double[] u, v;
		double h, cu, cv, du, dv, t0, press, gone, bare, back;
		float tone;
		/** Its outline drawn in a little, made once per width; flat: how far the mesh under it stands off at most (a hard panel does not bend). */
		final double[][][] in = new double[3][][];
		double flat;
	}

	private static final List<Piece> PIECES = new ArrayList<>();
	/** The plates' first touch and last, per scale of the mesh; set for every eye opening: no mesh there. */
	private static final BitSet EYES = new BitSet();

	private NanoUndersuit() {
	}

	// ================================================================ the shape

	private static double dip(double v, double at, double wide) {
		double k = 1 - Math.min(1, Math.abs(v - at) / wide);
		return k * k * (3 - 2 * k);
	}

	/** How far the finished mesh stands off the body: under 0 it is drawn in, and gives the box a waist and joints. */
	static double fit(int part, int f, double v) {
		if (part == NanoRig.HEAD) {
			return f == NanoRig.F ? .03 : f >= NanoRig.T ? .05 : .05 - .30 * dip(v, 8, 2.2);
		}
		if (f >= NanoRig.T) {
			return .05;
		}
		if (part == NanoRig.BODY) {
			return .06 - .55 * dip(v, 8.0, 3.4);
		}
		if (part <= NanoRig.LARM) {
			return .06 - .42 * dip(v, 5.5, 1.7) - .34 * dip(v, 9.5, 1.0);
		}
		return .06 - .38 * dip(v, 5.6, 1.7) - .34 * dip(v, 9.5, 1.0);
	}

	/** 0: loose, over the wearer's clothes; 1: drawn tight. */
	private static double tight(NanoRig.Cell c, double t, boolean down) {
		return down ? 1 - NanoRig.sm((t - NanoRig.retreat(c) + .16) / .16) : NanoRig.sm((t - c.tUnder - .14) / .2);
	}

	/** 0..1: how much of this scale of the mesh has grown. */
	static double grown(NanoRig.Cell c, double t, boolean down) {
		return down ? 1 - NanoRig.sm((t - NanoRig.retreat(c)) / .13) : NanoRig.cl((t - c.tUnder) / .17);
	}

	/** The height of the plate's underside over this scale, once its growing edge has passed; or -1. */
	static double plateTop(NanoRig.Cell c, double t, boolean down) {
		if (down) {
			return t < NanoRig.breakTime(c) ? .05 : -1;
		}
		NanoRig.Plate p = NanoRig.PLATES.get(c.plate);
		return NanoRig.grown(p, t) >= c.along + .24 ? .05 + NanoRig.lift(p, t, c.along) : -1;
	}

	// ================================================================ the skeleton

	/**
	 * The skeleton: thin lines lying flat on the wearer's skin and clothes, with no height of their own. Each is two rows of small grey scales
	 * on a dark hairline, with a short bright tip where it is still crawling. The mesh grows out of them and takes them in: none lie over it.
	 */
	static void lines(double t, boolean down, boolean far, Sink k) {
		if (down && t >= NanoRig.D_LINES + NanoRig.D_LINES_LEN) {
			return;
		}
		double reach = down ? NanoRig.lineReach(t) : 0;
		for (NanoRig.Step a : NanoRig.STEPS) {
			if (a.next < 0 || !a.joined || k.away(a.part, a.f)) {
				continue;
			}
			NanoRig.Step b = NanoRig.STEPS.get(a.next);
			if (a.part != b.part || a.f != b.f) {
				continue;
			}
			NanoRig.Cell c = NanoRig.CELLS.get(a.cell);
			double age, part, shown = 1 - NanoRig.sm((grown(c, t, down) - .15) / .6);
			if (shown < .02 || plateTop(c, t, down) >= 0) {
				continue;
			}
			if (down) {
				if (b.s >= reach) {
					continue;
				}
				age = t > NanoRig.D_LINES ? (reach - a.s) * .035 : 9;
				part = NanoRig.cl((reach - b.s) / Math.max(1e-6, a.s - b.s));
			} else {
				double tb = NanoRig.lineTime(b.s);
				if (t < tb) {
					continue;
				}
				double ta = NanoRig.lineTime(a.s);
				age = t - ta;
				part = NanoRig.cl((t - tb) / Math.max(1e-6, ta - tb));
			}
			double du = a.u - b.u, dv = a.v - b.v, l = Math.hypot(du, dv);
			if (l < 1e-6) {
				continue;
			}
			du /= l;
			dv /= l;
			double wide = (.13 + .72 * (a.w - .18)) * shown, back = 0;
			if (b.next >= 0) { // round a bend the pieces overlap, so there is no notch
				NanoRig.Step o = NanoRig.STEPS.get(b.next);
				if (o.f == b.f && o.part == b.part && Math.abs((b.u - o.u) * dv - (b.v - o.v) * du) > .02) {
					back = wide * .5;
				}
			}
			double u0 = b.u - du * back, v0 = b.v - dv * back, u1 = b.u + du * l * part, v1 = b.v + dv * l * part;
			double h = k.cloth(a.part, a.f, (a.u + b.u) / 2, (a.v + b.v) / 2) + (far ? .08 : .02) + a.path % 7 * .001;
			double tip = Math.exp(-Math.max(0, age) * 22), wave = Math.pow(.5 + .5 * Math.sin(a.s * .9 - t * 15), 10) * .5;
			float er = (float) (.75 * tip * tip);
			if (!far) {
				double rim = wide + .055;
				flat(k, a, u0, v0, u1, v1, -dv * rim, du * rim, 0, 0, h, .012f, er * .35f, 0f);
			}
			for (int side = -1; side <= 1; side += 2) {
				int id = (int) Math.floor((b.s + (side > 0 ? .25 : 0)) / .5 + 1e-6);
				float s = (float) ((.115 + .10 * NanoRig.hash(id, a.path, side + 2, 5)) * (1 + wave) * (side > 0 ? 1 : .78) + .45 * tip);
				flat(k, a, u0, v0, u1, v1, 0, 0, -dv * wide * side, du * wide * side, h + .018, s, er, .10f);
			}
		}
	}

	/** A flat strip from (u0, v0) to (u1, v1): between two offsets, or, with no second one, to both sides. */
	private static void flat(Sink k, NanoRig.Step a, double u0, double v0, double u1, double v1, double ou, double ov, double pu, double pv, double h, float s, float er, float metal) {
		if (pu == 0 && pv == 0) {
			pu = -ou;
			pv = -ov;
		}
		k.quad(a.part, a.f, u0 + ou, v0 + ov, h, u1 + ou, v1 + ov, h, u1 + pu, v1 + pv, h, u0 + pu, v0 + pv, h, s * .95f, s, s * 1.1f, er, metal);
	}

	// ================================================================ the pieces

	private static double[][] pts(String s) {
		String[] q = s.trim().split(" +");
		double[] u = new double[q.length], v = new double[q.length];
		for (int i = 0; i < q.length; i++) {
			String[] c = q[i].split(",");
			u[i] = Double.parseDouble(c[0]);
			v[i] = Double.parseDouble(c[1]);
		}
		return new double[][] { u, v };
	}

	private static void add(int kind, int part, int f, double[] u, double[] v, double h, float tone) {
		Piece p = new Piece();
		p.kind = kind;
		p.part = part;
		p.f = f;
		p.u = u;
		p.v = v;
		p.h = h * LOW;
		p.tone = tone;
		double u0 = 99, u1 = -99, v0 = 99, v1 = -99;
		for (int i = 0; i < u.length; i++) {
			p.cu += u[i] / u.length;
			p.cv += v[i] / v.length;
			p.flat = i == 0 ? fit(part, f, v[0]) : Math.max(p.flat, fit(part, f, v[i]));
			u0 = Math.min(u0, u[i]);
			u1 = Math.max(u1, u[i]);
			v0 = Math.min(v0, v[i]);
			v1 = Math.max(v1, v[i]);
		}
		// its moments come from the scales under it
		int[][] g = NanoRig.AT[part][f];
		double s = 0, tn = 0, tm = 0, near = 1e9;
		int n = 0;
		p.press = 1e9;
		p.back = 1e9;
		NanoRig.Cell from = null;
		for (int i = Math.max(0, (int) (u0 * 2)); i < Math.min(g.length, Math.max(Math.ceil(u1 * 2), (int) (u0 * 2) + 1)); i++) {
			for (int j = Math.max(0, (int) (v0 * 2)); j < Math.min(g[0].length, Math.max(Math.ceil(v1 * 2), (int) (v0 * 2) + 1)); j++) {
				NanoRig.Cell c = NanoRig.CELLS.get(g[i][j]);
				NanoRig.Plate over = NanoRig.PLATES.get(c.plate);
				p.press = Math.min(p.press, over.t());
				p.gone = Math.max(p.gone, over.end());
				p.bare = Math.max(p.bare, NanoRig.breakTime(c));
				p.back = Math.min(p.back, NanoRig.retreat(c));
				tn += c.tUnder;
				tm = Math.max(tm, c.tUnder);
				n++;
				if (c.s + c.d < near) {
					near = c.s + c.d;
					from = c;
				}
			}
		}
		p.t0 = Math.min((tn / n + tm) / 2 + .02, 2.22);
		p.back = Math.max(p.bare + .12, p.back - .10);
		if (from != null) { // it slides out from the strand's side
			double du = p.cu - from.u, dv = p.cv - from.v, l = Math.max(.3, Math.hypot(du, dv));
			p.du = du / l;
			p.dv = dv / l;
		}
		PIECES.add(p);
	}

	/** On the wearer's right and mirrored on the left. {@code where}: b h a l + a face. */
	private static void pair(int kind, String where, String points, double h, float tone) {
		double[][] q = pts(points);
		one(kind, where, q, h, tone, false);
		one(kind, where, q, h, tone, true);
	}

	private static void mid(int kind, String where, String points, double h, float tone) {
		one(kind, where, pts(points), h, tone, false);
	}

	private static void one(int kind, String where, double[][] q, double h, float tone, boolean left) {
		int f = "RFLBTD".indexOf(where.charAt(1));
		int part = switch (where.charAt(0)) { case 'h' -> NanoRig.HEAD; case 'b' -> NanoRig.BODY; case 'a' -> left ? NanoRig.LARM : NanoRig.RARM; default -> left ? NanoRig.LLEG : NanoRig.RLEG; };
		double[] u = q[0].clone(), v = q[1].clone();
		if (left) {
			double w = NanoRig.PARTS[part].fw(f);
			f = f == NanoRig.R ? NanoRig.L : f == NanoRig.L ? NanoRig.R : f;
			for (int i = 0; i < u.length; i++) {
				u[i] = w - u[i];
			}
		}
		add(kind, part, f, u, v, h, tone);
	}

	private static void panel(String where, String points, double h, float tone) {
		pair(PANEL, where, points, h, tone);
	}

	/** Ribbed bands across the listed faces, from row v0 to v1. */
	private static void ribs(char part, String faces, double v0, double v1) {
		for (char f : faces.toCharArray()) {
			int w = part == 'h' || part == 'b' && (f == 'F' || f == 'B') ? 8 : 4;
			String p = "0," + v0 + " " + w + "," + v0 + " " + w + "," + v1 + " 0," + v1;
			if (part == 'b' && (f == 'F' || f == 'B')) {
				mid(RIBS, part + "" + f, p, .13, RIB);
			} else {
				pair(RIBS, part + "" + f, p, .13, RIB);
			}
		}
	}

	private static void joint(String where, double u, double v, double r) {
		pair(JOINT, where, (u - r) + "," + (v - r) + " " + (u + r) + "," + (v + r), .5, LIGHT);
	}

	private static void lamp(String where, String points) {
		pair(LAMP, where, points, .5, LIGHT);
	}

	static {
		// ---- chest and collar frame, round the unit
		panel("bF", "1.5,0 3.5,0 3.6,.45 2.3,.75 1.3,.6", .34, LIGHT);
		panel("bF", "0,.9 1.1,.8 2.0,1.2 2.05,3.3 1.75,4.3 .9,4.8 0,4.5", .46, LIGHT);
		panel("bF", "0,5.0 .9,5.2 1.9,4.7 2.1,5.4 1.5,6.5 0,6.4", .30, MID);
		mid(PANEL, "bF", "2.7,6.4 5.3,6.4 4.8,7.3 4.4,7.7 3.6,7.7 3.2,7.3", .36, LIGHT);
		ribs('b', "FRLB", 6.9, 9.4);
		panel("bF", "0,9.6 2.3,9.6 2.7,10.2 2.4,10.8 0,10.8", .34, LIGHT);
		mid(PANEL, "bF", "3.0,9.5 5.0,9.5 5.2,10.4 4.5,11.9 3.5,11.9 2.8,10.4", .42, LIGHT);
		panel("bF", "0,11.05 2.3,11.05 2.9,12 0,12", .24, MID);
		panel("bR", "0,.8 4,.8 4,4.5 2.9,5.9 1.1,5.9 0,4.5", .30, MID);
		panel("bR", "0,9.6 4,9.6 4,10.8 0,10.8", .34, LIGHT);
		panel("bR", "0,11.05 4,11.05 4,12 0,12", .24, MID);
		panel("bT", "0,.7 2.4,.7 2.4,3.3 0,3.3", .32, LIGHT);
		// the back: shoulder blades, lower back, a spine in segments
		panel("bB", "8,.7 5.9,.7 5.2,1.4 5.2,3.2 6.4,4.7 8,4.5", .42, LIGHT);
		panel("bB", "5.2,3.9 6.2,5.1 7.2,5.4 6.9,6.7 5.3,6.7", .28, MID);
		for (int i = 0; i < 9; i++) {
			double v = .35 + i * 1.02;
			mid(PANEL, "bB", "3.3," + v + " 4.7," + v + " 4.95," + (v + .42) + " 4.5," + (v + .86) + " 3.5," + (v + .86) + " 3.05," + (v + .42), .48, LIGHT);
		}
		panel("bB", "4.9,9.6 8,9.6 8,10.8 5.2,10.8", .34, LIGHT);
		mid(PANEL, "bB", "3.2,9.7 4.8,9.7 4.8,10.7 4.3,11.5 3.7,11.5 3.2,10.7", .44, LIGHT);
		panel("bB", "4.6,11.05 8,11.05 8,12 4.6,12", .24, MID);
		// ---- arms
		panel("aT", ".3,.3 4,.3 4,3.7 .3,3.7", .30, LIGHT);
		panel("aR", "0,.15 4,.15 4,2.4 3.0,3.3 1.0,3.3 0,2.4", .44, LIGHT);
		panel("aF", "0,.15 3.3,.15 3.4,1.6 1.8,2.6 0,2.4", .40, LIGHT);
		panel("aB", "4,.15 .7,.15 .6,1.6 2.2,2.6 4,2.4", .40, LIGHT);
		panel("aF", ".4,2.9 2.0,2.9 3.5,2.0 3.6,3.9 2.9,4.6 1.1,4.6 .4,4.0", .26, MID);
		panel("aB", "3.6,2.9 2.0,2.9 .5,2.0 .4,3.9 1.1,4.6 2.9,4.6 3.6,4.0", .26, MID);
		panel("aR", ".7,3.6 3.3,3.6 3.0,4.6 1.0,4.6", .24, MID);
		ribs('a', "RFLB", 4.75, 6.25);
		panel("aR", "0,6.4 4,6.4 4,8.4 3.1,9.1 .9,9.1 0,8.4", .46, LIGHT);
		panel("aF", "0,6.4 2.5,6.4 2.9,7.2 2.3,8.8 0,8.5", .40, LIGHT);
		panel("aB", "4,6.4 1.5,6.4 1.1,7.2 1.7,8.8 4,8.5", .40, LIGHT);
		panel("aL", ".8,6.5 3.2,6.5 2.9,8.7 1.1,8.7", .22, MID);
		ribs('a', "RFLB", 9.15, 9.85);
		panel("aR", ".25,9.95 3.75,9.95 3.6,10.75 .4,10.75", .34, LIGHT); // the back of the hand, knuckles, fingers
		for (int i = 0; i < 4; i++) {
			double u = .06 + i;
			panel("aR", (u + .04) + ",10.85 " + (u + .84) + ",10.85 " + (u + .84) + ",11.3 " + (u + .04) + ",11.3", .42, LIGHT);
			panel("aR", (u + .08) + ",11.4 " + (u + .80) + ",11.4 " + (u + .80) + ",12 " + (u + .08) + ",12", .26, MID);
			panel("aD", (u + .08) + ",.3 " + (u + .80) + ",.3 " + (u + .80) + ",3.7 " + (u + .08) + ",3.7", .12, MID);
		}
		panel("aF", ".3,10 3.4,10 3.4,10.9 .3,10.9", .22, MID);
		panel("aF", ".3,11.05 3.4,11.05 3.4,12 .3,12", .16, MID);
		panel("aB", ".6,10 3.7,10 3.7,11 .6,11", .22, MID);
		panel("aB", ".6,11.15 3.7,11.15 3.7,12 .6,12", .16, MID);
		panel("aL", "1.2,10.1 2.8,10.1 3.2,10.6 3.2,11.2 2.8,11.7 1.2,11.7 .8,11.2 .8,10.6", .2, MID); // the palm
		// ---- legs
		panel("lF", ".2,.4 3.8,.4 3.8,2.9 2.9,4.4 1.1,4.4 .2,2.9", .32, MID);
		panel("lR", ".2,2.5 3.8,2.5 3.3,4.4 .7,4.4", .28, MID);
		panel("lB", ".4,.5 3.6,.5 3.5,3.1 2.8,4.3 1.2,4.3 .5,3.1", .30, MID);
		panel("lL", ".7,1.6 3.3,1.6 3.0,4.2 1.0,4.2", .18, MID);
		ribs('l', "RLBF", 4.6, 6.5);
		panel("lF", "1.0,4.6 3.0,4.6 3.5,5.5 3.0,6.5 1.0,6.5 .5,5.5", .62, LIGHT);
		panel("lF", ".7,6.7 3.3,6.7 3.8,7.5 3.1,9.0 .9,9.0 .2,7.5", .48, LIGHT);
		panel("lR", ".5,6.8 3.5,6.8 3.8,7.6 3.2,8.9 .8,8.9 .2,7.6", .34, LIGHT);
		panel("lB", ".5,6.7 3.5,6.7 3.6,7.7 2.8,8.9 1.2,8.9 .4,7.7", .32, MID);
		panel("lL", ".9,6.9 3.1,6.9 2.9,8.7 1.1,8.7", .18, MID);
		ribs('l', "RFLB", 9.15, 9.9);
		panel("lF", "0,10 4,10 4,11.25 0,11.25", .42, LIGHT);
		panel("lR", "0,10 4,10 4,11.25 0,11.25", .42, MID);
		panel("lL", "0,10 4,10 4,11.25 0,11.25", .42, MID);
		panel("lB", "0,10 4,10 4,11.25 0,11.25", .42, LIGHT);
		for (String f : new String[] { "lF", "lR", "lL", "lB" }) { // the sole
			panel(f, "0,11.4 4,11.4 4,12 0,12", .50, MESH);
		}
		for (int i = 0; i < 4; i++) {
			panel("lD", "0," + (i + .1) + " 4," + (i + .1) + " 4," + (i + .8) + " 0," + (i + .8), .1, MESH);
		}
		// ---- the cowl
		panel("hF", ".1,1.5 1.6,1.2 3.2,1.9 3.3,2.9 .7,2.9 .1,3.3", .30, LIGHT); // brow
		mid(PANEL, "hF", "3.4,0 4.6,0 4.7,1.7 4.5,2.7 4.4,4.7 4,5.2 3.6,4.7 3.5,2.7 3.3,1.7", .36, LIGHT); // ridge and nose
		panel("hF", "0,5.0 .6,5.0 3.0,5.2 2.6,6.0 2.7,8 0,8", .34, LIGHT); // cheek and jaw
		mid(PANEL, "hF", "2.9,6.7 5.1,6.7 5.0,8 3.0,8", .40, MID); // chin
		for (int i = 0; i < 3; i++) {
			double v = 5.4 + i * .42;
			mid(PANEL, "hF", "3.0," + v + " 5.0," + v + " 5.0," + (v + .26) + " 3.0," + (v + .26), .22, MID); // breather
		}
		panel("hR", "8,1.5 6.2,1.7 5.7,2.6 6.2,3.2 8,3.2", .30, LIGHT); // temple
		panel("hR", "8,5.0 6.0,5.3 5.4,6.1 4.0,6.4 3.5,7.0 3.7,8 8,8", .34, LIGHT); // jaw
		panel("hR", ".2,1.2 2.8,1.2 2.8,3.3 2.0,5.2 .2,5.2", .24, MID);
		panel("hR", "3.3,.5 7.4,.5 7.2,1.2 3.3,1.6", .20, MID);
		panel("hB", "8,1.0 5.2,1.0 5.0,3.0 5.6,5.2 8,5.2", .28, MID);
		for (int i = 0; i < 5; i++) {
			double v = .5 + i * 1.05;
			mid(PANEL, "hB", "3.3," + v + " 4.7," + v + " 4.9," + (v + .42) + " 4.5," + (v + .86) + " 3.5," + (v + .86) + " 3.1," + (v + .42), .40, LIGHT);
		}
		mid(RIBS, "hB", "0,6.0 8,6.0 8,8 0,8", .13, RIB); // the neck
		pair(RIBS, "hR", "0,6.0 3.2,6.0 3.2,8 0,8", .13, RIB);
		for (int i = 0; i < 4; i++) {
			mid(PANEL, "hT", "3.4," + (i * 2 + .12) + " 4.6," + (i * 2 + .12) + " 4.6," + (i * 2 + 1.8) + " 3.4," + (i * 2 + 1.8), .36, LIGHT);
		}
		panel("hT", ".4,.6 2.9,.6 2.9,7.2 1.6,7.6 .4,6.8", .22, MID);
		// ---- actuators on the joints, a few connectors, few lights
		joint("aR", 2, 1.75, .95);
		joint("aR", 2, 5.5, .85);
		joint("lR", 2, 1.35, .95);
		joint("lR", 2, 5.55, .85);
		joint("hR", 4.3, 4.3, 1.15);
		lamp("bF", ".5,1.35 1.2,1.35 1.2,1.55 .5,1.55");
		lamp("bB", "7.4,1.3 6.7,1.3 6.7,1.5 7.4,1.5");
		lamp("aR", "1.6,6.8 2.4,6.8 2.4,7.0 1.6,7.0");
		lamp("lF", "1.6,7.0 2.4,7.0 2.4,7.2 1.6,7.2");
		for (int m = 0; m < 2; m++) { // the eye openings
			int[][] g = NanoRig.AT[NanoRig.HEAD][NanoRig.F];
			for (int i = 2; i < 6; i++) {
				for (int j = 8; j < 10; j++) {
					EYES.set(g[m == 0 ? i : 15 - i][j]);
				}
			}
		}
		for (Piece p : PIECES) {
			if (p.kind == JOINT || p.kind == LAMP) {
				p.t0 = Math.min(p.t0 + .12, 2.26);
			}
		}
	}

	static void load() {
	}

	/** Is this spot an eye opening (the wearer looks out until the faceplate shuts)? */
	static boolean open(NanoRig.Cell c) {
		return EYES.get(c.id);
	}

	// ================================================================ drawing

	/** @param only a part to draw alone, or -1 */
	static void draw(double t, boolean down, boolean far, int only, Sink k) {
		mesh(t, down, far, only, k);
		for (Piece p : PIECES) {
			if (only >= 0 && p.part != only || k.away(p.part, p.f)) {
				continue;
			}
			double in = down ? 1 - NanoRig.sm((t - p.back) / .16) : NanoRig.cl((t - p.t0) / .20);
			if (in <= 0 || (down ? t < p.bare - .05 : t > p.gone)) {
				continue;
			}
			// the plates press everything flat under them, and let it rise again when they are gone
			double free = down ? NanoRig.sm((t - p.bare + .05) / .14) : 1 - NanoRig.sm((t - p.press) / .13);
			double arrive = down ? in : NanoRig.out(in), slide = (1 - arrive) * -.9, rise = (1 - arrive) * .26, flash = down ? 0 : Math.exp(-Math.pow((t - p.t0 - .2) / .05, 2));
			switch (p.kind) {
				case PANEL -> panel(k, p, slide, rise, free, arrive, far, flash);
				case RIBS -> ribs(k, p, free, arrive, far);
				case JOINT -> joint(k, p, rise, free, arrive, far, t);
				default -> {
					if (!far) {
						poly(k, p, p.u, p.v, 0, 0, .24, .345 + rise * .3, 0, free, SEAM, SEAM, SEAM, (float) ((.16 + .3 * flash) * arrive), 0f);
					}
				}
			}
		}
	}

	private static double base(Piece p, double v, double free) {
		return fit(p.part, p.f, v) * free;
	}

	/** An extruded polygon, floor lo and top hi over the mesh, its top inset by bev. */
	private static void poly(Sink k, Piece p, double[] u, double[] v, double su, double sv, double lo, double hi, double bev, double free, float r, float g, float b, float er,
			float metal) {
		int n = u.length;
		double cu = p.cu + su, cv = p.cv + sv;
		if (hi - lo > .03) {
			for (int i = 0; i < n; i++) {
				int j = (i + 1) % n;
				double ia = inset(p, u[i], v[i], bev), ib = inset(p, u[j], v[j], bev);
				double au = cu + (u[i] - p.cu) * ia, av = cv + (v[i] - p.cv) * ia, bu = cu + (u[j] - p.cu) * ib, bv = cv + (v[j] - p.cv) * ib;
				k.quad(p.part, p.f, u[i] + su, v[i] + sv, h(p, v[i], lo, free), u[j] + su, v[j] + sv, h(p, v[j], lo, free), bu, bv, h(p, v[j], hi, free), au, av,
						h(p, v[i], hi, free), r * .42f, g * .42f, b * .42f, er * .4f, metal * .5f);
			}
		}
		double ch = 0;
		for (int i = 0; i < n; i++) {
			ch += h(p, v[i], hi, free) / n;
		}
		for (int i = 0; i < n; i += 2) { // a fan of quads round the middle
			int a = i, m = (i + 1) % n, c = (i + 2) % n;
			if (i + 1 >= n) {
				m = 0;
				c = 0;
			}
			double ia = inset(p, u[a], v[a], bev), im = inset(p, u[m], v[m], bev), ic = inset(p, u[c], v[c], bev);
			k.quad(p.part, p.f, cu, cv, ch, cu + (u[a] - p.cu) * ia, cv + (v[a] - p.cv) * ia, h(p, v[a], hi, free), cu + (u[m] - p.cu) * im, cv + (v[m] - p.cv) * im,
					h(p, v[m], hi, free), cu + (u[c] - p.cu) * ic, cv + (v[c] - p.cv) * ic, h(p, v[c], hi, free), r, g, b, er, metal);
		}
	}

	private static double inset(Piece p, double u, double v, double by) {
		return by <= 0 ? 1 : Math.max(.2, 1 - by / Math.max(.2, Math.hypot(u - p.cu, v - p.cv)));
	}

	private static double h(Piece p, double v, double over, double free) {
		return -.02 * (1 - free) + (p.kind == PANEL && over > .08 ? p.flat * free : base(p, v, free)) + over * free;
	}

	private static void panel(Sink k, Piece p, double slide, double rise, double free, double in, boolean far, double flash) {
		double su = p.du * slide, sv = p.dv * slide, n = NanoRig.hash((int) (p.cu * 16), (int) (p.cv * 16), p.f, 4);
		float c = p.tone * (float) (.88 + .24 * n) * (float) (1 + .5 * flash);
		boolean small = p.h < .2 || p.tone == MESH;
		if (in < .15) {
			return;
		}
		// a near-black seam round it, the panel, and in the panel a groove and a raised field
		if (!far) {
			poly(k, p, p.u, p.v, su, sv, 0, .07, 0, free, SEAM, SEAM, SEAM * 1.1f, 0, 0);
		}
		double top = p.h + rise;
		inner(k, p, su, sv, .13, .05, top, .12, free, c * .96f, c, c * 1.09f, p.tone == LIGHT ? .22f : .13f);
		if (far || small || p.u.length < 5 && p.tone != LIGHT) {
			return;
		}
		inner(k, p, su, sv, .36, top - .02, top + .012, 0, free, SEAM * 1.6f, SEAM * 1.6f, SEAM * 1.8f, 0f);
		float d = c * (p.tone == LIGHT ? .66f : 1.35f);
		inner(k, p, su, sv, .44, top - .02, top + .055, .05, free, d * .96f, d, d * 1.09f, .18f);
	}

	/** The piece's own outline, {@code by} px smaller all round, extruded. */
	private static void inner(Sink k, Piece p, double su, double sv, double by, double lo, double hi, double bev, double free, float r, float g, float b, float metal) {
		int n = p.u.length;
		int slot = by < .3 ? 0 : by < .4 ? 1 : 2;
		if (p.in[slot] == null) {
			p.in[slot] = outline(p, by, n);
		}
		poly(k, p, p.in[slot][0], p.in[slot][1], su, sv, lo, hi, bev, free, r, g, b, 0, metal);
	}

	private static double[][] outline(Piece p, double by, int n) {
		double[] u = new double[n], v = new double[n];
		int w = NanoRig.PARTS[p.part].fw(p.f), hh = NanoRig.PARTS[p.part].fh(p.f);
		for (int i = 0; i < n; i++) {
			double s = inset(p, p.u[i], p.v[i], by * 1.25);
			u[i] = p.cu + (p.u[i] - p.cu) * s;
			v[i] = p.cv + (p.v[i] - p.cv) * s;
			if (by < .3 && p.f < NanoRig.T && (p.u[i] <= 0 || p.u[i] >= w)) { // it runs on round the corner
				u[i] = p.u[i];
			}
			if (by < .3 && p.v[i] >= hh) {
				v[i] = p.v[i];
			}
		}
		return new double[][] { u, v };
	}

	private static void ribs(Sink k, Piece p, double free, double in, boolean far) {
		double v0 = p.v[0], v1 = p.v[2], u0 = Math.min(p.u[0], p.u[1]), u1 = Math.max(p.u[0], p.u[1]), pitch = far ? .8 : .42;
		int n = Math.max(1, (int) Math.round((v1 - v0) / pitch));
		pitch = (v1 - v0) / n;
		for (int i = 0; i < n; i++) {
			double k1 = NanoRig.cl(in * 1.8 - .8 * i / n);
			if (k1 <= 0) {
				continue;
			}
			double a = v0 + i * pitch, b = a + pitch * .30, c = a + pitch * .66, d = a + pitch, top = .16 * k1, low = .02;
			float s = RIB * (1 + .25f * (i & 1));
			strip(k, p, u0, u1, a, low, b, top, free, s * .6f);
			strip(k, p, u0, u1, b, top, c, top, free, s);
			strip(k, p, u0, u1, c, top, d, low, free, s * .35f);
		}
	}

	private static void strip(Sink k, Piece p, double u0, double u1, double a, double ha, double b, double hb, double free, float s) {
		k.quad(p.part, p.f, u0, a, h(p, a, ha, free), u1, a, h(p, a, ha, free), u1, b, h(p, b, hb, free), u0, b, h(p, b, hb, free), s * .97f, s, s * 1.08f, 0, .08f);
	}

	/** A round joint: a black collar, a steel ring with four bolts, a dark well and a small red light in it. */
	private static void joint(Sink k, Piece p, double rise, double free, double in, boolean far, double t) {
		double r = (p.v[1] - p.v[0]) / 2 * (.5 + .5 * in), y = .20 + rise;
		ring(k, p, r * 1.12, 0, y, free, SEAM * 1.5f, 0, 0);
		ring(k, p, r * .92, y - .02, y + .16, free, LIGHT * 1.15f, 0, .26f);
		ring(k, p, r * .58, y + .13, y + .175, free, SEAM, 0, 0);
		ring(k, p, r * .46, y + .13, y + .23, free, MID, 0, .2f);
		if (!far) {
			for (int i = 0; i < 4; i++) {
				double a = Math.PI / 4 + i * Math.PI / 2, u = p.cu + Math.cos(a) * r * .75, v = p.cv + Math.sin(a) * r * .75, q = .07, h = h(p, v, y + .19, free);
				k.quad(p.part, p.f, u - q, v - q, h, u + q, v - q, h, u + q, v + q, h, u - q, v + q, h, SEAM, SEAM, SEAM, 0, 0);
			}
		}
		ring(k, p, r * .20, y + .2, y + .26, free, .02f, (float) (.30 * in), 0);
	}

	private static void ring(Sink k, Piece p, double r, double lo, double hi, double free, float s, float er, float metal) {
		double pu = 0, pv = 0;
		for (int i = 0; i <= 8; i++) {
			double a = Math.PI / 8 + i * Math.PI / 4, u = p.cu + Math.cos(a) * r, v = p.cv + Math.sin(a) * r;
			if (i > 0) {
				k.quad(p.part, p.f, pu, pv, h(p, pv, lo, free), u, v, h(p, v, lo, free), p.cu + (u - p.cu) * .9, p.cv + (v - p.cv) * .9, h(p, v, hi, free), p.cu + (pu - p.cu) * .9,
						p.cv + (pv - p.cv) * .9, h(p, pv, hi, free), s * .45f, s * .45f, s * .5f, er * .3f, metal * .5f);
				if ((i & 1) == 0) {
					double b = a - Math.PI / 4, c = a - Math.PI / 2, q = r * .9;
					k.quad(p.part, p.f, p.cu, p.cv, h(p, p.cv, hi, free), p.cu + Math.cos(c) * q, p.cv + Math.sin(c) * q, h(p, p.cv, hi, free), p.cu + Math.cos(b) * q,
							p.cv + Math.sin(b) * q, h(p, p.cv, hi, free), p.cu + Math.cos(a) * q, p.cv + Math.sin(a) * q, h(p, p.cv, hi, free), s * .97f, s, s * 1.08f, er, metal);
				}
			}
			pu = u;
			pv = v;
		}
	}

	/** The mesh: scales run out from the strands, stand up, lie down, draw tight to the body and set as small hexagons on a black ground. */
	private static void mesh(double t, boolean down, boolean far, int only, Sink k) {
		for (NanoRig.Cell c : NanoRig.CELLS) {
			if (only >= 0 && c.part != only || far && ((c.iu | c.iv) & 1) != 0 || EYES.get(c.id) || k.away(c.part, c.f)) {
				continue;
			}
			double g = grown(c, t, down);
			if (g <= 0) {
				continue;
			}
			double top = plateTop(c, t, down);
			if (top >= 0 && (down || t > NanoRig.PLATES.get(c.plate).end())) {
				continue;
			}
			NanoRig.Part p = NanoRig.PARTS[c.part];
			double q = far ? .5 : .25, cu = far ? c.u + .25 : c.u, cv = far ? c.v + .25 : c.v, w = p.fw(c.f), age = down ? 9 : t - c.tUnder, tight = tight(c, t, down);
			double loose = k.cloth(c.part, c.f, c.u, c.v) + .07, seat = loose + (fit(c.part, c.f, cv) - loose) * tight;
			if (top >= 0) {
				seat = Math.min(seat, top - .16);
			}
			if (tight >= .98 && !far) {
				double s0 = edge(c, p, cv - q, top), s1 = edge(c, p, cv + q, top);
				k.quad(c.part, c.f, cu - q, cv - q, s0, cu + q, cv - q, s0, cu + q, cv + q, s1, cu - q, cv + q, s1, SEAM, SEAM, SEAM * 1.1f, 0, 0);
				// rows half a step on from each other: hexagons
				double off = (c.iv & 1) == 0 ? 0 : .25, a = .215, x = Math.min(w - a, Math.max(a, cu + off)), m = .13, e = .27, lift = .055;
				float s = MESH * (float) (.75 + .6 * c.n);
				double h0 = edge(c, p, cv - m, top) + lift, h1 = edge(c, p, cv + m, top) + lift, t0 = Math.max(0, cv - e), t1 = Math.min(p.fh(c.f), cv + e);
				k.quad(c.part, c.f, x - a, cv - m, h0, x, t0, h0, x + a, cv - m, h0, x, cv, h0, s * .96f, s, s * 1.12f, 0, .05f);
				k.quad(c.part, c.f, x - a, cv - m, h0, x + a, cv - m, h0, x + a, cv + m, h1, x - a, cv + m, h1, s * .96f, s, s * 1.12f, 0, .05f);
				k.quad(c.part, c.f, x - a, cv + m, h1, x, t1, h1, x + a, cv + m, h1, x, cv, h1, s * .96f, s, s * 1.12f, 0, .05f);
				continue;
			}
			// growing: from the edge it shares with the scale before it
			double u = NanoRig.out(g), u0 = cu - q, u1 = cu + q, v0 = cv - q, v1 = cv + q, st = q * 2 * Math.min(1, u * 1.05);
			int side = -1;
			if (c.parent >= 0) {
				NanoRig.Cell r = NanoRig.CELLS.get(c.parent);
				if (r.f == c.f) {
					double a = c.u - r.u, b = c.v - r.v;
					side = Math.abs(a) >= Math.abs(b) ? a > 0 ? 0 : 1 : b > 0 ? 2 : 3;
				} else {
					side = c.iu == 0 ? 0 : c.iu == NanoRig.AT[c.part][c.f].length - 1 ? 1 : c.iv == 0 ? 2 : 3;
				}
			}
			switch (side) {
				case 0 -> u1 = u0 + st;
				case 1 -> u0 = u1 - st;
				case 2 -> v1 = v0 + st;
				case 3 -> v0 = v1 - st;
				default -> {
					u0 = cu - q * u;
					u1 = cu + q * u;
					v0 = cv - q * u;
					v1 = cv + q * u;
				}
			}
			double stand = top >= 0 ? 0 : .15 * (down ? 1 - u : Math.exp(-Math.max(0, age) * 9) * u + (1 - u) * .4) + .04 * (1 - tight);
			double a0 = seat + (side == 1 || side == 3 ? stand : 0), a1 = seat + (side == 0 || side == 3 ? stand : 0), a2 = seat + (side == 0 || side == 2 ? stand : 0),
					a3 = seat + (side == 1 || side == 2 ? stand : 0);
			double hot = down ? NanoRig.cl(1 - u) : Math.exp(-Math.max(0, age) * 8.5);
			float s = (float) ((MESH + (MID - MESH) * (1 - tight) * .55) * (.75 + .6 * c.n) + .05 * hot * (.3 + c.n)), r = s * .95f, b = s * 1.12f, metal = (float) (.05 + .10 * hot);
			k.quad(c.part, c.f, u0, v0, a0, u1, v0, a1, u1, v1, a2, u0, v1, a3, r, s, b, 0, metal);
			if (far) {
				continue;
			}
			double lo = Math.min(seat - .12, 0);
			r *= .4f;
			b *= .4f;
			s *= .4f;
			k.quad(c.part, c.f, u0, v0, lo, u1, v0, lo, u1, v0, a1, u0, v0, a0, r, s, b, 0, 0);
			k.quad(c.part, c.f, u1, v0, lo, u1, v1, lo, u1, v1, a2, u1, v0, a1, r, s, b, 0, 0);
			k.quad(c.part, c.f, u1, v1, lo, u0, v1, lo, u0, v1, a3, u1, v1, a2, r, s, b, 0, 0);
			k.quad(c.part, c.f, u0, v1, lo, u0, v0, lo, u0, v0, a0, u0, v1, a3, r, s, b, 0, 0);
		}
	}

	private static double edge(NanoRig.Cell c, NanoRig.Part p, double v, double top) {
		double h = fit(c.part, c.f, v);
		return top >= 0 ? Math.min(h, top - .16) : h;
	}
}
