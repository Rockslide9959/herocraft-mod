package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;
import com.projecthero.mod.client.ironman.nano.NanoRig.Plate;
import com.projecthero.mod.client.ironman.nano.NanoRig.Step;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11 Mk XII nanotech: draws one frame of {@link NanoRig} on a player's own model parts: the wearer's outer clothes while they still
 * show, the grey strands, the grey scales growing out of them, the suit's plates over those, and the unit on the chest. Every colour is
 * worked out in linear light and written into the vertices on a white texture, so metal can glint and hot edges glow with one buffer.
 * Render thread only; holds nothing between frames but scratch arrays.
 */
final class NanoPainter implements NanoUndersuit.Sink {
	/** Gunmetal grey, the darkest and the lightest scale (linear): the strands and the under-armour are the same material. */
	private static final float GREY0 = 0.038f, GREY1 = 0.105f;
	private static final float LIFT = 1.4f; // the game shades flat faces darker than the approved preview
	private static final float LINE_TOP = 0.30f; // over the wearer's own outer layer: the strands' tops
	private static final float[] ENC = new float[2049];

	static {
		for (int i = 0; i <= 2048; i++) {
			double q = i / 2048.0;
			ENC[i] = (float) Math.pow(q * q, 1 / 2.2);
		}
	}

	/** The suit's own colours: ARGB of the 64 x 64 texture and of its glow mask. */
	int[] suit, glow;
	double t;
	boolean down, slim, far;
	int light, overlay = OverlayTexture.NO_OVERLAY;
	/** Is there a camera at the origin of these coordinates (false: a player drawn in a menu)? */
	private boolean world;
	private VertexConsumer out;
	private final Part[] parts = new Part[6];
	private final Matrix4f[] at = new Matrix4f[6];
	private final boolean[] on = new boolean[6];
	private final boolean[][] away = new boolean[6][6];
	private final Vector3f v = new Vector3f(), sun = new Vector3f(), fill = new Vector3f(), back = new Vector3f();
	private final float[] X = new float[24], Y = new float[24], Z = new float[24];
	private float metal, shine;

	void begin(PoseStack pose, PlayerModel<?> model, boolean slimArms, int packedLight, double time, boolean goingDown, boolean distant) {
		ModelPart[] m = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
		slim = slimArms;
		light = packedLight;
		t = time;
		down = goingDown;
		far = distant;
		Matrix4f root = pose.last().pose();
		world = root.getScale(v).x < 4f;
		root.transformDirection(-0.45f, -0.75f, -0.62f, sun).normalize();
		root.transformDirection(0.7f, -0.25f, -0.35f, fill).normalize();
		root.transformDirection(0.25f, -0.5f, 0.85f, back).normalize();
		for (int i = 0; i < 6; i++) {
			parts[i] = slimArms ? NanoRig.PARTS[i].slim() : NanoRig.PARTS[i];
			on[i] = true;
			pose.pushPose();
			m[i].translateAndRotate(pose);
			at[i] = new Matrix4f(pose.last().pose());
			pose.popPose();
			for (int f = 0; f < 6; f++) {
				Part p = parts[i];
				point(p, f, p.fw(f) / 2.0, p.fh(f) / 2.0, 1.2, 0);
				point(p, f, p.fw(f) / 2.0, p.fh(f) / 2.0, 2.2, 1);
				away[i][f] = world && (X[1] - X[0]) * -X[0] + (Y[1] - Y[0]) * -Y[0] + (Z[1] - Z[0]) * -Z[0] < 0f;
			}
		}
	}

	/** Only this part (a first-person hand). */
	void only(int part) {
		for (int i = 0; i < 6; i++) {
			on[i] = i == part;
		}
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
		double wide = p.w() / 2.0 - (slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM) ? 0.5 : 0);
		local(p, p.cx() + x * (wide + h), p.cy() + y * (p.h() / 2.0 + h), p.cz() + z * (p.d() / 2.0 + h), i);
	}

	/** A point in the rig's pixels (x to the wearer's right, y up) on a part, as scratch point {@code i}. */
	private void local(Part p, double x, double y, double z, int i) {
		at[p.id()].transformPosition((float) (p.px() - x) / 16f, (float) (p.py() - y) / 16f, (float) (z - p.pz()) / 16f, v);
		X[i] = v.x;
		Y[i] = v.y;
		Z[i] = v.z;
	}

	private static int enc(float x) {
		return x <= 0f ? 0 : x >= 1f ? 255 : (int) (ENC[(int) (Math.sqrt(x) * 2048)] * 255f + 0.5f);
	}

	static float lin(int c) {
		return (float) Math.pow((c & 255) / 255.0, 2.2);
	}

	/** A flat piece between four scratch points; e = its own light. */
	private void quad(int a, int b, int c, int d, float r, float g, float bl, float er, float eg, float eb) {
		float ux = X[c] - X[a], uy = Y[c] - Y[a], uz = Z[c] - Z[a], wx = X[d] - X[b], wy = Y[d] - Y[b], wz = Z[d] - Z[b];
		float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (l < 1e-12f) {
			return;
		}
		nx /= l;
		ny /= l;
		nz /= l;
		float ex = 0f, ey = 0f, ez = 1f;
		if (world) {
			ex = -(X[a] + X[c]) / 2;
			ey = -(Y[a] + Y[c]) / 2;
			ez = -(Z[a] + Z[c]) / 2;
			float el = Mth.invSqrt(ex * ex + ey * ey + ez * ez + 1e-9f);
			ex *= el;
			ey *= el;
			ez *= el;
		}
		if (nx * ex + ny * ey + nz * ez < 0) {
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}
		float sp = 0f;
		if (metal > 0f && !far) {
			sp = metal * (glint(sun, nx, ny, nz, ex, ey, ez) + 0.55f * glint(fill, nx, ny, nz, ex, ey, ez) + 0.55f * glint(back, nx, ny, nz, ex, ey, ez));
			float rim = 1f - Math.min(1f, nx * ex + ny * ey + nz * ez);
			sp += rim * rim * rim * 0.07f;
		}
		float hot = Math.min(1f, Math.max(er, Math.max(eg, eb)) * 1.6f), keep = 1f - hot;
		int argb = 0xFF000000 | enc((r + sp) * keep + er) << 16 | enc((g + sp * 1.02f) * keep + eg) << 8 | enc((bl + sp * 1.1f) * keep + eb);
		int lit = light;
		if (hot > 0.02f) {
			int block = Math.max(light & 0xFFFF, (int) (240 * hot));
			lit = light & 0xFFFF0000 | block;
			if (hot > 0.4f) {
				nx = 0f;
				ny = 1f; // full brightness whichever way it faces
				nz = 0f;
			}
		}
		out.addVertex(X[a], Y[a], Z[a], argb, 0f, 0f, overlay, lit, nx, ny, nz);
		out.addVertex(X[b], Y[b], Z[b], argb, 1f, 0f, overlay, lit, nx, ny, nz);
		out.addVertex(X[c], Y[c], Z[c], argb, 1f, 1f, overlay, lit, nx, ny, nz);
		out.addVertex(X[d], Y[d], Z[d], argb, 0f, 1f, overlay, lit, nx, ny, nz);
	}

	private float glint(Vector3f l, float nx, float ny, float nz, float ex, float ey, float ez) {
		float hx = l.x + ex, hy = l.y + ey, hz = l.z + ez, q = (nx * hx + ny * hy + nz * hz) * Mth.invSqrt(hx * hx + hy * hy + hz * hz + 1e-9f);
		return q < 0.7f ? 0f : (float) Math.pow(q, shine);
	}

	/** A block on a face: u0..u1, w0..w1 between a floor and a top height per corner (00, 10, 11, 01), its top inset for a bevel. */
	private void block(Part p, int f, double u0, double w0, double u1, double w1, double lo, double h0, double h1, double h2, double h3, double bev,
			boolean sides, float r, float g, float b, float er, float eg, float eb) {
		point(p, f, u0 + bev, w0 + bev, h0, 4);
		point(p, f, u1 - bev, w0 + bev, h1, 5);
		point(p, f, u1 - bev, w1 - bev, h2, 6);
		point(p, f, u0 + bev, w1 - bev, h3, 7);
		quad(4, 5, 6, 7, r, g, b, er, eg, eb);
		if (!sides) {
			return;
		}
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
		quad(0, 1, 5, 4, r, g, b, er, eg, eb);
		quad(1, 2, 6, 5, r, g, b, er, eg, eb);
		quad(2, 3, 7, 6, r, g, b, er, eg, eb);
		quad(3, 0, 4, 7, r, g, b, er, eg, eb);
		metal = keep;
	}

	// ---------------------------------------------------------------- the stages

	/** 0..1: how much of this scale has grown. */
	private double under(Cell c) {
		return down ? 1 - NanoRig.sm((t - NanoRig.retreat(c)) / .13) : NanoRig.cl((t - c.tUnder) / .17);
	}

	/** The height of the plate's underside over this scale, once its growing edge has passed; or -1. */
	private double plateTop(Cell c) {
		if (down) {
			return t < NanoRig.breakTime(c) ? .05 : -1;
		}
		Plate p = NanoRig.PLATES.get(c.plate);
		return NanoRig.grown(p, t) >= c.along + .24 ? .05 + NanoRig.lift(p, t, c.along) : -1;
	}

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

	/**
	 * The wearer's skin and its outer layer (hair, jacket, sleeves), as long as nothing covers them. Vanilla's own body is not drawn while
	 * the clip runs: the under-armour is tighter than the body's boxes, which would show through it.
	 */
	void clothes(VertexConsumer skin, boolean[] shown) {
		layer(skin, null);
		layer(skin, shown);
	}

	private void layer(VertexConsumer skin, boolean[] shown) {
		boolean outer = shown != null;
		for (Part p : parts) {
			if (!on[p.id()] || outer && !shown[p.id()]) {
				continue;
			}
			boolean narrow = slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM);
			for (int f = 0; f < 6; f++) {
				int[][] grid = NanoRig.AT[p.id()][f];
				int n = p.fw(f), m = p.fh(f);
				boolean squeeze = narrow && f != NanoRig.R && f != NanoRig.L;
				int bu = outer ? p.ou() : p.bu();
				double u0 = bu + (narrow ? switch (f) { case NanoRig.R -> 0; case NanoRig.F, NanoRig.T -> 4; case NanoRig.B -> 11; default -> 7; }
						: p.texU(f, outer) - bu);
				int v0 = p.texV(f, outer);
				double h = outer ? p.outer() : 0;
				for (int i = 0; i < n; i++) {
					for (int j = 0; j < m; j++) {
						int open = 0;
						for (int k = 0; k < 4; k++) {
							if (bare(NanoRig.CELLS.get(grid[i * 2 + (k & 1)][j * 2 + (k >> 1)]))) {
								open |= 1 << k;
							}
						}
						if (open == 15) {
							cloth(skin, p, f, i, j, 1, u0, v0, squeeze, h);
						} else if (open != 0) {
							for (int k = 0; k < 4; k++) {
								if ((open & 1 << k) != 0) {
									cloth(skin, p, f, i + (k & 1) * .5, j + (k >> 1) * .5, .5, u0, v0, squeeze, h);
								}
							}
						}
					}
				}
			}
		}
	}

	private boolean bare(Cell c) {
		return plateTop(c) < 0 && (under(c) <= .72 || NanoUndersuit.open(c));
	}

	private void cloth(VertexConsumer skin, Part p, int f, double u, double w, double s, double tu, double tv, boolean squeeze, double h) {
		point(p, f, u, w, h, 0);
		point(p, f, u + s, w, h, 1);
		point(p, f, u + s, w + s, h, 2);
		point(p, f, u, w + s, h, 3);
		point(p, f, u, w, h + 1, 4);
		float nx = X[4] - X[0], ny = Y[4] - Y[0], nz = Z[4] - Z[0], l = Mth.invSqrt(nx * nx + ny * ny + nz * nz);
		nx *= l;
		ny *= l;
		nz *= l;
		double q = squeeze ? .75 : 1;
		float a = (float) (tu + u * q) / 64f, b = (float) (tu + (u + s) * q) / 64f, c = (float) (tv + w) / 64f, d = (float) (tv + w + s) / 64f;
		skin.addVertex(X[0], Y[0], Z[0], -1, a, c, overlay, light, nx, ny, nz);
		skin.addVertex(X[1], Y[1], Z[1], -1, b, c, overlay, light, nx, ny, nz);
		skin.addVertex(X[2], Y[2], Z[2], -1, b, d, overlay, light, nx, ny, nz);
		skin.addVertex(X[3], Y[3], Z[3], -1, a, d, overlay, light, nx, ny, nz);
	}

	void draw(VertexConsumer white) {
		out = white;
		if (!down || t < NanoRig.D_LINES + NanoRig.D_LINES_LEN) {
			lines();
		}
		undersuit();
		if (down) {
			breaking();
		} else {
			plates();
		}
	}

	/** The skeleton: strands of two rows of small overlapping scales, a ridge down the middle. */
	private void lines() {
		double reach = down ? NanoRig.lineReach(t) : 0;
		shine = 16;
		for (Step a : NanoRig.STEPS) {
			if (a.next < 0 || !on[a.part]) {
				continue;
			}
			Step b = NanoRig.STEPS.get(a.next);
			boolean strut = a.part != b.part && a.part == NanoRig.HEAD;
			if (!strut && (!a.joined || a.part != b.part || a.f != b.f)) {
				continue;
			}
			if (!strut && away[a.part][a.f]) {
				continue;
			}
			Cell c = NanoRig.CELLS.get(a.cell);
			double age, part;
			if (down) {
				if (b.s >= reach || t < NanoRig.breakTime(c)) {
					continue;
				}
				age = 9;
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
			Part p = parts[a.part];
			double hot = down ? t > NanoRig.D_LINES ? Math.exp(-Math.max(0, reach - a.s) * .9) : 0 : Math.exp(-Math.max(0, age) * 13);
			double top = plateTop(c), hi = NanoUndersuit.strand(c, t, down, p.outer() + LINE_TOP) + .10 * hot, lo = under(c) > .9 ? -.4 : 0;
			if (top >= 0) {
				hi = Math.min(hi, top - .30);
				lo = Math.min(lo, hi - .1);
				if (hi < .03) {
					continue;
				}
			}
			double thin = NanoUndersuit.slim(c, t, down), ww = (.16 + a.w * 1.35) * .5 * thin * (down ? 1 : .5 + .5 * NanoRig.sm(age / .10));
			float e = (float) (.16 * hot), er = e, eg = .20f * e, eb = .16f * e;
			metal = .16f;
			if (strut) { // the neck: from the collar to the chin and the nape
				Part q = parts[b.part];
				point(q, b.f, b.u, b.v, hi, 8);
				point(p, a.f, a.u, a.v, p.outer() + LINE_TOP, 9);
				float sg = GREY0 + (GREY1 - GREY0) * (float) NanoRig.hash((int) Math.floor(a.s / .5), a.path, 3, 1);
				strut(part, ww, sg, er, eg, eb);
				continue;
			}
			double du = (a.u - b.u) * part, dv = (a.v - b.v) * part, l = Math.hypot(du, dv);
			if (l < 1e-6) {
				continue;
			}
			double au = b.u + du, av = b.v + dv;
			du /= l;
			dv /= l;
			double len = a.s - b.s;
			for (int side = -1; side <= 1; side += 2) {
				double m = (b.s + (side > 0 ? .25 : 0)) / .5, k0 = m - Math.floor(m + 1e-6), k1 = k0 + len * part / .5;
				float n = (float) NanoRig.hash((int) Math.floor(m + 1e-6), a.path, side + 2, 5), sc = LIFT * (GREY0 + (GREY1 - GREY0) * n) * (float) ((1 + .6 * hot) * (thin * 1.25 - .25));
				double r0 = .10 * Math.max(0, k0), r1 = .10 * Math.min(1, k1), ox = -dv * ww * side, oy = du * ww * side, h = Math.max(lo + .02, hi - .10);
				point(p, a.f, b.u, b.v, h + r0, 0);
				point(p, a.f, au, av, h + r1, 1);
				point(p, a.f, au + ox * .78, av + oy * .78, h - .09 + r1, 2);
				point(p, a.f, b.u + ox * .78, b.v + oy * .78, h - .09 + r0, 3);
				float cr = sc * .95f, cb = sc * 1.12f;
				quad(0, 1, 2, 3, cr, sc, cb, er, eg, eb);
				if (far) {
					continue;
				}
				point(p, a.f, au + ox, av + oy, lo, 4);
				point(p, a.f, b.u + ox, b.v + oy, lo, 5);
				quad(3, 2, 4, 5, cr * .55f, sc * .55f, cb * .55f, er * .3f, eg * .3f, eb * .3f);
				if (k1 > .98 || part < 1 || hot > .05) { // the lip over the next scale
					point(p, a.f, au, av, lo, 6);
					quad(1, 2, 4, 6, cr * .45f, sc * .45f, cb * .45f, er, eg, eb);
				}
			}
		}
	}

	/** A thin bar from scratch point 8 towards 9. */
	private void strut(double part, double w, float s, float er, float eg, float eb) {
		float k = (float) part, dx = (X[9] - X[8]) * k, dy = (Y[9] - Y[8]) * k, dz = (Z[9] - Z[8]) * k;
		Vector3f side = at[NanoRig.BODY].transformDirection((float) w / 16f, 0f, 0f, new Vector3f()), lift = at[NanoRig.BODY].transformDirection(0f, -.26f / 16f, 0f, new Vector3f());
		for (int i = 0; i < 8; i++) {
			float q = (i & 1) == 0 ? -1f : 1f, along = (i & 2) == 0 ? 0f : 1f, up = (i & 4) == 0 ? 0f : 1f;
			X[i] = X[8] + dx * along + side.x * q + lift.x * up;
			Y[i] = Y[8] + dy * along + side.y * q + lift.y * up;
			Z[i] = Z[8] + dz * along + side.z * q + lift.z * up;
		}
		float r = s * .96f, b = s * 1.1f;
		quad(0, 1, 3, 2, r, s, b, er, eg, eb);
		quad(4, 5, 7, 6, r, s, b, 0, 0, 0);
		quad(0, 4, 6, 2, r, s, b, 0, 0, 0);
		quad(1, 5, 7, 3, r, s, b, 0, 0, 0);
		quad(2, 3, 7, 6, r, s, b, er, eg, eb);
	}

	/** The under-armour, an undersuit of mesh, ribs, panels and actuators: {@link NanoUndersuit} says what lies where. */
	private void undersuit() {
		for (Part p : parts) {
			if (on[p.id()]) {
				NanoUndersuit.draw(t, down, far, p.id(), this);
			}
		}
	}

	@Override
	public boolean away(int part, int face) {
		return !on[part] || away[part][face];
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
		quad(0, 1, 2, 3, r, g, b, er, er * .06f, er * .04f);
	}

	/** The suit's own plates, each growing from one edge, the growing edge glowing and standing highest, then pressed home. */
	private void plates() {
		shine = 22;
		for (Plate p : NanoRig.PLATES) {
			double g = NanoRig.grown(p, t);
			if (g <= 0 || !on[p.part()]) {
				continue;
			}
			Part q = parts[p.part()];
			int f = p.f();
			double set = Math.min(1, NanoRig.settled(p, t)), m = 1 + .11 * (1 - set), end = p.t() + p.grow() + p.settle() * .55;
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
					boolean ou = o >>> 24 > 128;
					int c = ou ? o : texel(q, f, i, j, false);
					double fin = ou ? q.outer() : .05;
					double h0 = fin + NanoRig.lift(p, t, p.along(u0, w0)), h1 = fin + NanoRig.lift(p, t, p.along(u1, w0));
					double h2 = fin + NanoRig.lift(p, t, p.along(u1, w1)), h3 = fin + NanoRig.lift(p, t, p.along(u0, w1));
					double lo = still ? 0 : Math.max(-.02, Math.min(Math.min(h0, h1), Math.min(h2, h3)) - .34 - (ou ? .2 : 0));
					float r = lin(c >> 16), gg = lin(c >> 8), b = lin(c), er = 0, eg = 0, eb = 0;
					boolean lamp = lamp(q, f, i, j, ou);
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
						er += (float) (edge * .42);
						eg += (float) (edge * .02);
						eb += (float) (edge * .008);
						float dk = 1 - .85f * (float) edge;
						r *= dk;
						gg *= dk;
						b *= dk;
					}
					metal = lamp ? 0 : .12f * (float) (1 - set);
					block(q, f, cu + (u0 - cu) * m, cv + (w0 - cv) * m, cu + (u1 - cu) * m, cv + (w1 - cv) * m, lo, h0, h1, h2, h3, 0, !still || ou, r, gg, b, er, eg, eb);
				}
			}
			if (seam > .02 && g >= p.len() * .999 && !far) { // the joints glow while the plate seats
				float er = (float) (seam * .95), eg = (float) (seam * .035), eb = (float) (seam * .03);
				metal = 0;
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

	/** Suit-down: the plates break into scales, face first and from the ends of the body inwards, and the scales run home along the strands. */
	private void breaking() {
		shine = 22;
		for (Cell c : NanoRig.CELLS) {
			if (!on[c.part] || far && ((c.iu | c.iv) & 1) != 0) {
				continue;
			}
			Part p = parts[c.part];
			double tb = NanoRig.breakTime(c), q = far ? .5 : .25, cu = far ? c.u + .25 : c.u, cv = far ? c.v + .25 : c.v;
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
				block(p, c.f, cu - q, cv - q, cu + q, cv + q, 0, h, h, h, h, .05 * pre, ou || pre > 0, r, g, b, er, eg, eb);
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
				for (int guard = 0; s.s > goal && s.next >= 0 && guard < 900; guard++) {
					n = s;
					s = NanoRig.STEPS.get(s.next);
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
				double off = (c.n - .5) * .5;
				u -= dirV * off;
				w += dirU * off;
			}
			if (!on[part] || away[part][f] || f == NanoRig.D && part == NanoRig.HEAD) {
				continue;
			}
			Part to = parts[part];
			double size = q * (1 - .15 * lift) * (onLine ? .80 : 1) * (1 - .35 * gone);
			double base = to.outer() + (.30 + .45 * NanoRig.hash(c.id, 3, 1, 9)) * lift * (onLine ? 1 : .8), h = base + .08;
			float k = (float) lift, gy = GREY0 + (GREY1 - GREY0) * (float) c.n;
			metal = .14f;
			block(to, f, u - size, w - size, u + size, w + size, Math.max(0, base - .16), h, h, h, h, .05, true, r * (1 - k) + k * gy * .95f, g * (1 - k) + k * gy,
					b * (1 - k) + k * gy * 1.12f, 0, 0, 0);
		}
	}

	// ---------------------------------------------------------------- the chest unit

	/** How far the unit's light is up: for the soft glow in front of it. */
	float unitLight;

	/** The unit on the breastbone, {@code clear} px further out (over a chestplate). {@code idle}: no clip, it only waits. */
	void unit(VertexConsumer white, double clear, boolean idle) {
		out = white;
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
		unitLight = sink >= 1 ? 0f : (float) (lit * (1 - sink));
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

	/** The soft light in front of the unit's reactor: one additive square of a round glow texture. */
	void unitGlow(VertexConsumer soft, double clear) {
		float k = Math.min(1f, unitLight * .55f);
		double s = 1.5 + unitLight * .9;
		Part b = parts[NanoRig.BODY];
		local(b, s, 20.95 + s, -3.4 - clear, 0);
		local(b, -s, 20.95 + s, -3.4 - clear, 1);
		local(b, -s, 20.95 - s, -3.4 - clear, 2);
		local(b, s, 20.95 - s, -3.4 - clear, 3);
		int argb = (int) (k * 170) << 24 | 0xFF3020;
		for (int i = 0; i < 4; i++) {
			soft.addVertex(X[i], Y[i], Z[i], argb, i == 1 || i == 2 ? 1f : 0f, i > 1 ? 1f : 0f, overlay, 0xF000F0, 0f, 1f, 0f);
		}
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
