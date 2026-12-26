package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;
import com.projecthero.mod.client.ironman.nano.NanoRig.Plate;
import com.projecthero.mod.client.ironman.nano.NanoRig.Step;

import net.minecraft.util.Mth;

import java.util.BitSet;

/**
 * v0.18.11 Mk XII nanotech: works out one moment of {@link NanoRig} as a {@link NanoMesh}: the flat grey lines of the skeleton, the grey
 * scales growing out of them, the suit's plates over those, and the unit on the chest (the skin itself is the game's own, see
 * {@link NanoView#skin}). Everything is in the body parts' own space, seen from {@link NanoEye}. Every colour is worked out in linear light
 * and written into the pieces, so metal can glint and hot edges glow with one buffer.
 *
 * <p>Runs off the render thread and touches nothing of the game. What cannot be seen is left out: the sides of blocks that face away or
 * stand against their neighbour. What lies still is drawn in as few large pieces as it takes, out of {@link NanoBody}'s picture: finished
 * plates and finished mesh.
 */
final class NanoPainter implements NanoUndersuit.Sink {
	/** Gunmetal grey, the darkest and the lightest scale (linear): the strands and the under-armour are the same material. */
	private static final float GREY0 = 0.038f, GREY1 = 0.105f;
	private static final float LIFT = 2.1f; // the game shades flat faces darker than the approved preview
	private static final float[] ENC = new float[2049];

	static {
		for (int i = 0; i <= 2048; i++) {
			double q = i / 2048.0;
			ENC[i] = (float) Math.pow(q * q, 1 / 2.2);
		}
	}

	/** The suit's own colours: ARGB of the 64 x 64 texture and of its glow mask. */
	int[] suit, glow;
	/** The wearer's own skin (null while it is not there yet) and which of its outer layers show. */
	int[] skin;
	boolean[] shown = new boolean[6];
	private double t;
	private boolean down, slim, far, near;
	private NanoEye eye;
	private NanoMesh out;
	private int part;
	/** Does this piece lie flat on a face that is turned away right now (and only drawn in case the camera comes round)? */
	private boolean turned;
	private final Part[] parts = new Part[6];
	private final boolean[][] away = new boolean[6][6];
	/** The eye over each face: along u, along v, how far off it (px of that face). */
	private final double[][] eyeU = new double[6][6], eyeV = new double[6][6], eyeH = new double[6][6];
	private final float[] X = new float[24], Y = new float[24], Z = new float[24];
	private float metal, shine;
	private float tu0, tv0, tu1, tv1;
	/** The soft red light round everything hot: how much of it the pieces give now. */
	private float haloGain;
	private static final float SUIT_HALO = .45f; // the plates have many hot pieces side by side
	/** Texels of the finished suit that lie still, per part and face: 1 the skin-tight layer, 2 the outer one, 3 the outer one but drawn on its own. */
	private final byte[][][][] still = new byte[6][6][][];
	private final BitSet laid = new BitSet();

	NanoPainter() {
		for (Part p : NanoRig.PARTS) {
			for (int f = 0; f < 6; f++) {
				still[p.id()][f] = new byte[p.fw(f)][p.fh(f)];
			}
		}
	}

	void begin(NanoMesh mesh, NanoEye from, boolean slimArms, double time, boolean goingDown, boolean distant, boolean inside) {
		out = mesh;
		mesh.clear();
		eye = from;
		slim = slimArms;
		t = time;
		down = goingDown;
		far = distant;
		near = inside;
		untextured();
		for (int i = 0; i < 6; i++) {
			Part p = parts[i] = slimArms ? NanoRig.PARTS[i].slim() : NanoRig.PARTS[i];
			double x = p.px() - from.at[i].x * 16 - p.cx(), y = p.py() - from.at[i].y * 16 - p.cy(), z = p.pz() + from.at[i].z * 16 - p.cz();
			double spare = eye.world ? .12 * Math.sqrt(x * x + y * y + z * z) : 0; // the camera may have turned on by the time this is seen
			double wide = wide(p);
			for (int f = 0; f < 6; f++) {
				double over = switch (f) {
					case NanoRig.R -> x - wide;
					case NanoRig.L -> -x - wide;
					case NanoRig.F -> -z - p.d() / 2.0;
					case NanoRig.B -> z - p.d() / 2.0;
					case NanoRig.T -> y - p.h() / 2.0;
					default -> -y - p.h() / 2.0;
				};
				eyeH[i][f] = over;
				away[i][f] = over < 1.2 - spare;
				// a layer further out is a larger box, so what stands on a face fans out: the eye is measured on the box that reaches it
				double a = x / Math.max(1, wide + over), b = y / Math.max(1, p.h() / 2.0 + over), c = z / Math.max(1, p.d() / 2.0 + over);
				double u = switch (f) {
					case NanoRig.R -> c;
					case NanoRig.L -> -c;
					case NanoRig.B -> -a;
					default -> a;
				};
				eyeU[i][f] = p.fw(f) * (1 - u) / 2;
				eyeV[i][f] = p.fh(f) * (1 - (f < NanoRig.T ? b : c)) / 2;
			}
		}
	}

	private double wide(Part p) {
		return p.w() / 2.0 - (slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM) ? 0.5 : 0);
	}

	// ---------------------------------------------------------------- points and quads

	/** The point h px over a face, as scratch point {@code i}. */
	private void point(Part p, int f, double u, double w, double h, int i) {
		double a = 1 - 2 * u / p.fw(f), b = 1 - 2 * w / p.fh(f), x, y, z;
		switch (f) {
			case NanoRig.R -> { x = 1; y = b; z = a; }
			case NanoRig.F -> { x = a; y = b; z = -1; }
			case NanoRig.L -> { x = -1; y = b; z = -a; }
			case NanoRig.B -> { x = -a; y = b; z = 1; }
			case NanoRig.T -> { x = a; y = 1; z = b; }
			default -> { x = a; y = -1; z = b; }
		}
		local(p, p.cx() + x * (wide(p) + h), p.cy() + y * (p.h() / 2.0 + h), p.cz() + z * (p.d() / 2.0 + h), i);
	}

	/** A point in the rig's pixels (x to the wearer's right, y up) on a part, as scratch point {@code i}. */
	private void local(Part p, double x, double y, double z, int i) {
		part = p.id();
		X[i] = (float) (p.px() - x) / 16f;
		Y[i] = (float) (p.py() - y) / 16f;
		Z[i] = (float) (z - p.pz()) / 16f;
	}

	private static int enc(float x) {
		return x <= 0f ? 0 : x >= 1f ? 255 : (int) (ENC[(int) (Math.sqrt(x) * 2048)] * 255f + 0.5f);
	}

	private static final float[] LIN = new float[256];

	static {
		for (int i = 0; i < 256; i++) {
			LIN[i] = (float) Math.pow(i / 255.0, 2.2);
		}
	}

	static float lin(int c) {
		return LIN[c & 255];
	}

	private void untextured() {
		tu0 = tu1 = NanoMesh.WHITE_U;
		tv0 = tv1 = NanoMesh.WHITE_V;
	}

	private float ex, ey, ez, nx, ny, nz, area;

	/** The direction to the eye and the normal towards it, of a piece between four scratch points; false if it has no size. */
	private boolean face(int a, int b, int c, int d) {
		float ux = X[c] - X[a], uy = Y[c] - Y[a], uz = Z[c] - Z[a], wx = X[d] - X[b], wy = Y[d] - Y[b], wz = Z[d] - Z[b];
		nx = uy * wz - uz * wy;
		ny = uz * wx - ux * wz;
		nz = ux * wy - uy * wx;
		area = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (area < 1e-12f) {
			return false;
		}
		nx /= area;
		ny /= area;
		nz /= area;
		ex = eye.at[part].x - (X[a] + X[c]) / 2;
		ey = eye.at[part].y - (Y[a] + Y[c]) / 2;
		ez = eye.at[part].z - (Z[a] + Z[c]) / 2;
		float el = Mth.invSqrt(ex * ex + ey * ey + ez * ez + 1e-9f);
		ex *= el;
		ey *= el;
		ez *= el;
		if (nx * ex + ny * ey + nz * ez < 0) {
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}
		return true;
	}

	/** The light the metal throws back here (after {@link #face}). */
	private float shimmer() {
		if (metal <= 0f || far) {
			return 0f;
		}
		float sp = metal * (glint(eye.sun[part]) + 0.55f * glint(eye.fill[part]) + 0.55f * glint(eye.back[part]));
		float rim = 1f - Math.min(1f, nx * ex + ny * ey + nz * ez);
		return sp + rim * rim * rim * 0.07f;
	}

	/** A flat piece between four scratch points; e = its own light. */
	private void quad(int a, int b, int c, int d, float r, float g, float bl, float er, float eg, float eb) {
		if (!face(a, b, c, d)) {
			return;
		}
		float sp = shimmer(), hot = Math.min(1f, Math.max(er, Math.max(eg, eb)) * 1.6f), keep = 1f - hot;
		glow(a, c, share(er, area));
		int argb = 0xFF000000 | enc((r + sp) * keep + er) << 16 | enc((g + sp * 1.02f) * keep + eg) << 8 | enc((bl + sp * 1.1f) * keep + eb);
		out.quad(part, X, Y, Z, a, b, c, d, nx, ny, nz, argb, hot > 0.02f ? (int) (240 * hot) : 0, tu0, tv0, tu1, tv1);
	}

	/** How strong a glow a piece with this light and size gives: its light times its size in skin pixels. */
	private float share(float er, float area) {
		return haloGain <= 0f || !eye.world || far || er <= .04f ? 0f : haloGain * Math.min(.17f, er * area * eye.size * eye.size * 128f);
	}

	private void glow(int a, int c, float strength) {
		if (strength > .008f && !turned) {
			float k = .075f / eye.size;
			out.light(part, (X[a] + X[c]) / 2 + ex * k, (Y[a] + Y[c]) / 2 + ey * k, (Z[a] + Z[c]) / 2 + ez * k, strength);
		}
	}

	private float glint(org.joml.Vector3f l) {
		float hx = l.x + ex, hy = l.y + ey, hz = l.z + ez, q = (nx * hx + ny * hy + nz * hz) * Mth.invSqrt(hx * hx + hy * hy + hz * hz + 1e-9f);
		return q < 0.7f ? 0f : (float) Math.pow(q, shine);
	}

	/** The sides of a block: towards -v, +u, +v, -u. */
	private static final int UP = 1, RIGHT = 2, LOW = 4, LEFT = 8, ALL = 15, LOOSE = 31; // LOOSE: all of a scale that flies by itself, not a hair of its far sides

	/** Leaves out the sides that face away from the eye (all of them stay when the whole face is seen from behind). */
	private int seen(Part p, int f, int sides, double u0, double w0, double u1, double w1, double lean) {
		if (sides == 0 || away[p.id()][f]) {
			return sides;
		}
		double u = eyeU[p.id()][f], v = eyeV[p.id()][f], k = lean * eyeH[p.id()][f]; // a leaning side is seen from further round
		return sides & ((v < w0 + k ? UP : 0) | (u > u1 - k ? RIGHT : 0) | (v > w1 - k ? LOW : 0) | (u < u0 + k ? LEFT : 0));
	}

	@Override
	public boolean side(int part, int f, int side, double at) {
		double u = eyeU[part][f], v = eyeV[part][f];
		return away[part][f] || switch (side) {
			case 0 -> v < at;
			case 1 -> v > at;
			case 2 -> u < at;
			default -> u > at;
		};
	}

	/** A block on a face: u0..u1, w0..w1 between a floor and a top height per corner (00, 10, 11, 01), its top inset for a bevel. */
	private void block(Part p, int f, double u0, double w0, double u1, double w1, double lo, double h0, double h1, double h2, double h3, double bev,
			boolean solid, int sides, float r, float g, float b, float er, float eg, float eb) {
		point(p, f, u0 + bev, w0 + bev, h0, 4);
		point(p, f, u1 - bev, w0 + bev, h1, 5);
		point(p, f, u1 - bev, w1 - bev, h2, 6);
		point(p, f, u0 + bev, w1 - bev, h3, 7);
		float gain = haloGain;
		if (solid && gain > 0f && er > .04f && face(4, 5, 6, 7)) { // one glow for the whole block, the sides that are left out included
			float tall = (float) ((h0 + h1 + h2 + h3) / 4 - lo), all = share(er, area);
			all += 2 * share(er * .5f, (float) (u1 - u0) * tall / 128f) + 2 * share(er * .5f, (float) (w1 - w0) * tall / 128f);
			glow(4, 6, all);
			haloGain = 0f;
		}
		quad(4, 5, 6, 7, r, g, b, er, eg, eb);
		sides = solid ? seen(p, f, sides, u0, w0, u1, w1, bev > 0 && sides != LOOSE ? bev / Math.max(.02, h0 - lo) : 0) : 0;
		if (sides != 0) {
			point(p, f, u0, w0, lo, 0);
			point(p, f, u1, w0, lo, 1);
			point(p, f, u1, w1, lo, 2);
			point(p, f, u0, w1, lo, 3);
			float keep = metal;
			metal *= 0.25f;
			r *= 0.5f;
			g *= 0.5f;
			b *= 0.5f;
			er *= 0.5f;
			eg *= 0.5f;
			eb *= 0.5f;
			if ((sides & UP) != 0) {
				quad(0, 1, 5, 4, r, g, b, er, eg, eb);
			}
			if ((sides & RIGHT) != 0) {
				quad(1, 2, 6, 5, r, g, b, er, eg, eb);
			}
			if ((sides & LOW) != 0) {
				quad(2, 3, 7, 6, r, g, b, er, eg, eb);
			}
			if ((sides & LEFT) != 0) {
				quad(3, 0, 4, 7, r, g, b, er, eg, eb);
			}
			metal = keep;
		}
		haloGain = gain;
	}

	// ---------------------------------------------------------------- the stages

	private static int px(int[] image, int x, int y) {
		return image[Mth.clamp(y, 0, 63) * 64 + Mth.clamp(x, 0, 63)];
	}

	private int texel(Part p, int f, double u, double w, boolean outer) {
		return px(suit, p.texU(f, outer) + (int) u, p.texV(f, outer) + (int) w);
	}

	/** The suit's lights, 0 off .. 1 on: the reactor with the chest, palms and boots once they are done, the eyes last. */
	private double lights(int part) {
		if (down) {
			return part == NanoRig.HEAD ? 1 - NanoRig.sm((t - .02) / NanoRig.D_EYES) : part == NanoRig.BODY ? 1 : 1 - NanoRig.sm((t - .1) / .3);
		}
		if (part == NanoRig.HEAD) {
			double k = t - NanoRig.EYES;
			return k < 0 ? 0 : k < .05 ? 1.1 : k < .1 ? .15 : k < .16 ? .8 : k < .2 ? .35 : 1 + .8 * Math.exp(-(k - .2) * 6);
		}
		return part == NanoRig.BODY ? .35 + .65 * NanoRig.sm((t - NanoRig.PLATE0 - .25) / .5) : NanoRig.sm((t - (part >= NanoRig.RLEG ? 3.95 : 3.75)) / .2);
	}

	/** Is this texel one of the suit's lights? Its glow comes back in {@link #lr} .. {@link #lb}. */
	private boolean lamp(Part p, int f, int i, int j, boolean outer) {
		if (px(glow, p.texU(f, outer) + i, p.texV(f, outer) + j) >>> 24 < 100) {
			return false;
		}
		int c = texel(p, f, i, j, outer);
		lr = lin(c >> 16) * 1.25f + .1f;
		lg = lin(c >> 8) * .25f;
		lb = lin(c) * .25f;
		return true;
	}

	private float lr, lg, lb;
	private static final float WORN_R = .42f, WORN_G = .09f;

	/** 1 where the worn suit's own model takes over (or just gave way), so its paler lights do not jump. */
	private float worn() {
		return (float) (down ? 1 - NanoRig.sm(t / .15) : NanoRig.sm((t - 4.6) / .35));
	}

	/** Does the wearer's own skin still show at this scale? */
	static boolean bare(Cell c, double t, boolean down) {
		return NanoUndersuit.plateTop(c, t, down) < 0 && (NanoUndersuit.grown(c, t, down) <= .72 || NanoUndersuit.open(c));
	}

	@Override
	public double cloth(int part, int face, double u, double v) {
		if (skin == null || !shown[part]) {
			return 0;
		}
		Part p = parts[part];
		boolean arm = slim && (part == NanoRig.RARM || part == NanoRig.LARM);
		int x = p.texU(face, true), i = Mth.clamp((int) u, 0, p.fw(face) - 1);
		if (arm && face != NanoRig.R) {
			x = p.ou() + (face == NanoRig.B ? 11 : face == NanoRig.L || face == NanoRig.D ? 7 : 4);
			i = face == NanoRig.L ? i : (int) (i * .75);
		}
		return px(skin, x + i, p.texV(face, true) + Mth.clamp((int) v, 0, p.fh(face) - 1)) >>> 24 > 25 ? p.outer() : 0;
	}

	/** The whole clip but the chest unit. */
	void draw() {
		haloGain = 1f;
		for (byte[][][] faces : still) {
			for (byte[][] rows : faces) {
				for (byte[] row : rows) {
					java.util.Arrays.fill(row, (byte) 0);
				}
			}
		}
		NanoUndersuit.lines(t, down, far, this);
		laid.clear();
		NanoUndersuit.draw(t, down, far, -1, this);
		laidMesh();
		if (down) {
			breaking();
		} else {
			plates();
		}
		stillPlates();
		haloGain = 0f;
		for (Cell c : NanoRig.CELLS) {
			if (!bare(c, t, down)) {
				out.covered[c.id >> 6] |= 1L << c.id;
			}
		}
	}

	@Override
	public boolean away(int part, int face) {
		return away[part][face];
	}

	@Override
	public void quad(int part, int f, double u0, double v0, double h0, double u1, double v1, double h1, double u2, double v2, double h2, double u3, double v3, double h3, float r,
			float g, float b, float er, float shiny) {
		Part p = parts[part];
		metal = shiny;
		shine = 18;
		r *= LIFT;
		g *= LIFT;
		b *= LIFT;
		point(p, f, u0, v0, h0, 0);
		point(p, f, u1, v1, h1, 1);
		point(p, f, u2, v2, h2, 2);
		point(p, f, u3, v3, h3, 3);
		float pale = Math.min(1f, er * 1.6f) * .2f; // a hot piece keeps a little of its grey
		turned = eyeH[part][f] < 1.2;
		quad(0, 1, 2, 3, r, g, b, er + r * pale, er * .06f + g * pale, er * .04f + b * pale);
		turned = false;
	}

	// ---------------------------------------------------------------- what lies still

	@Override
	public boolean laid(Cell c) {
		laid.set(c.id);
		return true;
	}

	/** The mesh that has set: rows of scales as one piece each, the weave out of the picture. Where the metal catches the light, scale by scale. */
	private void laidMesh() {
		shine = 18;
		for (Part p : parts) {
			for (int f = 0; f < 6; f++) {
				int[][] at = NanoRig.AT[p.id()][f];
				for (int j = 0; j < at[0].length; j++) {
					double v0 = j / 2.0, v1 = v0 + .5, h0 = NanoUndersuit.fit(p.id(), f, v0), h1 = NanoUndersuit.fit(p.id(), f, v1);
					for (int i = 0; i < at.length; i++) {
						if (!laid.get(at[i][j])) {
							continue;
						}
						int n = i + 1;
						while (n < at.length && n - i < (near ? 4 : 8) && laid.get(at[n][j])) {
							n++;
						}
						row(p, f, i, n, v0, v1, h0, h1, j, at);
						i = n - 1;
					}
				}
			}
		}
		untextured();
	}

	private void row(Part p, int f, int i0, int i1, double v0, double v1, double h0, double h1, int j, int[][] at) {
		metal = .03f;
		point(p, f, i0 / 2.0, v0, h0, 0);
		point(p, f, i1 / 2.0, v0, h0, 1);
		point(p, f, i1 / 2.0, v1, h1, 2);
		point(p, f, i0 / 2.0, v1, h1, 3);
		if (!face(0, 1, 2, 3)) {
			return;
		}
		if (shimmer() > .004f) { // this adds light to dark and light scales alike, which a picture cannot
			if (i1 - i0 > 4) {
				int half = (i0 + i1) / 2;
				row(p, f, i0, half, v0, v1, h0, h1, j, at);
				row(p, f, half, i1, v0, v1, h0, h1, j, at);
				return;
			}
			for (int i = i0; i < i1; i++) {
				float s = NanoUndersuit.MESH * NanoUndersuit.weave(NanoRig.CELLS.get(at[i][j]));
				quad(p.id(), f, i / 2.0, v0, h0, (i + 1) / 2.0, v0, h0, (i + 1) / 2.0, v1, h1, i / 2.0, v1, h1, s * .96f, s, s * 1.12f, 0, .03f);
			}
			return;
		}
		float s = NanoUndersuit.MESH * LIFT * NanoBody.WEAVE, u = p.texU(f, false) * 2, v = p.texV(f, false) * 2 + j;
		metal = 0f;
		tu0 = (u + i0) / 256f;
		tu1 = (u + i1) / 256f;
		tv0 = tv1 = (v + .5f) / 128f;
		quad(0, 1, 2, 3, s * .96f, s, s * 1.12f, 0, 0, 0);
		untextured();
	}

	/** The plates that are home: the largest rectangles there are, out of the picture; the outer layer's sides only at its edges. */
	private void stillPlates() {
		metal = 0f;
		haloGain = 0f;
		int most = near ? 2 : 99; // from inside, pieces too near the eye are left out one by one
		for (Part p : parts) {
			for (int f = 0; f < 6; f++) {
				byte[][] g = still[p.id()][f];
				if (away[p.id()][f]) {
					continue;
				}
				int w = g.length, h = g[0].length;
				edges(p, f, g, w, h);
				for (int j = 0; j < h; j++) {
					for (int i = 0; i < w; i++) {
						byte k = g[i][j];
						if (k != 1 && k != 2) {
							continue;
						}
						int a = i + 1, b = j + 1;
						while (a < w && a - i < most && g[a][j] == k) {
							a++;
						}
						grow: while (b < h && b - j < most) {
							for (int x = i; x < a; x++) {
								if (g[x][b] != k) {
									break grow;
								}
							}
							b++;
						}
						for (int x = i; x < a; x++) {
							for (int y = j; y < b; y++) {
								g[x][y] = 0;
							}
						}
						double top = k == 2 ? p.outer() : .05;
						point(p, f, i, j, top, 0);
						point(p, f, a, j, top, 1);
						point(p, f, a, b, top, 2);
						point(p, f, i, b, top, 3);
						texels(p, f, i, j, a, b);
						quad(0, 1, 2, 3, 1f, 1f, 1f, 0, 0, 0);
					}
				}
			}
		}
		untextured();
	}

	private void texels(Part p, int f, float u0, float v0, float u1, float v1) {
		int u = 128 + p.texU(f, false), v = p.texV(f, false);
		tu0 = (u + u0) / 256f;
		tu1 = (u + u1) / 256f;
		tv0 = (v + v0) / 128f;
		tv1 = (v + v1) / 128f;
	}

	/** The outer layer's sides, down to the body, where it ends. */
	private void edges(Part p, int f, byte[][] g, int w, int h) {
		double top = p.outer();
		for (int side = 0; side < 4; side++) {
			boolean row = side < 2;
			int d = side % 2 == 0 ? -1 : 1;
			for (int a = 0; a < (row ? h : w); a++) {
				int line = a + (d > 0 ? 1 : 0);
				if (!side(p.id(), f, side, line)) {
					continue;
				}
				for (int b = 0; b < (row ? w : h); b++) {
					int n = b;
					while (n < (row ? w : h) && (row ? g[n][a] : g[a][n]) == 2 && outer(g, row ? n : a + d, row ? a + d : n) == false) {
						n++;
					}
					if (n == b) {
						continue;
					}
					if (row) {
						point(p, f, b, line, 0, 0);
						point(p, f, n, line, 0, 1);
						point(p, f, n, line, top, 2);
						point(p, f, b, line, top, 3);
						texels(p, f, b, a + .5f, n, a + .5f);
					} else {
						point(p, f, line, b, top, 0);
						point(p, f, line, b, 0, 1);
						point(p, f, line, n, 0, 2);
						point(p, f, line, n, top, 3);
						texels(p, f, a + .5f, b, a + .5f, n);
					}
					quad(0, 1, 2, 3, .5f, .5f, .5f, 0, 0, 0);
					b = n;
				}
			}
		}
	}

	private static boolean outer(byte[][] g, int i, int j) {
		return i >= 0 && j >= 0 && i < g.length && j < g[0].length && (g[i][j] == 2 || g[i][j] == 3);
	}

	/** The suit's own plates, each growing from one edge, the growing edge glowing and standing highest, then pressed home. */
	private void plates() {
		shine = 22;
		for (Plate p : NanoRig.PLATES) {
			double g = NanoRig.grown(p, t);
			if (g <= 0) {
				continue;
			}
			Part q = parts[p.part()];
			int f = p.f();
			double set = Math.min(1, NanoRig.settled(p, t)), m = 1 + .07 * (1 - set), end = p.t() + p.grow() + p.settle() * .55;
			boolean still = t > p.end();
			if (still && away[p.part()][f]) {
				continue;
			}
			double seam = t < end ? .35 * NanoRig.sm((t - p.t()) / .1) : .35 + Math.exp(-Math.pow((t - end - .05) / .06, 2));
			seam *= 1 - NanoRig.sm((t - end - .1) / .32);
			double cu = p.dir() == 0 ? p.u0() : p.dir() == 1 ? p.u1() : (p.u0() + p.u1()) / 2.0;
			double cv = p.dir() == 2 ? p.v0() : p.dir() == 3 ? p.v1() : (p.v0() + p.v1()) / 2.0;
			for (int i = p.u0(); i < p.u1(); i++) {
				for (int j = p.v0(); j < p.v1(); j++) {
					double u0 = i, u1 = i + 1, w0 = j, w1 = j + 1; // cut at the growing edge
					switch (p.dir()) {
						case 0 -> u1 = Math.min(u1, p.u0() + g);
						case 1 -> u0 = Math.max(u0, p.u1() - g);
						case 2 -> w1 = Math.min(w1, p.v0() + g);
						default -> w0 = Math.max(w0, p.v1() - g);
					}
					if (u1 - u0 < 1e-3 || w1 - w0 < 1e-3) {
						continue;
					}
					int o = texel(q, f, i, j, true);
					boolean ou = o >>> 24 > 128, lamp = lamp(q, f, i, j, ou);
					if (still) {
						this.still[p.part()][f][i][j] = (byte) (ou ? lamp ? 3 : 2 : lamp ? 0 : 1);
						if (!lamp) {
							continue;
						}
					}
					int c = ou ? o : texel(q, f, i, j, false);
					double fin = ou ? q.outer() : .05;
					double h0 = fin + NanoRig.lift(p, t, p.along(u0, w0)), h1 = fin + NanoRig.lift(p, t, p.along(u1, w0));
					double h2 = fin + NanoRig.lift(p, t, p.along(u1, w1)), h3 = fin + NanoRig.lift(p, t, p.along(u0, w1));
					double lo = still ? 0 : Math.max(-.02, Math.min(Math.min(h0, h1), Math.min(h2, h3)) - .34 - (ou ? .2 : 0));
					float r = lin(c >> 16), gg = lin(c >> 8), b = lin(c), er = 0, eg = 0, eb = 0;
					if (lamp) {
						r *= .13f;
						gg *= .08f;
						b *= .08f;
						float k = (float) lights(p.part()), w = worn();
						er = Mth.lerp(w, lr * k, WORN_R);
						eg = Mth.lerp(w, lg * k, WORN_G);
						eb = Mth.lerp(w, lb * k, WORN_G);
					}
					double edge = NanoRig.cl(1 - (g - p.along((u0 + u1) / 2, (w0 + w1) / 2)) / .5) * (g < p.len() ? 1 : Math.exp(-(t - p.t() - p.grow()) * 14));
					if (edge > .01) {
						er += (float) (edge * .56);
						eg += (float) (edge * .02);
						eb += (float) (edge * .008);
						float dk = 1 - .85f * (float) edge;
						r *= dk;
						gg *= dk;
						b *= dk;
					}
					metal = lamp ? 0 : .12f * (float) (1 - set);
					haloGain = SUIT_HALO * (lamp ? 1 - worn() : 1f); // the worn suit has no such light
					block(q, f, cu + (u0 - cu) * m, cv + (w0 - cv) * m, cu + (u1 - cu) * m, cv + (w1 - cv) * m, lo, h0, h1, h2, h3, 0, !still || ou,
							sides(q, p, g, i, j, ou, u0 > i, u1 < i + 1, w0 > j, w1 < j + 1), r, gg, b, er, eg, eb);
				}
			}
			if (seam > .02 && g >= p.len() * .999 && !far) { // the joints glow while the plate seats
				float er = (float) (seam * .95), eg = (float) (seam * .035), eb = (float) (seam * .03);
				metal = 0;
				haloGain = SUIT_HALO;
				for (int k = 0; k < 4; k++) {
					boolean hor = k < 2;
					int n = hor ? p.u1() - p.u0() : p.v1() - p.v0();
					for (int i = 0; i < n; i++) {
						double u0 = hor ? p.u0() + i : k == 2 ? p.u0() : p.u1() - .07, u1 = hor ? u0 + 1 : u0 + .07;
						double w0 = hor ? k == 0 ? p.v0() : p.v1() - .07 : p.v0() + i, w1 = hor ? w0 + .07 : w0 + 1;
						boolean ou = texel(q, f, Math.min(p.u1() - 1, (int) u0), Math.min(p.v1() - 1, (int) w0), true) >>> 24 > 128;
						double h = (ou ? q.outer() : .05) + NanoRig.lift(p, t, p.along((u0 + u1) / 2, (w0 + w1) / 2)) + .025;
						point(q, f, u0, w0, h, 0);
						point(q, f, u1, w0, h, 1);
						point(q, f, u1, w1, h, 2);
						point(q, f, u0, w1, h, 3);
						quad(0, 1, 2, 3, .02f, .02f, .02f, er, eg, eb);
					}
				}
			}
		}
	}

	/** The sides of a plate's texel that do not stand against the next texel of the same plate. */
	private int sides(Part q, Plate p, double g, int i, int j, boolean ou, boolean cutLeft, boolean cutRight, boolean cutUp, boolean cutLow) {
		return (cutUp || !joined(q, p, g, i, j - 1, ou) ? UP : 0) | (cutRight || !joined(q, p, g, i + 1, j, ou) ? RIGHT : 0)
				| (cutLow || !joined(q, p, g, i, j + 1, ou) ? LOW : 0) | (cutLeft || !joined(q, p, g, i - 1, j, ou) ? LEFT : 0);
	}

	private boolean joined(Part q, Plate p, double g, int i, int j, boolean ou) {
		if (i < p.u0() || j < p.v0() || i >= p.u1() || j >= p.v1() || texel(q, p.f(), i, j, true) >>> 24 > 128 != ou) {
			return false;
		}
		int in = switch (p.dir()) {
			case 0 -> i - p.u0();
			case 1 -> p.u1() - 1 - i;
			case 2 -> j - p.v0();
			default -> p.v1() - 1 - j;
		};
		return g - in >= 1e-3; // the growing edge has reached it
	}

	/** Suit-down: the plates break into scales, face first and from the ends of the body inwards, and the scales run home along the strands. */
	private void breaking() {
		shine = 22;
		for (Part p : parts) { // texels that have not stirred yet lie still, whole
			for (int f = 0; f < 6; f++) {
				int[][] at = NanoRig.AT[p.id()][f];
				for (int i = 0; i < p.fw(f); i++) {
					for (int j = 0; j < p.fh(f); j++) {
						if (rests(at[i * 2][j * 2]) && rests(at[i * 2 + 1][j * 2]) && rests(at[i * 2][j * 2 + 1]) && rests(at[i * 2 + 1][j * 2 + 1])) {
							boolean ou = texel(p, f, i, j, true) >>> 24 > 128, lamp = lamp(p, f, i, j, ou);
							still[p.id()][f][i][j] = (byte) (ou ? lamp ? 3 : 2 : lamp ? 4 : 1);
						}
					}
				}
			}
		}
		for (Cell c : NanoRig.CELLS) {
			byte lies = still[c.part][c.f][c.iu >> 1][c.iv >> 1];
			if (lies == 1 || lies == 2 || (far || lies != 0) && ((c.iu | c.iv) & 1) != 0) {
				continue;
			}
			boolean whole = far || lies != 0; // the texel in one piece
			Part p = parts[c.part];
			double tb = NanoRig.breakTime(c), q = whole ? .5 : .25, cu = whole ? c.u + .25 : c.u, cv = whole ? c.v + .25 : c.v;
			double run = 0, total = c.s + c.d;
			if (t >= tb) {
				run = NanoRig.run(c, t);
				if (run >= total - 1.2) {
					continue;
				}
			}
			int o = texel(p, c.f, c.u, c.v, true);
			boolean ou = o >>> 24 > 128;
			int x = ou ? o : texel(p, c.f, c.u, c.v, false);
			double fin = ou ? p.outer() : .05;
			float r = lin(x >> 16), g = lin(x >> 8), b = lin(x), er = 0, eg = 0, eb = 0;
			haloGain = SUIT_HALO * (1 - worn());
			if (lamp(p, c.f, (int) c.u, (int) c.v, ou)) {
				r *= .13f;
				g *= .08f;
				b *= .08f;
				float k = (float) lights(c.part), m = worn();
				er = Mth.lerp(m, lr * k, WORN_R * k);
				eg = Mth.lerp(m, lg * k, WORN_G * k);
				eb = Mth.lerp(m, lb * k, WORN_G * k);
			}
			if (t < tb) {
				if (away[c.part][c.f]) {
					continue;
				}
				double pre = NanoRig.cl(1 - (tb - t) / .16);
				pre *= pre;
				metal = .045f * (float) pre;
				double h = fin + .10 * pre;
				block(p, c.f, cu - q, cv - q, cu + q, cv + q, 0, h, h, h, h, .05 * pre, ou || pre > 0, ALL, r, g, b, er, eg, eb);
				continue;
			}
			// first over the scales to the strand, then down the strand
			double lift = NanoRig.sm((t - tb) / .10), gone = run / total, left = run, u = cu, w = cv, dirU = 0, dirV = 1;
			Cell at = c;
			int part = c.part, f = c.f;
			while (left > 0 && at.parent >= 0) {
				Cell n = NanoRig.CELLS.get(at.parent);
				double st = Math.max(1e-6, at.d - n.d);
				if (left < st && n.f == at.f) {
					double k = left / st;
					u = at.u + (n.u - at.u) * k;
					w = at.v + (n.v - at.v) * k;
					part = at.part;
					f = at.f;
					left = 0;
					break;
				}
				left -= st;
				at = n;
				part = at.part;
				f = at.f;
				u = at.u;
				w = at.v;
			}
			boolean onLine = left > 0;
			if (onLine) {
				Step s = NanoRig.STEPS.get(at.step), n = s;
				double goal = s.s - left;
				if (s.s > goal && s.next >= 0) {
					n = NanoRig.STEPS.get(NanoRig.before(at.step, goal));
					s = n.next >= 0 ? NanoRig.STEPS.get(n.next) : n;
				}
				double k = n == s ? 0 : NanoRig.cl((n.s - goal) / Math.max(1e-6, n.s - s.s));
				u = s.u;
				w = s.v;
				if (n.f == s.f && n.part == s.part) {
					u = n.u + (s.u - n.u) * k;
					w = n.v + (s.v - n.v) * k;
					double l = Math.hypot(s.u - n.u, s.v - n.v);
					if (l > 1e-6) {
						dirU = (s.u - n.u) / l;
						dirV = (s.v - n.v) / l;
					}
				}
				part = s.part;
				f = s.f;
				double off = (c.n - .5) * 1.1;
				u -= dirV * off;
				w += dirU * off;
			}
			if (away[part][f] || f == NanoRig.D && part == NanoRig.HEAD) {
				continue;
			}
			Part to = parts[part];
			double size = q * (1 - .15 * lift) * (onLine ? .62 : 1) * (1 - .35 * gone);
			double base = to.outer() + (.05 + .10 * NanoRig.hash(c.id, 3, 1, 9)) * lift * (onLine ? 1 : .8), h = base + .08;
			float k = (float) lift, gy = LIFT * .8f * (GREY0 + (GREY1 - GREY0) * (float) c.n);
			metal = .14f;
			block(to, f, u - size, w - size, u + size, w + size, Math.max(0, base - .08), h, h, h, h, .05, true, LOOSE, r * (1 - k) + k * gy * .95f, g * (1 - k) + k * gy,
					b * (1 - k) + k * gy * 1.12f, 0, 0, 0);
		}
	}

	/** Suit-down: does this scale still lie as it did in the finished suit? */
	private boolean rests(int cell) {
		return t <= NanoRig.breakTime(NanoRig.CELLS.get(cell)) - .16;
	}

	// ---------------------------------------------------------------- the chest unit

	/** The unit on the breastbone, {@code clear} px further out (over a chestplate). {@code idle}: no clip, it only waits. */
	void unit(double clear, boolean idle) {
		double open, lit, sink;
		if (idle) {
			open = 0;
			sink = 0;
			lit = .22 + .06 * Math.sin(t * 2.2);
		} else if (!down) {
			double k = NanoRig.sm((t - NanoRig.WAKE) / .16);
			open = k;
			lit = .22 + .78 * k + .9 * Math.exp(-Math.pow((t - NanoRig.WAKE - .1) / .07, 2)) + .25 * Math.exp(-Math.pow((t - NanoRig.FRAME_END) / .12, 2));
			sink = NanoRig.sm((t - NanoRig.PLATE0 - .12) / .42);
		} else {
			sink = 1 - NanoRig.sm((t - .5) / .4);
			double shut = NanoRig.sm((t - NanoRig.D_SHUT) / .16);
			open = 1 - shut;
			lit = 1 - .78 * NanoRig.sm((t - NanoRig.D_SHUT - .1) / .35) + .9 * Math.exp(-Math.pow((t - NanoRig.D_SHUT - .02) / .06, 2));
		}
		out.unitLight = sink >= 1 ? 0f : (float) (lit * (1 - sink));
		if (sink >= 1) {
			return;
		}
		double y = 20.4, dn = sink * 1.35, bs = .22 + clear - dn * .35;
		if (!down && !idle) {
			bs -= .10 * Math.exp(-Math.pow((t - NanoRig.TAP) / .035, 2));
		}
		metal = .30f;
		shine = 26;
		float l = (float) lit, d1 = .017f, d2 = .034f;
		if (open > .02) {
			slab(oct(0, y, 1.62, 2.42, .85), bs, bs + .16 - dn * .2, .02, .1f, .02f, .02f, (float) (.9 * open), (float) (.07 * open), (float) (.05 * open));
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				double o = .34 * open;
				slab(new double[][] { { sx * (.55 + o), y + sy * (2.62 + o) }, { sx * (1.12 + o), y + sy * (2.62 + o) }, { sx * (1.86 + o), y + sy * (1.80 + o) },
						{ sx * (1.86 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (1.35 + o) },
						{ sx * (.55 + o), y + sy * (2.05 + o) } }, bs + .12 * open, bs + .42 + .16 * open - dn * .6, .10, .036f, .046f, .076f, 0, 0, 0);
			}
		}
		slab(oct(0, y, 1.38, 2.18, .72), bs, bs + .62 - dn * .8, .14, d1, d1, d1 * 1.35f, 0, 0, 0);
		slab(new double[][] { { -.55, y + 2.0 }, { .55, y + 2.0 }, { .98, y + 1.55 }, { .98, y - .9 }, { .5, y - 1.98 }, { -.5, y - 1.98 }, { -.98, y - .9 }, { -.98, y + 1.55 } },
				bs + .5 - dn * .6, bs + .82 - dn, .10, d2, d2 * 1.05f, d2 * 1.5f, 0, 0, 0);
		slab(oct(0, y + .55, .80, .80, .33), bs + .7 - dn * .9, bs + .97 - dn * 1.08, .05, .13f, .135f, .15f, .05f * l, 0, 0);
		metal = .04f;
		slab(oct(0, y + .55, .60, .60, .25), bs + .8 - dn, bs + 1.03 - dn * 1.12, .06, .10f, .01f, .01f, 1.05f * l, .055f * l, .045f * l);
		slab(oct(0, y + .55, .26, .26, .11), bs + .9 - dn, bs + 1.09 - dn * 1.15, .04, .2f, .1f, .1f, 1.3f * l, .42f * l, .32f * l);
		slab(new double[][] { { -.34, y - 1.02 }, { .34, y - 1.02 }, { .22, y - 1.52 }, { -.22, y - 1.52 } }, bs + .7 - dn * .9, bs + .93 - dn * 1.05, .05, .10f, .01f, .01f,
				.95f * l, .05f * l, .04f * l);
	}

	private static double[][] oct(double cx, double cy, double rx, double ry, double cut) {
		return new double[][] { { cx - rx + cut, cy + ry }, { cx + rx - cut, cy + ry }, { cx + rx, cy + ry - cut }, { cx + rx, cy - ry + cut }, { cx + rx - cut, cy - ry },
				{ cx - rx + cut, cy - ry }, { cx - rx, cy - ry + cut }, { cx - rx, cy + ry - cut } };
	}

	/** A flat piece with up to eight corners between two heights off the chest, its front face a little smaller. */
	private void slab(double[][] pts, double lo, double hi, double bev, float r, float g, float b, float er, float eg, float eb) {
		int n = pts.length;
		double cx = 0, cy = 0;
		for (double[] p : pts) {
			cx += p[0] / n;
			cy += p[1] / n;
		}
		Part body = parts[NanoRig.BODY];
		for (int i = 0; i < n; i++) {
			double dx = pts[i][0] - cx, dy = pts[i][1] - cy, k = 1 - bev / Math.hypot(dx, dy);
			local(body, pts[i][0], pts[i][1], -2 - lo, i);
			local(body, cx + dx * k, cy + dy * k, -2 - hi, 8 + i);
		}
		local(body, cx, cy, -2 - hi, 16);
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			quad(i, j, 8 + j, 8 + i, r * .8f, g * .8f, b * .8f, er * .3f, eg * .3f, eb * .3f);
			X[17] = (X[8 + i] + X[8 + j]) / 2;
			Y[17] = (Y[8 + i] + Y[8 + j]) / 2;
			Z[17] = (Z[8 + i] + Z[8 + j]) / 2;
			quad(16, 8 + i, 17, 8 + j, r, g, b, er, eg, eb);
		}
	}
}
