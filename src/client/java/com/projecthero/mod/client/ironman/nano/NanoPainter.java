package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import net.minecraft.util.Mth;

/**
 * v0.18.11 Era IV nanotech: what the five suit-ups ({@link EraPainter}) and the unit that waits on the chest are drawn with: flat pieces and
 * blocks on the faces of the body, put into a {@link NanoMesh}. Everything is in the body parts' own space, seen from {@link NanoEye}. Every
 * colour is worked out in linear light and written into the pieces, so metal can glint and hot edges glow with one buffer.
 *
 * <p>Runs off the render thread while a clip plays and touches nothing of the game. The sides of blocks that face away are left out.
 */
class NanoPainter {
	private static final float[] ENC = new float[2049];

	static {
		for (int i = 0; i <= 2048; i++) {
			double q = i / 2048.0;
			ENC[i] = (float) Math.pow(q * q, 1 / 2.2);
		}
	}

	/** The suit's own colours: ARGB of the 64 x 64 texture and of its glow mask. */
	int[] suit, glow;
	/** Whose clip it is, and the parts of the body there are nanites for (bit n: part n). */
	NanoLook look;
	int built = NanoShow.ALL;
	/** The wearer's own skin (null while it is not there yet) and which of its outer layers show. */
	int[] skin;
	boolean[] shown = new boolean[6];
	double t;
	boolean down, slim, far, near;
	NanoEye eye;
	NanoMesh out;
	private int part;
	final Part[] parts = new Part[6];
	final boolean[][] away = new boolean[6][6];
	/** The eye over each face: along u, along v, how far off it (px of that face). */
	private final double[][] eyeU = new double[6][6], eyeV = new double[6][6], eyeH = new double[6][6];
	final float[] X = new float[32], Y = new float[32], Z = new float[32];
	float metal, shine;
	float tu0, tv0, tu1, tv1;
	/** Where the picture is white. */
	float whiteU = NanoMesh.WHITE_U, whiteV = NanoMesh.WHITE_V;

	void begin(NanoMesh mesh, NanoEye from, boolean slimArms, double time, boolean goingDown, boolean distant, boolean inside) {
		out = mesh;
		mesh.clear();
		mesh.unitHue = look.unit;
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
	void point(Part p, int f, double u, double w, double h, int i) {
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

	void untextured() {
		tu0 = tu1 = whiteU;
		tv0 = tv1 = whiteV;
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
	void quad(int a, int b, int c, int d, float r, float g, float bl, float er, float eg, float eb) {
		if (!face(a, b, c, d)) {
			return;
		}
		float sp = shimmer(), hot = Math.min(1f, Math.max(er, Math.max(eg, eb)) * 1.6f), keep = 1f - hot;
		int argb = 0xFF000000 | enc((r + sp) * keep + er) << 16 | enc((g + sp * 1.02f) * keep + eg) << 8 | enc((bl + sp * 1.1f) * keep + eb);
		out.quad(part, X, Y, Z, a, b, c, d, nx, ny, nz, argb, hot > 0.02f ? (int) (240 * hot) : 0, tu0, tv0, tu1, tv1);
	}

	private float glint(org.joml.Vector3f l) {
		float hx = l.x + ex, hy = l.y + ey, hz = l.z + ez, q = (nx * hx + ny * hy + nz * hz) * Mth.invSqrt(hx * hx + hy * hy + hz * hz + 1e-9f);
		return q < 0.7f ? 0f : (float) Math.pow(q, shine);
	}

	/** The sides of a block: towards -v, +u, +v, -u. */
	static final int UP = 1, RIGHT = 2, LOW = 4, LEFT = 8, ALL = 15, LOOSE = 31; // LOOSE: all of a scale that flies by itself, not a hair of its far sides

	/** Leaves out the sides that face away from the eye (all of them stay when the whole face is seen from behind). */
	private int seen(Part p, int f, int sides, double u0, double w0, double u1, double w1, double lean) {
		if (sides == 0 || away[p.id()][f]) {
			return sides;
		}
		double u = eyeU[p.id()][f], v = eyeV[p.id()][f], k = lean * eyeH[p.id()][f]; // a leaning side is seen from further round
		return sides & ((v < w0 + k ? UP : 0) | (u > u1 - k ? RIGHT : 0) | (v > w1 - k ? LOW : 0) | (u < u0 + k ? LEFT : 0));
	}

	/** A block on a face: u0..u1, w0..w1 between a floor and a top height per corner (00, 10, 11, 01), its top inset for a bevel. */
	void block(Part p, int f, double u0, double w0, double u1, double w1, double lo, double h0, double h1, double h2, double h3, double bev,
			boolean solid, int sides, float r, float g, float b, float er, float eg, float eb) {
		point(p, f, u0 + bev, w0 + bev, h0, 4);
		point(p, f, u1 - bev, w0 + bev, h1, 5);
		point(p, f, u1 - bev, w1 - bev, h2, 6);
		point(p, f, u0 + bev, w1 - bev, h3, 7);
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
	}

	boolean built(int part) {
		return (built & 1 << part) != 0;
	}

	static int abgr(float r, float g, float b) {
		return 0xFF000000 | enc(b) << 16 | enc(g) << 8 | enc(r);
	}

	// ---------------------------------------------------------------- the chest unit

	/** The unit on the breastbone, only waiting, {@code clear} px further out (over a chestplate). */
	void idle(double clear) {
		unit(REST + clear, 0, .82 + .05 * Math.sin(t * 2.2), 0);
	}

	/** How far off the skin it lies on the chest, and on the breastplate while the last of an Era IV suit closes. */
	static final double REST = .22, WORN = .27;

	/** {@code in} 0..1: gone into the breastplate, where the suit's own painted reactor takes over (user: no unit on a finished suit). */
	void unit(double height, double open, double lit, double in) {
		out.unitLight = (float) (lit * (1 - in));
		if (in >= 1) {
			return;
		}
		shine = 26;
		NanoUnits.Slab piece = (pts, lo, hi, bev, c, e) -> {
			metal = e == null ? .30f : .04f;
			if (e == null) {
				slab(pts, lo, hi, bev, c[0], c[1], c[2], 0, 0, 0);
			} else {
				slab(pts, lo, hi, bev, .1f, .1f, .1f, e[0], e[1], e[2]);
			}
		};
		NanoUnits.draw(piece, look.mark, 20.4, height, open, lit, in, look.hot);
	}

	/** A flat piece with up to twelve corners between two heights off the chest, its front face a little smaller. */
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
			local(body, cx + dx * k, cy + dy * k, -2 - hi, 12 + i);
		}
		local(body, cx, cy, -2 - hi, 24);
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			quad(i, j, 12 + j, 12 + i, r * .8f, g * .8f, b * .8f, er * .3f, eg * .3f, eb * .3f);
			X[25] = (X[12 + i] + X[12 + j]) / 2;
			Y[25] = (Y[12 + i] + Y[12 + j]) / 2;
			Z[25] = (Z[12 + i] + Z[12 + j]) / 2;
			quad(24, 12 + i, 25, 12 + j, r, g, b, er, eg, eb);
		}
	}
}
