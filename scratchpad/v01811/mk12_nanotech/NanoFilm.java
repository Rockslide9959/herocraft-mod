import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;

/**
 * Draws {@link NanoRig} without Minecraft: a small software renderer (z-buffer, 2x supersampled, lit flat quads, glow with bloom).
 *   java -cp out NanoFilm still <tex dir> <skin.png> <out.png> <up|down|unit> <camera> <t> [<t>...]      stills side by side
 *   java -cp out NanoFilm clip  <tex dir> <skin.png> <out.rgb|-> <up|down> <camera> <t0> <t1> <slow>      raw rgb24 1280x720 at 60 fps
 */
public final class NanoFilm {
	static final int W = 1280, H = 720, SS = 2;
	static BufferedImage suit, glow, skin;
	static final float[] SUN = norm(.45f, .75f, -.62f), FILL = norm(-.7f, .25f, -.35f), BACK = norm(-.25f, .5f, .85f);
	static float[] norm(double x, double y, double z) { double l = Math.sqrt(x * x + y * y + z * z); return new float[] { (float) (x / l), (float) (y / l), (float) (z / l) }; }
	static int px(BufferedImage i, int x, int y) { return i.getRGB(Math.min(63, Math.max(0, x)), Math.min(63, Math.max(0, y))); }
	static float lin(int c) { return (float) Math.pow(c / 255., 2.2); }

	// ---------------------------------------------------------------- one frame
	final int w = W * SS, h = H * SS; final float[] z = new float[w * h], col = new float[w * h * 3], emi = new float[w * h * 3], wy = new float[w * h];
	double[] eye, fx, fy, fz; double focal; double[][] M = new double[6][]; double t; boolean down;
	float shine, metal; double[] unitPos;

	void camera(double[] target, double yaw, double pitch, double dist, double fov) {
		double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
		eye = new double[] { target[0] + dist * sy * cp, target[1] + dist * sp, target[2] - dist * cy * cp }; // yaw 0 = in front, + = the wearer's right side
		fz = new double[] { -sy * cp, -sp, cy * cp }; fx = new double[] { cy * 1, 0, sy }; // right of the picture when looking along fz
		fx = new double[] { -fz[2], 0, fz[0] }; double l = Math.hypot(fx[0], fx[2]); fx[0] /= l; fx[2] /= l;
		fy = new double[] { fx[1] * fz[2] - fx[2] * fz[1], fx[2] * fz[0] - fx[0] * fz[2], fx[0] * fz[1] - fx[1] * fz[0] }; focal = h / 2. / Math.tan(fov / 2);
	}
	double[] world(int part, double[] p) { double[] m = M[part]; NanoRig.Part q = NanoRig.PARTS[part]; double x = p[0] - q.px(), y = p[1] - q.py(), zz = p[2] - q.pz(); return new double[] { m[0] * x + m[1] * y + m[2] * zz + q.px() + m[9], m[3] * x + m[4] * y + m[5] * zz + q.py() + m[10], m[6] * x + m[7] * y + m[8] * zz + q.pz() + m[11] }; }
	double[] wp(NanoRig.Part p, int f, double u, double v, double hh) { return world(p.id(), NanoRig.pos(p, f, u, v, hh)); }

	/** A lit flat quad in world space; e = own light (added on top, and bloomed). */
	void quad(double[] a, double[] b, double[] c, double[] d, float r, float g, float bl, float er, float eg, float eb) {
		double ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2], vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2], nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = Math.sqrt(nx * nx + ny * ny + nz * nz); if (l < 1e-9) return; nx /= l; ny /= l; nz /= l;
		double ex = eye[0] - (a[0] + c[0]) / 2, ey = eye[1] - (a[1] + c[1]) / 2, ez = eye[2] - (a[2] + c[2]) / 2, el = Math.sqrt(ex * ex + ey * ey + ez * ez); ex /= el; ey /= el; ez /= el; if (nx * ex + ny * ey + nz * ez < 0) { nx = -nx; ny = -ny; nz = -nz; }
		double s = Math.max(0, nx * SUN[0] + ny * SUN[1] + nz * SUN[2]), fi = Math.max(0, nx * FILL[0] + ny * FILL[1] + nz * FILL[2]), bk = Math.max(0, nx * BACK[0] + ny * BACK[1] + nz * BACK[2]);
		double lr = .17 + .07 * ny + 1.12 * s + .20 * fi + .40 * bk, lb = .22 + .07 * ny + 1.04 * s + .32 * fi + .56 * bk, sp = 0;
		if (metal > 0) for (int k = 0; k < 3; k++) { float[] L = k == 0 ? SUN : k == 1 ? FILL : BACK; double hx = L[0] + ex, hy = L[1] + ey, hz = L[2] + ez, hl = Math.sqrt(hx * hx + hy * hy + hz * hz), q = Math.max(0, (nx * hx + ny * hy + nz * hz) / hl); sp += q < .7 ? 0 : Math.pow(q, shine) * (k == 0 ? 1 : .55); }
		double rim = Math.pow(1 - Math.min(1, Math.max(0, nx * ex + ny * ey + nz * ez)), 3) * .07 * (metal > 0 ? 1 : .3); sp = sp * metal + rim;
		float R = (float) (r * lr + sp), G = (float) (g * (lr * .6 + lb * .4) + sp * 1.02), Bb = (float) (bl * lb + sp * 1.1);
		double[] A = proj(a), B = proj(b), C = proj(c), D = proj(d); if (A == null || B == null || C == null || D == null) return;
		tri(A, B, C, R, G, Bb, er, eg, eb, a, b, c); tri(A, C, D, R, G, Bb, er, eg, eb, a, c, d);
	}
	double[] proj(double[] p) { double x = p[0] - eye[0], y = p[1] - eye[1], q = p[2] - eye[2], d = x * fz[0] + y * fz[1] + q * fz[2]; if (d < 1) return null; return new double[] { w / 2. + focal * (x * fx[0] + y * fx[1] + q * fx[2]) / d, h / 2. - focal * (x * fy[0] + y * fy[1] + q * fy[2]) / d, 1 / d }; }
	void tri(double[] a, double[] b, double[] c, float r, float g, float bl, float er, float eg, float eb, double[] wa, double[] wb, double[] wc) {
		double ar = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]); if (Math.abs(ar) < 1e-6) return;
		int x0 = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), x1 = Math.min(w - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0])))), y0 = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), y1 = Math.min(h - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
		double s2 = -(b[1] - a[1]) / ar, s1 = (c[1] - a[1]) / ar, X0 = x0 + .5 - a[0]; // the corner weights step along a row
		for (int y = y0; y <= y1; y++) { double Y = y + .5 - a[1], r2 = ((b[0] - a[0]) * Y - (b[1] - a[1]) * X0) / ar, r1 = (X0 * (c[1] - a[1]) - Y * (c[0] - a[0])) / ar; for (int x = x0; x <= x1; x++) {
			double w2 = r2 + s2 * (x - x0), w1 = r1 + s1 * (x - x0), w0 = 1 - w1 - w2; if (w0 < -1e-7 || w1 < -1e-7 || w2 < -1e-7) continue;
			float q = (float) (w0 * a[2] + w1 * b[2] + w2 * c[2]); int i = y * w + x; if (q <= z[i]) continue; z[i] = q; wy[i] = (float) (w0 * wa[1] + w1 * wb[1] + w2 * wc[1]);
			i *= 3; col[i] = r; col[i + 1] = g; col[i + 2] = bl; emi[i] = er; emi[i + 1] = eg; emi[i + 2] = eb;
		} }
	}
	/** A block on a face: rectangle u0..u1, v0..v1 between two heights per corner (uv order 00, 10, 11, 01), its top inset for a bevel. */
	void block(NanoRig.Part p, int f, double u0, double v0, double u1, double v1, double[] lo, double[] hi, double bev, float r, float g, float b, float er, float eg, float eb) {
		double[] a = wp(p, f, u0, v0, lo[0]), bb = wp(p, f, u1, v0, lo[1]), c = wp(p, f, u1, v1, lo[2]), d = wp(p, f, u0, v1, lo[3]), A = wp(p, f, u0 + bev, v0 + bev, hi[0]), B = wp(p, f, u1 - bev, v0 + bev, hi[1]), C = wp(p, f, u1 - bev, v1 - bev, hi[2]), D = wp(p, f, u0 + bev, v1 - bev, hi[3]);
		quad(A, B, C, D, r, g, b, er, eg, eb); float k = .50f, keep = metal; metal *= .25f; quad(a, bb, B, A, r * k, g * k, b * k, er * k, eg * k, eb * k); quad(bb, c, C, B, r * k, g * k, b * k, er * k, eg * k, eb * k); quad(c, d, D, C, r * k, g * k, b * k, er * k, eg * k, eb * k); quad(d, a, A, D, r * k, g * k, b * k, er * k, eg * k, eb * k); metal = keep;
	}
	static double[] h4(double x) { return new double[] { x, x, x, x }; }

	// ---------------------------------------------------------------- the pose
	static double[] turn(double[] dir, double roll) { // shortest turn that takes "straight down" to dir
		double l = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]), x = dir[0] / l, y = dir[1] / l, z = dir[2] / l, ax = -z, az = x, c = -y, k = 1 / (1 + c); // axis = (0,-1,0) x dir
		return new double[] { c + ax * ax * k, -az, ax * az * k, az, c, -ax, ax * az * k, ax, c + az * az * k, 0, 0, 0 };
	}
	static double[] euler(double pitch, double yaw) { double a = Math.cos(pitch), b = Math.sin(pitch), c = Math.cos(yaw), d = Math.sin(yaw); return new double[] { c, d * b, d * a, 0, a, -b, -d, c * b, c * a, 0, 0, 0 }; }
	static double bump(double t, double a, double b, double c, double d) { return NanoRig.sm((t - a) / (b - a)) * (1 - NanoRig.sm((t - c) / (d - c))); }
	void pose() {
		double tap, open, breath = Math.sin(t * 1.9) * .012, chin, press;
		if (!down) { tap = bump(t, .02, NanoRig.TAP - .02, NanoRig.TAP + .12, NanoRig.TAP + .5); open = bump(t, .75, 1.35, 3.9, 4.9); chin = .20 * bump(t, .05, .35, .85, 1.3) - .10 * bump(t, 3.3, 3.8, 4.3, 4.8); }
		else { tap = 0; open = bump(t, .05, .5, 2.25, 2.9); chin = -.06 * bump(t, .05, .3, .5, .9) + .16 * bump(t, 1.6, 2.0, 2.6, 3.1); }
		double ox = .10 + .30 * open, oz = -.03 - .16 * open;
		double[] rest = { ox, -1, oz + breath }, to = { -.74, -.17, -.65 }; double k = tap, dip = Math.sin(Math.PI * tap) * .0;
		M[NanoRig.RARM] = turn(new double[] { rest[0] + (to[0] - rest[0]) * k, rest[1] + (to[1] - rest[1]) * k, rest[2] + (to[2] - rest[2]) * k - Math.sin(Math.PI * k) * .35 }, 0);
		for (int i = 0; i < 3; i++) M[NanoRig.RARM][9 + i] = -3.1 * k * new double[] { -.74, -.17, -.65 }[i]; // the elbow goes out, so the fingertips and not the forearm meet the unit
		M[NanoRig.LARM] = turn(new double[] { -ox, -1, oz - breath }, 0); M[NanoRig.RLEG] = turn(new double[] { .055, -1, .03 }, 0); M[NanoRig.LLEG] = turn(new double[] { -.055, -1, -.05 }, 0);
		M[NanoRig.HEAD] = euler(-chin + breath * .5, 0); M[NanoRig.BODY] = euler(0, 0);
	}

	// ---------------------------------------------------------------- the room
	static float[] tile(double x, double z) { int bx = (int) Math.floor(x / 16), bz = (int) Math.floor(z / 16); double fx = x - bx * 16, fz = z - bz * 16; double n = NanoRig.hash(bx, bz, (int) (fx / 1), (int) (fz / 1)) * .10 + NanoRig.hash(bx, 7, bz, 3) * .10; double e = Math.min(Math.min(fx, 16 - fx), Math.min(fz, 16 - fz)); double v = .115 + n * .26 - (e < .5 ? .055 : e < 1 ? -.015 : 0); return new float[] { (float) (v * .92), (float) (v * .97), (float) (v * 1.08) }; }
	float[] shadow; static final int SN = 320; static final double SR = 40;
	void shadows() {
		shadow = new float[SN * SN];
		for (NanoRig.Part p : NanoRig.PARTS) for (int f = 0; f < 6; f++) { double[][] c = new double[4][]; for (int i = 0; i < 4; i++) { double[] q = wp(p, f, i == 1 || i == 2 ? p.fw(f) : 0, i >= 2 ? p.fh(f) : 0, .25); double k = q[1] / SUN[1]; c[i] = new double[] { (q[0] - SUN[0] * k * .8 + SR) / (2 * SR) * SN, (q[2] - SUN[2] * k * .8 + SR) / (2 * SR) * SN }; } for (int k = 1; k < 3; k++) stri(c[0], c[k], c[k + 1]); }
		for (int r = 0; r < 2; r++) for (int ax = 0; ax < 2; ax++) { float[] o = new float[SN * SN]; int R = 3; for (int y = 0; y < SN; y++) for (int x = 0; x < SN; x++) { float s = 0; for (int k = -R; k <= R; k++) { int X = Math.min(SN - 1, Math.max(0, ax == 0 ? x + k : x)), Y = Math.min(SN - 1, Math.max(0, ax == 1 ? y + k : y)); s += shadow[Y * SN + X]; } o[y * SN + x] = s / (2 * R + 1); } shadow = o; }
	}
	void stri(double[] a, double[] b, double[] c) { double ar = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]); if (Math.abs(ar) < 1e-6) return; for (int y = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1]))); y <= Math.min(SN - 1, (int) Math.max(a[1], Math.max(b[1], c[1]))); y++) for (int x = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0]))); x <= Math.min(SN - 1, (int) Math.max(a[0], Math.max(b[0], c[0]))); x++) { double X = x + .5, Y = y + .5, w2 = ((b[0] - a[0]) * (Y - a[1]) - (b[1] - a[1]) * (X - a[0])) / ar, w1 = ((X - a[0]) * (c[1] - a[1]) - (Y - a[1]) * (c[0] - a[0])) / ar; if (w1 >= 0 && w2 >= 0 && w1 + w2 <= 1) shadow[y * SN + x] = 1; } }
	void room(double sx, double sy, float[] o) {
		double a = (sx - w / 2.) / focal, b = (h / 2. - sy) / focal, dx = fz[0] + fx[0] * a + fy[0] * b, dy = fz[1] + fx[1] * a + fy[1] * b, dz = fz[2] + fx[2] * a + fy[2] * b;
		double l = Math.sqrt(dx * dx + dy * dy + dz * dz), up = dy / l; double q = Math.exp(-sq((sx - w / 2.) / (w * .42))), g = (.030 + .085 * q * Math.exp(-sq((up + .02) / .34))); float r = (float) (g * .80), gg = (float) (g * .93), bb = (float) (g * 1.18);
		if (dy < -1e-4) { double k = -eye[1] / dy, x = eye[0] + dx * k, zz = eye[2] + dz * k, d = Math.sqrt(x * x + zz * zz), fog = 1 - Math.exp(-sq(d / 105)); float[] c = tile(x, zz); double lit = 1.05 * Math.exp(-sq(d / 75)) + .28; int X = (int) ((x + SR) / (2 * SR) * SN), Y = (int) ((zz + SR) / (2 * SR) * SN); if (X >= 0 && Y >= 0 && X < SN && Y < SN) lit *= 1 - .62 * shadow[Y * SN + X]; r = (float) (c[0] * lit * (1 - fog) + r * fog); gg = (float) (c[1] * lit * (1 - fog) + gg * fog); bb = (float) (c[2] * lit * (1 - fog) + bb * fog); }
		o[0] = r; o[1] = gg; o[2] = bb;
	}

	// ---------------------------------------------------------------- the wearer and the suit
	static final double UT = .15, LINE_TOP = .30; // over the wearer's own outer layer: the scales' tops, the lines' tops
	/** 0..1: how much of the scale c has grown */
	double under(NanoRig.Cell c) { return down ? 1 - NanoRig.sm((t - NanoRig.retreat(c)) / .13) : NanoRig.cl((t - c.tUnder) / .17); }
	/** Is the plate over this scale there yet (its growing edge has passed)? And the height of its underside there, or -1. */
	double plateTop(NanoRig.Cell c) { NanoRig.Plate p = NanoRig.PLATES.get(c.plate); if (down) return t < NanoRig.breakTime(c) ? .05 : -1; return NanoRig.grown(p, t) >= c.along + .24 ? .05 + NanoRig.lift(p, t, c.along) : -1; }
	int suitTex(NanoRig.Part p, int f, double u, double v, boolean o) { return px(suit, p.texU(f, o) + (int) u, p.texV(f, o) + (int) v); }
	/** The suit's lights: 0 off .. 1 on. Reactor with the chest, palms and boots when they are done, the eyes last. */
	double lights(int part, int f) {
		if (down) return part == NanoRig.HEAD ? 1 - NanoRig.sm((t - .02) / NanoRig.D_EYES) : part == NanoRig.BODY ? 1 : 1 - NanoRig.sm((t - .1) / .3);
		if (part == NanoRig.HEAD) { double k = (t - NanoRig.EYES); return k < 0 ? 0 : k < .05 ? 1.1 : k < .1 ? .15 : k < .16 ? .8 : k < .2 ? .35 : 1 + .8 * Math.exp(-(k - .2) * 6); }
		if (part == NanoRig.BODY) return .35 + .65 * NanoRig.sm((t - NanoRig.PLATE0 - .25) / .5); return NanoRig.sm((t - (part >= NanoRig.RLEG ? 3.95 : 3.75)) / .2);
	}

	void skinLayer() {
		metal = 0; shine = 8;
		for (NanoRig.Cell c : NanoRig.CELLS) {
			if (plateTop(c) >= 0) continue; double un = under(c); if (un > .72 && !NanoUndersuit.open(c)) continue; NanoRig.Part p = NanoRig.PARTS[c.part]; double q = .5 / NanoRig.SUB, u = c.u, v = c.v;
			int b = px(skin, p.texU(c.f, false) + (int) u, p.texV(c.f, false) + (int) v), o = px(skin, p.texU(c.f, true) + (int) u, p.texV(c.f, true) + (int) v);
			// the lines light the cloth beside them
			double s = NanoRig.S_MAX, li = down ? (c.s < NanoRig.lineReach(t) ? 1 : 0) : NanoRig.sm((t - NanoRig.lineTime(c.s)) / .15); float gl = 0;
			quad(wp(p, c.f, u - q, v - q, 0), wp(p, c.f, u + q, v - q, 0), wp(p, c.f, u + q, v + q, 0), wp(p, c.f, u - q, v + q, 0), lin(b >> 16 & 255), lin(b >> 8 & 255), lin(b & 255), gl, gl * .12f, gl * .08f);
			if ((o >>> 24) > 128) { double hh = p.outer(); quad(wp(p, c.f, u - q, v - q, hh), wp(p, c.f, u + q, v - q, hh), wp(p, c.f, u + q, v + q, hh), wp(p, c.f, u - q, v + q, hh), lin(o >> 16 & 255), lin(o >> 8 & 255), lin(o & 255), gl, gl * .12f, gl * .08f); }
		}
	}

	void lines() {
		double reach = down ? NanoRig.lineReach(t) : 0; metal = 0;
		for (NanoRig.Step a : NanoRig.STEPS) {
			if (a.next < 0) continue; NanoRig.Step b = NanoRig.STEPS.get(a.next); boolean strut = a.part != b.part && a.part == NanoRig.HEAD; if (!strut && (!a.joined || a.part != b.part)) continue; NanoRig.Part p = NanoRig.PARTS[a.part]; NanoRig.Cell c = NanoRig.CELLS.get(a.cell);
			double age, part = 1, un = under(c), top = plateTop(c);
			if (down) { if (b.s >= reach) continue; age = (reach - a.s) / 9; part = NanoRig.cl((reach - b.s) / Math.max(1e-6, a.s - b.s)); if (t < NanoRig.breakTime(c)) continue; }
			else { double ta = NanoRig.lineTime(a.s), tb = NanoRig.lineTime(b.s); if (t < tb) continue; age = t - ta; part = NanoRig.cl((t - tb) / Math.max(1e-6, ta - tb)); }
			double hot = down ? Math.exp(-Math.max(0, reach - a.s) * .9) * (t > NanoRig.D_LINES ? 1 : 0) : Math.exp(-Math.max(0, age) * 13);
			boolean cloth = (px(skin, p.texU(a.f, true) + (int) Math.min(a.u, p.fw(a.f) - .01), p.texV(a.f, true) + (int) Math.min(a.v, p.fh(a.f) - .01)) >>> 24) > 128; double stand = cloth ? p.outer() : p.outer() * NanoRig.sm(un * 1.2), hi = NanoUndersuit.strand(c, t, down, stand + LINE_TOP) + .10 * hot, lo = un > .9 ? -.4 : cloth ? p.outer() + .012 : 0; if (top >= 0) { hi = Math.min(hi, top - .30); lo = Math.min(lo, hi - .1); if (hi < .03) continue; }
			// a wave of light runs out along the finished frame, then the lines calm down as the scales take over
			double wave = down ? .55 * Math.pow(.5 + .5 * Math.sin((a.s * .8 + t * 26)), 6) : Math.exp(-Math.pow((a.s - (t - NanoRig.FRAME_END + .12) * 110) / 4, 2)) * .9, calm = down ? 1 : 1 - .45 * NanoRig.sm((t - 1.75) / .6);
			double thin = NanoUndersuit.slim(c, t, down), ww = strandWidth(a.w) * .5 * thin * (down ? 1 : .5 + .5 * NanoRig.sm(age / .10)), e = .16 * hot;
			float er = (float) (1.0 * e), eg = (float) (.20 * e), eb = (float) (.16 * e); float sg = (float) (GREY0 + (GREY1 - GREY0) * NanoRig.hash((int) Math.floor(a.s / .5), a.path, 3, 1)); metal = .16f; shine = 16;
			if (strut) { // the neck: a thin strut from the collar to the chin (and to the nape), the head stands further out than the chest
				double[] P0 = wp(NanoRig.PARTS[b.part], b.f, b.u, b.v, hi), P1 = wp(p, a.f, a.u, a.v, stand + LINE_TOP), Q0 = { P0[0], P0[1] + .26, P0[2] }, Q1 = new double[] { P1[0], P1[1] + .26, P1[2] }; for (int i = 0; i < 3; i++) { P1[i] = P0[i] + (P1[i] - P0[i]) * part; Q1[i] = Q0[i] + (Q1[i] - Q0[i]) * part; }
				double[][] c4 = new double[8][]; for (int i = 0; i < 8; i++) { double[] q = i < 2 ? P0 : i < 4 ? P1 : i < 6 ? Q0 : Q1; c4[i] = new double[] { q[0] + (i % 2 == 0 ? -ww : ww), q[1], q[2] }; }
				float sr = sg * .96f, sb = sg * 1.10f; quad(c4[0], c4[1], c4[3], c4[2], sr, sg, sb, er, eg, eb); quad(c4[4], c4[5], c4[7], c4[6], sr, sg, sb, 0, 0, 0); quad(c4[0], c4[4], c4[6], c4[2], sr, sg, sb, 0, 0, 0); quad(c4[1], c4[5], c4[7], c4[3], sr, sg, sb, 0, 0, 0); quad(c4[2], c4[3], c4[7], c4[6], sr, sg, sb, er, eg, eb); continue; }
			double au = b.u + (a.u - b.u) * part, av = b.v + (a.v - b.v) * part; int f = a.f; double bu = b.u, bv = b.v; if (b.f != a.f) { f = b.f; } // the corner step sits on both faces
			double du = au - bu, dv = av - bv, l = Math.hypot(du, dv); if (b.f != a.f || l < 1e-6) continue; du /= l; dv /= l;
			// a braid of two rows of small overlapping scales, each row half a scale on from the other: a ridge in the middle, falling off to the sides
			double ph = .5, len = a.s - b.s;
			for (int side = -1; side <= 1; side += 2) {
				double off = side > 0 ? ph / 2 : 0, m = (b.s + off) / ph, k0 = m - Math.floor(m + 1e-6), k1 = k0 + len * part / ph; int id = (int) Math.floor(m + 1e-6);
				float n = (float) NanoRig.hash(id, a.path, side + 2, 5), sc = (GREY0 + (GREY1 - GREY0) * n) * (float) ((1 + .6 * hot) * (thin * 1.25 - .25)); double r0 = .10 * Math.max(0, k0), r1 = .10 * Math.min(1, k1), ox = -dv * ww * side, oy = du * ww * side, h = Math.max(lo + .02, hi - .10);
				double[] A = wp(p, f, bu, bv, h + r0), B = wp(p, f, au, av, h + r1), C = wp(p, f, au + ox * .78, av + oy * .78, h - .09 + r1), D = wp(p, f, bu + ox * .78, bv + oy * .78, h - .09 + r0), E = wp(p, f, au + ox, av + oy, lo), G = wp(p, f, bu + ox, bv + oy, lo);
				float cr = sc * .95f, cb = sc * 1.12f; quad(A, B, C, D, cr, sc, cb, er, eg, eb); quad(D, C, E, G, cr * .55f, sc * .55f, cb * .55f, er * .3f, eg * .3f, eb * .3f);
				if (k1 > .98 || part < 1 || hot > .05) { double[] B0 = wp(p, f, au, av, lo); quad(B, C, E, B0, cr * .45f, sc * .45f, cb * .45f, er, eg, eb); } // the lip over the next scale
			}
		}
	}
	/** Gunmetal grey, darkest and lightest scale (linear). */
	static final float GREY0 = .038f, GREY1 = .105f;
	static double strandWidth(double w) { return .16 + w * 1.35; }

	void scales() {
		for (NanoRig.Cell c : NanoRig.CELLS) {
			double g = under(c); if (g <= 0) continue; NanoRig.Plate pl = NanoRig.PLATES.get(c.plate); double top = plateTop(c); if (top >= 0 && (down || t > pl.end())) continue;
			NanoRig.Part p = NanoRig.PARTS[c.part]; double q = .5 / NanoRig.SUB, k = NanoRig.out(g), age = down ? 9 : t - c.tUnder;
			// grows out of the scale before it: from the shared edge, standing up like a feather, then lying down
			double u0 = c.u - q, u1 = c.u + q, v0 = c.v - q, v1 = c.v + q; int side = -1;
			if (c.parent >= 0) { NanoRig.Cell r = NanoRig.CELLS.get(c.parent); if (r.f == c.f) { double a = c.u - r.u, b = c.v - r.v; side = Math.abs(a) >= Math.abs(b) ? (a > 0 ? 0 : 1) : (b > 0 ? 2 : 3); } else side = c.iu == 0 ? 0 : c.iu == NanoRig.AT[c.part][c.f].length - 1 ? 1 : c.iv == 0 ? 2 : 3; }
			double st = q * 2 * Math.min(1, k * 1.05); if (side == 0) u1 = u0 + st; else if (side == 1) u0 = u1 - st; else if (side == 2) v1 = v0 + st; else if (side == 3) v0 = v1 - st; else { u0 = c.u - q * k; u1 = c.u + q * k; v0 = c.v - q * k; v1 = c.v + q * k; }
			double seat = p.outer() + UT + .05 * (((c.iu + c.iv) & 1) - .5) + .03 * c.n, stand = .34 * (down ? (1 - k) : Math.exp(-Math.max(0, age) * 9) * k + (1 - k) * .4), hiA = seat, hiB = seat + stand;
			if (top >= 0) { double m = Math.max(.0, top - .06); hiA = Math.min(hiA, m); hiB = Math.min(hiB, m); }
			// overlapping like fish scales: the edge away from the lines a little higher
			hiB += top >= 0 ? 0 : .055; double[] hi = side == 0 ? new double[] { hiA, hiB, hiB, hiA } : side == 1 ? new double[] { hiB, hiA, hiA, hiB } : side == 2 ? new double[] { hiA, hiA, hiB, hiB } : side == 3 ? new double[] { hiB, hiB, hiA, hiA } : h4(hiA);
			double hot = down ? NanoRig.cl(1 - k) : Math.exp(-Math.max(0, age) * 8.5); float s = (float) (GREY0 * .75 + (GREY1 - GREY0) * .75 * c.n * c.n + .05 * hot * (.3 + c.n)); metal = (float) (.07 + .07 * c.n + .10 * hot); shine = 14;
			block(p, c.f, u0, v0, u1, v1, h4(0), hi, .05 * k, s * .95f, s, s * 1.12f, 0, 0, 0);
		}
	}

	void plates() {
		for (NanoRig.Plate p : NanoRig.PLATES) {
			double g = NanoRig.grown(p, t); if (g <= 0) continue; NanoRig.Part q = NanoRig.PARTS[p.part()]; double set = Math.min(1, NanoRig.settled(p, t)), spread = .11 * (1 - set), end = p.t() + p.grow() + p.settle() * .55; int f = p.f();
			double seam = t < end ? .35 * NanoRig.sm((t - p.t()) / .1) : .35 + 1.0 * Math.exp(-Math.pow((t - end - .05) / .06, 2)); seam *= 1 - NanoRig.sm((t - end - .1) / .32);
			for (int i = p.u0(); i < p.u1(); i++) for (int j = p.v0(); j < p.v1(); j++) {
				double u0 = i, u1 = i + 1, v0 = j, v1 = j + 1; // cut at the growing edge
				switch (p.dir()) { case 0 -> u1 = Math.min(u1, p.u0() + g); case 1 -> u0 = Math.max(u0, p.u1() - g); case 2 -> v1 = Math.min(v1, p.v0() + g); default -> v0 = Math.max(v0, p.v1() - g); } if (u1 - u0 < 1e-3 || v1 - v0 < 1e-3) continue;
				int o = suitTex(q, f, i, j, true), b = suitTex(q, f, i, j, false); boolean ou = (o >>> 24) > 128; double fin = ou ? q.outer() == .5 ? .5 : .25 : .05; int c = ou ? o : b;
				double[] hi = { fin + NanoRig.lift(p, t, p.along(u0, v0)), fin + NanoRig.lift(p, t, p.along(u1, v0)), fin + NanoRig.lift(p, t, p.along(u1, v1)), fin + NanoRig.lift(p, t, p.along(u0, v1)) }, lo = new double[4]; for (int k = 0; k < 4; k++) lo[k] = Math.max(-.02, hi[k] - .34 - (ou ? .2 : 0));
				double au = p.dir() == 0 ? p.u0() : p.dir() == 1 ? p.u1() : (p.u0() + p.u1()) / 2., av = p.dir() == 2 ? p.v0() : p.dir() == 3 ? p.v1() : (p.v0() + p.v1()) / 2., m = 1 + spread;
				double U0 = au + (u0 - au) * m, U1 = au + (u1 - au) * m, V0 = av + (v0 - av) * m, V1 = av + (v1 - av) * m;
				float r = lin(c >> 16 & 255), gg = lin(c >> 8 & 255), bl = lin(c & 255); float[] e = light(q, f, i, j, ou); if (e != null) { r *= .13f; gg *= .08f; bl *= .08f; } else { float br = 1.25f; r = r * br + .004f; gg = gg * br + .004f; bl = bl * br + .006f; }
				metal = e != null ? 0 : .032f + .12f * (float) (1 - set); shine = 22;
				double edge = NanoRig.cl(1 - (g - p.along((u0 + u1) / 2, (v0 + v1) / 2)) / .5) * (g < p.len() ? 1 : Math.exp(-(t - p.t() - p.grow()) * 14)); float er = (float) (edge * .42), eg = (float) (edge * .02), eb = (float) (edge * .008); { float dk = 1 - .85f * (float) edge; r *= dk; gg *= dk; bl *= dk; }
				if (e != null) { double on = lights(p.part(), f); er += e[0] * on; eg += e[1] * on; eb += e[2] * on; }
				block(q, f, U0, V0, U1, V1, lo, hi, 0, r, gg, bl, er, eg, eb);
			}
			if (seam > .02 && g >= p.len() * .999) { // the joints glow while the plate seats
				double w = .07, L = p.len(); float er = (float) (seam * .95), eg = (float) (seam * .035), eb = (float) (seam * .03); metal = 0;
				for (int k = 0; k < 4; k++) { boolean hor = k < 2; int n = hor ? p.u1() - p.u0() : p.v1() - p.v0(); for (int i = 0; i < n; i++) { double u0 = hor ? p.u0() + i : k == 2 ? p.u0() : p.u1() - w, u1 = hor ? u0 + 1 : u0 + w, v0 = hor ? (k == 0 ? p.v0() : p.v1() - w) : p.v0() + i, v1 = hor ? v0 + w : v0 + 1; int tu = Math.min(p.u1() - 1, (int) u0), tv = Math.min(p.v1() - 1, (int) v0); double hh = ((suitTex(q, f, tu, tv, true) >>> 24) > 128 ? q.outer() : .05) + NanoRig.lift(p, t, p.along((u0 + u1) / 2, (v0 + v1) / 2)) + .025; quad(wp(q, f, u0, v0, hh), wp(q, f, u1, v0, hh), wp(q, f, u1, v1, hh), wp(q, f, u0, v1, hh), .02f, .02f, .02f, er, eg, eb); } }
			}
		}
	}
	float[] light(NanoRig.Part p, int f, int i, int j, boolean outer) { int g = px(glow, p.texU(f, outer) + i, p.texV(f, outer) + j); if ((g >>> 24) < 100) return null; int c = suitTex(p, f, i, j, outer); float k = 1.25f; return new float[] { lin(c >> 16 & 255) * k + .1f, lin(c >> 8 & 255) * k * .20f, lin(c & 255) * k * .20f }; }

	/** Suit-down: the plates still on, texel by texel broken into scales, and the scales running home along the lines. */
	void breaking() {
		for (NanoRig.Cell c : NanoRig.CELLS) {
			NanoRig.Part p = NanoRig.PARTS[c.part]; double tb = NanoRig.breakTime(c), q = .5 / NanoRig.SUB; int o = suitTex(p, c.f, c.u, c.v, true), b = suitTex(p, c.f, c.u, c.v, false); boolean ou = (o >>> 24) > 128; int x = ou ? o : b; double fin = ou ? p.outer() : .05;
			float r = lin(x >> 16 & 255) * 1.35f + .004f, g = lin(x >> 8 & 255) * 1.35f + .004f, bl = lin(x & 255) * 1.35f + .006f; float[] e = light(p, c.f, (int) c.u, (int) c.v, ou); double on = e == null ? 0 : lights(c.part, c.f); if (e != null) { r *= .13f; g *= .08f; bl *= .08f; }
			metal = .045f; shine = 22;
			if (t < tb) { double pre = NanoRig.cl(1 - (tb - t) / .16); pre *= pre; float s = (float) pre; block(p, c.f, c.u - q, c.v - q, c.u + q, c.v + q, h4(0), h4(fin + .10 * pre), .05 * pre, r, g, bl, (e == null ? 0 : e[0] * (float) on) + s * .05f * (float) (c.n * 1.6), (e == null ? 0 : e[1] * (float) on) , (e == null ? 0 : e[2] * (float) on) ); continue; }
			double run = NanoRig.run(c, t), total = c.s + c.d; if (run >= total - 1.2) continue; double lift = NanoRig.sm((t - tb) / .10), gone = run / total; NanoRig.Cell at = c; double left = run;
			// first over the scales to the line, then down the line
			double[] a = null, d = null; int part = c.part, f = c.f; double u = c.u, v = c.v;
			while (left > 0 && at.parent >= 0) { NanoRig.Cell n = NanoRig.CELLS.get(at.parent); double st = Math.max(1e-6, at.d - n.d); if (left < st && n.f == at.f) { double k = left / st; u = at.u + (n.u - at.u) * k; v = at.v + (n.v - at.v) * k; part = at.part; f = at.f; left = 0; break; } left -= st; at = n; part = at.part; f = at.f; u = at.u; v = at.v; }
			double off = (c.n - .5) * .5, hgt = p.outer() + .30 + .45 * NanoRig.hash(c.id, 3, 1, 9); boolean onLine = false; double dirU = 0, dirV = 1;
			if (left > 0) { NanoRig.Step s = NanoRig.STEPS.get(at.step); double goal = s.s - left; onLine = true; NanoRig.Step n = s; int guard = 0; while (s.s > goal && s.next >= 0 && guard++ < 900) { n = s; s = NanoRig.STEPS.get(s.next); } double k = n == s ? 0 : NanoRig.cl((n.s - goal) / Math.max(1e-6, n.s - s.s)); NanoRig.Step w = s; if (n.f == s.f && n.part == s.part) { u = n.u + (s.u - n.u) * k; v = n.v + (s.v - n.v) * k; double l = Math.hypot(s.u - n.u, s.v - n.v); if (l > 1e-6) { dirU = (s.u - n.u) / l; dirV = (s.v - n.v) / l; } } else { u = s.u; v = s.v; } part = s.part; f = s.f; u += -dirV * off; v += dirU * off; }
			NanoRig.Part P = NanoRig.PARTS[part]; double size = q * (1 - .15 * lift) * (onLine ? .80 : 1) * (1 - .35 * gone), base = P.outer() + (hgt - p.outer()) * lift * (onLine ? 1 : .8) , th = .16; if (f == NanoRig.D && part == NanoRig.HEAD) continue;
			double hot = .25 + .5 * gone + .5 * Math.exp(-(t - tb) * 10); float ks = (float) lift; float gy = GREY0 + (GREY1 - GREY0) * (float) c.n; r = r * (1 - ks) + ks * gy * .95f; g = g * (1 - ks) + ks * gy; bl = bl * (1 - ks) + ks * gy * 1.12f; metal = .14f; float em = 0;
			block(P, f, u - size, v - size, u + size, v + size, h4(Math.max(0, base - th)), h4(base + .08), .05, r, g, bl, em, em * .05f, em * .03f);
		}
	}

	// ---------------------------------------------------------------- the chest unit
	/** A flat piece with n corners (x to the wearer's right, y) between two heights off the chest, its front face a little smaller. */
	void slab(double[][] pts, double lo, double hi, double bev, float r, float g, float b, float er, float eg, float eb) {
		int n = pts.length; double cx = 0, cy = 0; for (double[] p : pts) { cx += p[0] / n; cy += p[1] / n; } double[][] A = new double[n][], C = new double[n][];
		for (int i = 0; i < n; i++) { double dx = pts[i][0] - cx, dy = pts[i][1] - cy, l = Math.hypot(dx, dy), k = 1 - bev / l; A[i] = world(NanoRig.BODY, new double[] { pts[i][0], pts[i][1], -2 - lo }); C[i] = world(NanoRig.BODY, new double[] { cx + dx * k, cy + dy * k, -2 - hi }); }
		double[] m = world(NanoRig.BODY, new double[] { cx, cy, -2 - hi });
		for (int i = 0; i < n; i++) { int j = (i + 1) % n; quad(A[i], A[j], C[j], C[i], r * .8f, g * .8f, b * .8f, er * .3f, eg * .3f, eb * .3f); double[] mid = { (C[i][0] + C[j][0]) / 2, (C[i][1] + C[j][1]) / 2, (C[i][2] + C[j][2]) / 2 }; quad(m, C[i], mid, C[j], r, g, b, er, eg, eb); }
	}
	static double sq(double x) { return x * x; }
	static double[][] oct(double cx, double cy, double rx, double ry, double cut) { return new double[][] { { cx - rx + cut, cy + ry }, { cx + rx - cut, cy + ry }, { cx + rx, cy + ry - cut }, { cx + rx, cy - ry + cut }, { cx + rx - cut, cy - ry }, { cx - rx + cut, cy - ry }, { cx - rx, cy - ry + cut }, { cx - rx, cy + ry - cut } }; }
	void unit() {
		double open, lit, sink;
		if (!down) { double k = NanoRig.sm((t - NanoRig.WAKE) / .16); open = k; lit = .10 + .90 * k + .9 * Math.exp(-Math.pow((t - NanoRig.WAKE - .1) / .07, 2)) + .25 * Math.exp(-Math.pow((t - NanoRig.FRAME_END) / .12, 2)); sink = NanoRig.sm((t - NanoRig.PLATE0 - .12) / .42); }
		else { sink = 1 - NanoRig.sm((t - .5) / .4); double shut = NanoRig.sm((t - NanoRig.D_SHUT) / .16); open = 1 - shut; lit = 1 - .90 * NanoRig.sm((t - NanoRig.D_SHUT - .1) / .35) + .9 * Math.exp(-Math.pow((t - NanoRig.D_SHUT - .02) / .06, 2)); }
		if (sink >= 1) return; double y = 20.4, dn = sink * 1.35, bs = .22 - dn * .35; metal = .30f; shine = 26; float L = (float) lit;
		double jolt = !down ? -.10 * Math.exp(-Math.pow((t - NanoRig.TAP) / .035, 2)) : 0; bs += jolt;
		float d1 = .017f, d2 = .034f;
		// the glow under the lifted claws, the claws, the body, its raised spine, the reactor, the lower light
		if (open > .02) slab(oct(0, y, 1.62, 2.42, .85), bs, bs + .16 - dn * .2, .02, .1f, .02f, .02f, (float) (.9 * open), (float) (.07 * open), (float) (.05 * open));
		for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) { double o = .34 * open; double[][] c = { { sx * (.55 + o), y + sy * (2.62 + o) }, { sx * (1.12 + o), y + sy * (2.62 + o) }, { sx * (1.86 + o), y + sy * (1.80 + o) }, { sx * (1.86 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (.30 + o) }, { sx * (1.32 + o), y + sy * (1.35 + o) }, { sx * (.55 + o), y + sy * (2.05 + o) } }; slab(c, bs + .12 * open, bs + .42 + .16 * open - dn * .6, .10, .036f, .046f, .076f, 0, 0, 0); }
		slab(oct(0, y, 1.38, 2.18, .72), bs, bs + .62 - dn * .8, .14, d1, d1, d1 * 1.35f, 0, 0, 0);
		slab(new double[][] { { -.55, y + 2.0 }, { .55, y + 2.0 }, { .98, y + 1.55 }, { .98, y - .9 }, { .5, y - 1.98 }, { -.5, y - 1.98 }, { -.98, y - .9 }, { -.98, y + 1.55 } }, bs + .5 - dn * .6, bs + .82 - dn, .10, d2, d2 * 1.05f, d2 * 1.5f, 0, 0, 0);
		slab(oct(0, y + .55, .80, .80, .33), bs + .7 - dn * .9, bs + .97 - dn * 1.08, .05, .13f, .135f, .15f, .05f * L, 0, 0);
		metal = .04f;
		slab(oct(0, y + .55, .60, .60, .25), bs + .8 - dn, bs + 1.03 - dn * 1.12, .06, .10f, .01f, .01f, 1.05f * L, .055f * L, .045f * L);
		slab(oct(0, y + .55, .26, .26, .11), bs + .9 - dn, bs + 1.09 - dn * 1.15, .04, .2f, .1f, .1f, 1.3f * L, .42f * L, .32f * L);
		slab(new double[][] { { -.34, y - 1.02 }, { .34, y - 1.02 }, { .22, y - 1.52 }, { -.22, y - 1.52 } }, bs + .7 - dn * .9, bs + .93 - dn * 1.05, .05, .10f, .01f, .01f, .95f * L, .05f * L, .04f * L);
	}

	// ---------------------------------------------------------------- putting a frame together
	byte[] render(double time, boolean dn, double[] cam) {
		t = time; down = dn; Arrays.fill(z, 0); Arrays.fill(col, 0); Arrays.fill(emi, 0); pose(); camera(new double[] { cam[0], cam[1], cam[2] }, cam[3], cam[4], cam[5], cam[6]); shadows();
		boolean clean = down && t >= NanoRig.D_LINES + NanoRig.D_LINES_LEN;
		skinLayer(); if (!clean) lines(); if (Boolean.getBoolean("old")) scales(); else NanoUndersuit.draw(t, down, false, -1, new NanoUndersuit.Sink() { public boolean away(int p, int f) { return false; } public void quad(int p, int f, double u0, double v0, double h0, double u1, double v1, double h1, double u2, double v2, double h2, double u3, double v3, double h3, float r, float g, float b, float er, float me) { metal = me; shine = 18; NanoRig.Part q = NanoRig.PARTS[p]; NanoFilm.this.quad(wp(q, f, u0, v0, h0), wp(q, f, u1, v1, h1), wp(q, f, u2, v2, h2), wp(q, f, u3, v3, h3), r, g, b, er, er * .06f, er * .04f); } }); if (down) breaking(); else plates(); unit();
		return finish();
	}
	byte[] finish() {
		// bloom: the light alone, at a quarter size, blurred tight and wide
		int q = 4, bw = w / q, bh = h / q; float[] s = new float[bw * bh * 3]; for (int y = 0; y < bh * q; y++) for (int x = 0; x < bw * q; x++) { int i = (y * w + x) * 3, o = (y / q * bw + x / q) * 3; for (int k = 0; k < 3; k++) s[o + k] += emi[i + k] / (q * q); }
		float[] b1 = blur(s, bw, bh, 2, 2), b2 = blur(s, bw, bh, 9, 3);
		// one ripple of the cloak: a ring running out from the chest, in it the room shows bent through the suit
		double ck = down ? -1 : (t - NanoRig.CLOAK0) / NanoRig.CLOAK, cy = ck >= 0 && ck <= 1 ? -2 + 38 * ck : -99;
		byte[] out = new byte[W * H * 3]; float[] bg = new float[3]; float inv = 1f / (SS * SS);
		int bgAt = -1; for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			float r = 0, g = 0, b = 0;
			for (int a = 0; a < SS; a++) for (int c = 0; c < SS; c++) { int sx = x * SS + a, sy = y * SS + c, i = sy * w + sx; if (z[i] == 0) { if (c == 0 || bgAt != y * W + x) { room(sx, sy, bg); bgAt = y * W + x; } r += bg[0]; g += bg[1]; b += bg[2]; } else { float R = col[i * 3] + emi[i * 3], G = col[i * 3 + 1] + emi[i * 3 + 1], B = col[i * 3 + 2] + emi[i * 3 + 2];
				if (cy > -50) { double d = (wy[i] - cy) / 4.6, m = d > 1 || d < -1 ? 0 : 1 - d * d; m = NanoRig.sm(m * 1.25) * .9; if (m > 0) { bgAt = -1; double off = Math.sin(d * 9 + sx * .01) * 26 * m; room(sx + off, sy - off * .8, bg); float ed = (float) (Math.exp(-Math.pow((Math.abs(d) - .86) / .07, 2)) * .17), mm = (float) m; R = R * (1 - mm) + bg[0] * mm * .92f + ed; G = G * (1 - mm) + bg[1] * mm * .92f + ed * .12f; B = B * (1 - mm) + bg[2] * mm * .95f + ed * .12f; } }
				r += R; g += G; b += B; } }
			r *= inv; g *= inv; b *= inv; float fx = (x * SS) / (float) q - .25f, fy = (y * SS) / (float) q - .25f; for (int k = 0; k < 3; k++) { float gl = samp(b1, bw, bh, fx, fy, k) * .38f + samp(b2, bw, bh, fx, fy, k) * .46f; if (k == 0) r += gl; else if (k == 1) g += gl; else b += gl; }
			double vg = 1 - .28 * ((x - W / 2.) * (x - W / 2.) / (W * W / 4.) * .6 + (y - H / 2.) * (y - H / 2.) / (H * H / 4.) * .4); float dt = (float) ((NanoRig.hash(x, y, 5, 1) - .5) / 255.); int o = (y * W + x) * 3; out[o] = tone(r * vg, dt); out[o + 1] = tone(g * vg, dt); out[o + 2] = tone(b * vg, dt);
		}
		return out;
	}
	static final float[] GAMMA = new float[8192]; static { for (int i = 0; i < 8192; i++) { double q = (i + .5) / 5000; GAMMA[i] = (float) Math.pow(q * q, 1 / 2.2); } }
	static byte tone(double v, float d) { v = Math.max(0, v * 1.25 - .0065); v = v * (1 + v * .10) / (1 + v * .30); int i = Math.round((GAMMA[Math.min(8191, (int) (Math.sqrt(v) * 5000))] + d) * 255); return (byte) Math.max(0, Math.min(255, i)); }
	static float samp(float[] a, int w, int h, float x, float y, int k) { int x0 = Math.max(0, Math.min(w - 2, (int) x)), y0 = Math.max(0, Math.min(h - 2, (int) y)); float fx = Math.max(0, Math.min(1, x - x0)), fy = Math.max(0, Math.min(1, y - y0)); int i = (y0 * w + x0) * 3 + k; return (a[i] * (1 - fx) + a[i + 3] * fx) * (1 - fy) + (a[i + w * 3] * (1 - fx) + a[i + w * 3 + 3] * fx) * fy; }
	static float[] blur(float[] s, int w, int h, int R, int times) { float[] a = s; for (int n = 0; n < times; n++) { float[] o = new float[a.length], p = new float[a.length]; float d = 1f / (2 * R + 1); for (int y = 0; y < h; y++) for (int k = 0; k < 3; k++) { float v = 0; for (int x = -R; x < w; x++) { if (x + R < w) v += a[(y * w + x + R) * 3 + k]; if (x - R - 1 >= 0) v -= a[(y * w + x - R - 1) * 3 + k]; if (x >= 0) o[(y * w + x) * 3 + k] = v * d; } } for (int x = 0; x < w; x++) for (int k = 0; k < 3; k++) { float v = 0; for (int y = -R; y < h; y++) { if (y + R < h) v += o[((y + R) * w + x) * 3 + k]; if (y - R - 1 >= 0) v -= o[((y - R - 1) * w + x) * 3 + k]; if (y >= 0) p[(y * w + x) * 3 + k] = v * d; } } a = p; } return a; }

	/** x, y, z looked at; yaw, pitch, distance, field of view. */
	static double[] cam(String n, double t) { double d = Math.toRadians(1), k = t * 1.6; return switch (n) {
		case "front" -> new double[] { 0, 16.3, 0, (30 - k * 1.6) * d, 9 * d, 74, 30 * d };
		case "left" -> new double[] { 0, 16.3, 0, (-34 + k * 1.6) * d, 9 * d, 74, 30 * d };
		case "back" -> new double[] { 0, 16.3, 0, (180 + 34 - k * 1.6) * d, 12 * d, 74, 30 * d };
		case "side" -> new double[] { 0, 16.3, 0, 92 * d, 9 * d, 74, 30 * d };
		case "chest" -> new double[] { 0, 19.5, -2, 18 * d, 6 * d, 32, 26 * d };
		case "arm" -> new double[] { 6, 16.5, 0, 62 * d, 6 * d, 40, 24 * d };
		case "head" -> new double[] { 0, 27.5, 0, 32 * d, 4 * d, 34, 24 * d };
		case "far" -> new double[] { 0, 16.3, 0, 28 * d, 14 * d, 74, 70 * d };
		case "close" -> new double[] { .3, 23.2, 0, (24 - k * 1.8) * d, 4 * d, 47, 26 * d };
		case "unit" -> new double[] { 0, 20.4, -2, 26 * d, 6 * d, 26, 24 * d };
		default -> throw new IllegalArgumentException(n); }; }

	public static void main(String[] a) throws Exception {
		suit = ImageIO.read(new File(a[1], "mark_12.png")); glow = ImageIO.read(new File(a[1], "mark_12_glowmask.png")); skin = ImageIO.read(new File(a[2]));
		boolean dn = a[4].equals("down");
		if (a[0].equals("still")) {
			int n = a.length - 6, cols = Math.min(n, 4), rows = (n + cols - 1) / cols, cw = n == 1 ? 0 : a[5].startsWith("close") ? 200 : 380; int iw = W - 2 * cw; BufferedImage o = new BufferedImage(iw * cols, H * rows, 1);
			java.util.stream.IntStream.range(0, n).parallel().forEach(i -> { double t = Double.parseDouble(a[6 + i]); byte[] b = new NanoFilm().render(t, dn, cam(a[5], t)); synchronized (o) { for (int y = 0; y < H; y++) for (int x = 0; x < iw; x++) { int p = (y * W + x + cw) * 3; o.setRGB(i % cols * iw + x, i / cols * H + y, (b[p] & 255) << 16 | (b[p + 1] & 255) << 8 | b[p + 2] & 255); } } });
			ImageIO.write(o, a[3].endsWith("jpg") ? "jpg" : "png", new File(a[3])); return;
		}
		double t0 = Double.parseDouble(a[6]), t1 = Double.parseDouble(a[7]), slow = Double.parseDouble(a[8]); int n = (int) Math.round((t1 - t0) * slow * 60), th = Integer.getInteger("threads", 8);
		ExecutorService ex = Executors.newFixedThreadPool(th); ThreadLocal<NanoFilm> f = ThreadLocal.withInitial(NanoFilm::new); ArrayDeque<Future<byte[]>> q = new ArrayDeque<>();
		try (OutputStream o = new BufferedOutputStream(a[3].equals("-") ? System.out : new FileOutputStream(a[3]), 1 << 22)) { for (int i = 0; i < n || !q.isEmpty();) { while (i < n && q.size() < th * 2) { double t = t0 + i++ / (60 * slow); q.add(ex.submit(() -> f.get().render(t, dn, cam(a[5], t)))); } o.write(q.poll().get()); } } ex.shutdown();
	}
}
