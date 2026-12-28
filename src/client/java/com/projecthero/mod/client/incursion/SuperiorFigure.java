package com.projecthero.mod.client.incursion;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Superior Spider-Man as the user approved him in the previews: his skin and nothing else on the body, elbows and knees that bend
 * without a gap, and four glossy red spider arms. Everything is worked out around his feet ({@link #solve}), in blocks and along the world's axes,
 * and drawn with a pose that stands there. The arms also hang on any other body ({@link #arms} with that body's matrix).
 */
final class SuperiorFigure {
	static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/superior_spider_man.png"), ARM = ProjectHeroMod.id("textures/entity/superior_arm.png");
	private static final float PX = .9375f / 16;

	/** A lamp that only shines on him: colour {r, g, b}, falling to nothing at {@code r}. */
	record Lamp(Vector3f p, float r, float cr, float cg, float cb) {
	}

	final Matrix4f body = new Matrix4f(), head = new Matrix4f();
	final Vector3f rh = new Vector3f(), lh = new Vector3f(), re = new Vector3f(), le = new Vector3f(), rk = new Vector3f(), lk = new Vector3f(), rf = new Vector3f(), lf = new Vector3f(), face = new Vector3f(), neck = new Vector3f();
	private Limb legR, legL, armR, armL;
	/** Where the arms' points are, as last drawn. */
	final Vector3f[] points = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };
	Lamp[] lamps;
	/** The light that comes from everywhere, with {@link #lamps}. */
	private float ar, ag, ab;
	private int light, overlay = OverlayTexture.NO_OVERLAY, alpha = 255;
	private VertexConsumer out;
	private PoseStack.Pose pose;

	/** A limb with a joint: a tube of skin that is bent, so there is no gap. */
	private static final class Limb {
		static final float E = 1.7f;
		final Matrix4f m = new Matrix4f();
		final float s, h, off, a, y0;
		float pa, pb, da, db;
		// the row in hand
		float ry, c, q, ra, rb;

		Limb(Matrix4f m0, Vector3f up, Vector3f low, float s, float y0, Vector3f z0) {
			this.s = s;
			this.y0 = y0;
			h = y0 + 6;
			off = -s * 1.1f;
			Vector3f y = new Vector3f(up).normalize(), l = new Vector3f(low).normalize(), p = new Vector3f(l).sub(new Vector3f(y).mul(l.dot(y))).mul(s), z = new Vector3f(z0).sub(new Vector3f(y).mul(z0.dot(y))).mul(.06f).add(p);
			z = z.lengthSquared() < 1e-8f ? new Vector3f(y).cross(1, 0, 0).normalize() : z.normalize();
			Vector3f x = new Vector3f(y).cross(z);
			a = (float) Math.acos(Mth.clamp(y.dot(l), -1, 1));
			m.set(m0).mul(new Matrix4f(new Matrix3f(x, y, z)));
			row(h);
			pa = ra;
			pb = rb;
			da = Mth.cos(a / 2);
			db = Mth.sin(a / 2) * s;
		}

		private float turn(float y) {
			float u = Hex.clamp((y - h + E) / (2 * E));
			return a * u * u * (3 - 2 * u);
		}

		void row(float y) {
			ry = y;
			float t = turn(y);
			c = Mth.cos(t);
			q = Mth.sin(t) * s;
			float x = Math.min(y, h - E), z = 0, from = h - E, st = Math.max(0, Math.min(y, h + E) - from) / 12;
			for (int i = 0; i < 12 && st > 0; i++) {
				float w = turn(from + (i + .5f) * st);
				x += Mth.cos(w) * st;
				z += Mth.sin(w) * st;
			}
			if (y > h + E) {
				x += Mth.cos(a) * (y - h - E);
				z += Mth.sin(a) * (y - h - E);
			}
			ra = x;
			rb = z * s;
		}

		Vector3f at(float x, float z) {
			float w = z - off, yy = ra - q * w, zz = off + rb + c * w, g = (yy - pa) * da + (zz - off - pb) * db;
			if (ry < h ? g > 0 : g < 0) {
				yy -= g * da;
				zz -= g * db;
			}
			return m.transformPosition(new Vector3f(x, yy, zz));
		}

		Vector3f at(float x, float y, float z) {
			row(y);
			return at(x, z);
		}
	}

	private static Matrix4f euler(float x, float y, float z) {
		return new Matrix4f().rotationZYX(z, y, x);
	}

	private static Vector3f model(float[] v) {
		return new Vector3f(-v[0], -v[1], -v[2]).normalize();
	}

	private static Limb limb(Matrix4f m0, float[] up, float[] low, boolean own, float s, float y0) {
		if (own) {
			Matrix3f back = new Matrix3f(m0).transpose();
			return new Limb(m0, back.transform(model(up)), back.transform(model(low)), s, y0, back.transform(new Vector3f(0, 0, 1)));
		}
		return new Limb(m0, model(up), model(low), s, y0, ScenePose.limb(up).transform(new Vector3f(0, 0, 1)));
	}

	/** {@code yaw} as the game counts it; {@code air}: the lower foot isn't put on the ground. */
	void solve(BentPose p, float yaw, float scale, boolean air) {
		float k = PX * scale;
		Matrix4f hip = new Matrix4f().translation(0, 12, 0).mul(euler(0, p.turn, 0)).mul(euler(p.pitch, 0, p.roll));
		Matrix4f t = new Matrix4f(hip).mul(euler(0, p.tw, 0)).mul(euler(p.bend, 0, p.side)).translate(0, -12, 0), hd = new Matrix4f(t).mul(euler(-p.hd[0], p.hd[1], p.hd[2]));
		legR = limb(new Matrix4f(hip).translate(-1.9f, 0, 0), p.rl, p.lower(2), p.own, 1, 0);
		legL = limb(new Matrix4f(hip).translate(1.9f, 0, 0), p.ll, p.lower(3), p.own, 1, 0);
		armR = limb(new Matrix4f(t).translate(-5, 2, 0), p.ra, p.lower(0), p.own, -1, -2);
		armL = limb(new Matrix4f(t).translate(5, 2, 0), p.la, p.lower(1), p.own, -1, -2);
		float low = -99;
		for (Limb l : new Limb[] { legR, legL }) {
			for (int y = 6; y <= 12; y += 6) {
				l.row(y);
				for (int i = 0; i < 4; i++) {
					low = Math.max(low, l.at(i % 2 == 0 ? -2 : 2, i < 2 ? -2 : 2).y);
				}
			}
		}
		float dy = air ? 0 : 24 - low;
		Matrix4f m = new Matrix4f().translation(0, p.up, 0).rotateY(Mth.PI - yaw * Mth.DEG_TO_RAD).translate(0, (24 - dy) * k, 0).scale(-k, -k, k);
		for (Limb l : new Limb[] { legR, legL, armR, armL }) {
			l.m.mulLocal(m);
		}
		body.set(m).mul(t);
		head.set(m).mul(hd);
		rh.set(armR.at(-1, 9.5f, 0));
		lh.set(armL.at(1, 9.5f, 0));
		re.set(armR.at(-1, 4, 0));
		le.set(armL.at(1, 4, 0));
		rf.set(legR.at(0, 12, 0));
		lf.set(legL.at(0, 12, 0));
		rk.set(legR.at(0, 6, 0));
		lk.set(legL.at(0, 6, 0));
		head.transformPosition(face.set(0, -4, 0));
		body.transformPosition(neck.set(0, 0, 0));
	}

	/** Before anything is drawn. */
	SuperiorFigure to(VertexConsumer out, PoseStack.Pose pose, int light, int overlay, float alpha) {
		this.out = out;
		this.pose = pose;
		this.light = light;
		this.overlay = overlay;
		this.alpha = Math.round(255 * alpha);
		return this;
	}

	void ambient(float r, float g, float b) {
		ar = r;
		ag = g;
		ab = b;
	}

	private static float shown(float v) {
		return v >= 1 ? 1 : (float) Math.pow(v, .4545);
	}

	private void put(float x, float y, float z, float u, float v, float nx, float ny, float nz, float r, float g, float b) {
		if (lamps != null) {
			float lr = ar, lg = ag, lb = ab;
			for (Lamp l : lamps) {
				float dx = l.p.x - x, dy = l.p.y - y, dz = l.p.z - z, d = Mth.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4f, q = 1 - d / l.r;
				if (q > 0) {
					float w = q * q * (.12f + .88f * Math.max(0, (dx * nx + dy * ny + dz * nz) / d));
					lr += l.cr * w;
					lg += l.cg * w;
					lb += l.cb * w;
				}
			}
			r *= shown(lr);
			g *= shown(lg);
			b *= shown(lb);
			nx = 0; // the lamps say it all
			ny = 1;
			nz = 0;
		}
		out.addVertex(pose, x, y, z).setColor((int) (255 * r), (int) (255 * g), (int) (255 * b), alpha).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
	}

	// ================================================================ the body

	private void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float ua, float va, float ub, float vb, float uc, float vc, float ud, float vd) {
		Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
		if (n.lengthSquared() < 1e-14f) {
			return;
		}
		n.normalize();
		put(a.x, a.y, a.z, ua / 64, va / 64, n.x, n.y, n.z, 1, 1, 1);
		put(b.x, b.y, b.z, ub / 64, vb / 64, n.x, n.y, n.z, 1, 1, 1);
		put(c.x, c.y, c.z, uc / 64, vc / 64, n.x, n.y, n.z, 1, 1, 1);
		put(d.x, d.y, d.z, ud / 64, vd / 64, n.x, n.y, n.z, 1, 1, 1);
	}

	private static Vector3f p(Matrix4f m, float x, float y, float z) {
		return m.transformPosition(new Vector3f(x, y, z));
	}

	/** A box as the game lays its skin out. */
	private void box(Matrix4f m, float u, float v, float x, float y, float z, float w, float h, float d, float f) {
		float a = x - f, b = y - f, c = z - f, e = x + w + f, g = y + h + f, i = z + d + f;
		quad(p(m, e, b, c), p(m, a, b, c), p(m, a, g, c), p(m, e, g, c), u + d + w, v + d, u + d, v + d, u + d, v + d + h, u + d + w, v + d + h); // front
		quad(p(m, a, b, i), p(m, e, b, i), p(m, e, g, i), p(m, a, g, i), u + d * 2 + w * 2, v + d, u + d * 2 + w, v + d, u + d * 2 + w, v + d + h, u + d * 2 + w * 2, v + d + h); // back
		quad(p(m, a, b, c), p(m, a, b, i), p(m, a, g, i), p(m, a, g, c), u + d, v + d, u, v + d, u, v + d + h, u + d, v + d + h); // his right
		quad(p(m, e, b, i), p(m, e, b, c), p(m, e, g, c), p(m, e, g, i), u + d * 2 + w, v + d, u + d + w, v + d, u + d + w, v + d + h, u + d * 2 + w, v + d + h); // his left
		quad(p(m, e, b, i), p(m, a, b, i), p(m, a, b, c), p(m, e, b, c), u + d + w, v, u + d, v, u + d, v + d, u + d + w, v + d); // top
		quad(p(m, e, g, c), p(m, a, g, c), p(m, a, g, i), p(m, e, g, i), u + d + w * 2, v, u + d + w, v, u + d + w, v + d, u + d + w * 2, v + d); // below
	}

	private void limb(Limb b, float u, float v, float x0, float f) {
		float a0 = x0 - f, a1 = x0 + 4 + f, z0 = -2 - f, z1 = 2 + f;
		float[] ys = new float[24];
		int n = 0;
		ys[n++] = b.y0 - f;
		for (int y = 1; y < 12; y++) {
			float at = b.y0 + y;
			if (b.a > .05f && Math.abs(at - b.h) <= Limb.E + .1f) {
				ys[n++] = at - .5f;
				ys[n++] = at;
			} else if (y % 3 == 0 || Math.abs(at - b.h) <= 3) {
				ys[n++] = at;
			}
		}
		ys[n++] = b.y0 + 12 + f;
		float e = .02f;
		Vector3f[] last = null;
		for (int i = 0; i < n; i++) {
			b.row(ys[i]);
			Vector3f[] now = { b.at(a0, z1), b.at(a0, z0), b.at(a1, z0), b.at(a1, z1) };
			if (last != null) {
				float va = v + 4 + Mth.clamp(ys[i - 1] - b.y0, 0, 12) + e, vb = v + 4 + Mth.clamp(ys[i] - b.y0, 0, 12) - e;
				for (int c = 0; c < 4; c++) {
					float ua = u + 4 * c + e, ub = u + 4 * c + 4 - e;
					quad(last[c], now[c], now[(c + 1) % 4], last[(c + 1) % 4], ua, va, ua, vb, ub, vb, ub, va);
				}
			} else {
				quad(now[0], now[1], now[2], now[3], u + 4 + e, v + e, u + 4 + e, v + 4 - e, u + 8 - e, v + 4 - e, u + 8 - e, v + e);
			}
			last = now;
		}
		quad(last[1], last[0], last[3], last[2], u + 8 + e, v + 4 - e, u + 8 + e, v + e, u + 12 - e, v + e, u + 12 - e, v + 4 - e);
	}

	void drawBody() {
		drawHead();
		box(body, 16, 16, -4, 0, -2, 8, 12, 4, 0);
		box(body, 16, 32, -4, 0, -2, 8, 12, 4, .25f);
		Limb[] l = { legR, legL, armR, armL };
		int[][] uv = { { 0, 16, 0, 32 }, { 16, 48, 0, 48 }, { 40, 16, 40, 32 }, { 32, 48, 48, 48 } };
		float[] x = { -2, -2, -3, -1 };
		for (int i = 0; i < 4; i++) {
			limb(l[i], uv[i][0], uv[i][1], x[i], 0);
			limb(l[i], uv[i][2], uv[i][3], x[i], .24f);
		}
	}

	private void drawHead() {
		box(head, 0, 0, -4, -8, -4, 8, 8, 8, 0);
		box(head, 32, 0, -4, -8, -4, 8, 8, 8, .5f);
	}

	// ================================================================ the four arms

	private static final float[][] OCT = { { 1, .46f }, { .46f, 1 }, { -.46f, 1 }, { -1, .46f }, { -1, -.46f }, { -.46f, -1 }, { .46f, -1 }, { 1, -.46f } };
	private static final float[][] BONE = { { 0, .72f, .8f }, { .05f, .8f, 1.02f }, { .12f, .86f, 1.3f }, { .2f, .78f, 1 }, { .34f, .66f, .74f }, { .6f, .6f, .68f }, { .76f, .72f, .84f }, { .87f, .84f, 1.32f }, { .95f, .8f, 1.1f }, { 1, .72f, .84f } },
			BLADE = { { 0, .62f, .8f }, { .05f, .8f, 1.3f }, { .12f, .8f, 1.85f }, { .2f, .7f, 1.45f }, { .5f, .48f, 1.02f }, { .8f, .25f, .55f }, { 1, .012f, .014f } };
	/** The joints when the arms are out, in pixels of the body: to the side, down, back. */
	private static final float[][][] REACH = { { { 1.9f, 2.4f, 2.4f }, { 8, -2.5f, 8 }, { 16.5f, -16, 5.5f }, { 23, -6, 0 }, { 18, 12, -8 } }, { { 1.9f, 7.2f, 2.4f }, { 10, 6, 8 }, { 21, -3.5f, 5.5f }, { 27, 7, .5f }, { 20.5f, 25, -7 } } };
	private static final float[][][] FOLD = { { { .72f, -.5f, .5f }, { -.12f, 1, .12f }, { -.2f, -1, .3f }, { -.05f, 1, .1f } }, { { .8f, .1f, .5f }, { -.1f, 1, .3f }, { -.25f, -1, .3f }, { 0, 1, .15f } } };
	private static final float[][] CHEEK = { { .2f, .95f }, { .24f, .9f }, { .24f, .8f }, { .2f, .55f }, { .03f, .05f } }, SPIKE = { { .62f, .5f }, { .74f, .62f }, { .72f, .6f }, { .44f, .38f }, { .13f, .12f }, { .01f, .01f } },
			BARB = { { .5f, .7f }, { .42f, .55f }, { .3f, .38f }, { .16f, .2f }, { .01f, .01f } };

	private static Vector3f add(Vector3f a, Vector3f d, float k) {
		return new Vector3f(a).add(d.x * k, d.y * k, d.z * k);
	}

	private static Vector3f dir(Vector3f a, Vector3f b) {
		Vector3f d = new Vector3f(b).sub(a);
		return d.lengthSquared() < 1e-12f ? d.set(0, 1, 0) : d.normalize();
	}

	private static Vector3f[] curve(Vector3f a, Vector3f b, Vector3f bow, float k, int n) {
		Vector3f[] p = new Vector3f[n + 1];
		for (int i = 0; i <= n; i++) {
			float u = i / (float) n;
			p[i] = new Vector3f(a).lerp(b, u).add(bow.x * k * 4 * u * (1 - u), bow.y * k * 4 * u * (1 - u), bow.z * k * 4 * u * (1 - u));
		}
		return p;
	}

	private static float[][] keyed(float[][] k, int n, float w) {
		float[][] r = new float[n + 1][];
		for (int i = 0; i <= n; i++) {
			float u = i / (float) n;
			int j = 1;
			while (j < k.length - 1 && u > k[j][0]) {
				j++;
			}
			float q = Hex.clamp((u - k[j - 1][0]) / (k[j][0] - k[j - 1][0])), s = Mth.lerp(.25f, q, q * q * (3 - 2 * q));
			r[i] = new float[] { Mth.lerp(s, k[j - 1][1], k[j][1]) * w, Mth.lerp(s, k[j - 1][2], k[j][2]) * w };
		}
		return r;
	}

	private static float[][] times(float[][] a, float w) {
		float[][] r = new float[a.length][];
		for (int i = 0; i < a.length; i++) {
			r[i] = new float[] { a[i][0] * w, a[i][1] * w };
		}
		return r;
	}

	/** A bevelled bar along {@code c}, half as wide as {@code r} says: across, and in the plane of the arm. */
	private void loft(Vector3f[] c, float[][] r, Vector3f side, int col, float v0, float vlen) {
		int n = c.length;
		float[][][] ring = new float[n][8][], nrm = new float[n][8][];
		float[] run = new float[n];
		Vector3f x = new Vector3f(), y = new Vector3f(), t = new Vector3f();
		for (int i = 0; i < n; i++) {
			t.set(c[Math.min(n - 1, i + 1)]).sub(c[Math.max(0, i - 1)]);
			t.mul(1 / Math.max(1e-6f, t.length()));
			x.set(side).sub(t.x * side.dot(t), t.y * side.dot(t), t.z * side.dot(t));
			x.mul(1 / Math.max(1e-6f, x.length()));
			t.cross(x, y);
			run[i] = i == 0 ? 0 : run[i - 1] + c[i].distance(c[i - 1]);
			float ra = r[i][0], rb = r[i][1], ia = 1 / Math.max(1e-3f, ra), ib = 1 / Math.max(1e-3f, rb);
			for (int j = 0; j < 8; j++) {
				float a = OCT[j][0] * ra, b = OCT[j][1] * rb, p = (OCT[j][0] + OCT[(j + 1) % 8][0]) * ia, q = (OCT[j][1] + OCT[(j + 1) % 8][1]) * ib, l = 1 / Mth.sqrt(p * p + q * q);
				ring[i][j] = new float[] { c[i].x + x.x * a + y.x * b, c[i].y + x.y * a + y.y * b, c[i].z + x.z * a + y.z * b };
				nrm[i][j] = new float[] { (x.x * p + y.x * q) * l, (x.y * p + y.y * q) * l, (x.z * p + y.z * q) * l };
			}
		}
		float all = Math.max(1e-6f, run[n - 1]);
		for (int i = 0; i < n - 1; i++) {
			float va = (v0 + run[i] / all * vlen) / 128, vb = (v0 + run[i + 1] / all * vlen) / 128;
			for (int j = 0; j < 8; j++) {
				int k = (j + 1) % 8;
				float ua = (col + j * 2 + .05f) / 128, ub = (col + j * 2 + 1.95f) / 128;
				shiny(ring[i][j], ua, va, nrm[i][j]);
				shiny(ring[i + 1][j], ua, vb, nrm[i + 1][j]);
				shiny(ring[i + 1][k], ub, vb, nrm[i + 1][j]);
				shiny(ring[i][k], ub, va, nrm[i][j]);
			}
		}
	}

	/** Lacquer: a bright streak where it faces up and a little to one side. */
	private void shiny(float[] p, float u, float v, float[] n) {
		float h = Math.max(0, (n[0] * .35f + up * n[1] * .8f + n[2] * .48f)), k = .76f + .24f * h * h * h * h;
		put(p[0], p[1], p[2], u, v, n[0], n[1], n[2], k, k, k);
	}

	/** Which way is up where the arms are drawn (-1 in a model that stands on its head). */
	private float up = 1;

	/** A ball with a dark pin through it. */
	private void ball(Vector3f p, float r, Vector3f side) {
		Vector3f t = new Vector3f(Math.abs(side.y) > .95f ? 1 : 0, Math.abs(side.y) > .95f ? 0 : 1, 0).cross(side).normalize();
		int n = 5;
		Vector3f[] c = new Vector3f[n + 1];
		float[][] w = new float[n + 1][];
		for (int i = 0; i <= n; i++) {
			float q = -1.45f + 2.9f * i / n;
			c[i] = add(p, t, Mth.sin(q) * r);
			w[i] = new float[] { Mth.cos(q) * r, Mth.cos(q) * r };
		}
		loft(c, w, side, 32, 0, 14);
		loft(new Vector3f[] { add(p, side, -1.22f * r), add(p, side, -1.1f * r), add(p, side, 1.1f * r), add(p, side, 1.22f * r) }, new float[][] { { .38f * r, .38f * r }, { .58f * r, .58f * r }, { .58f * r, .58f * r }, { .38f * r, .38f * r } }, t, 48, 0, 8);
	}

	private void fork(Vector3f at, Vector3f dr, float sign, float w, float sc, Vector3f side) {
		for (int q = -1; q <= 1; q += 2) {
			Vector3f o = add(at, side, q * .82f * w * sc);
			loft(curve(add(o, dr, sign * -1.5f * w), add(o, dr, sign * .85f * w), side, 0, 4), times(CHEEK, w * sc), side, 0, 14, 10);
		}
	}

	/**
	 * @param m    the body they hang on: pixels of a player model, its origin between the shoulders
	 * @param open how far each is out, 0..1: right top, left top, right low, left low
	 * @param tips where each point should be ({@code null} = where it hangs), as far as {@code reach} says
	 */
	void arms(Matrix4f m, float[] open, Vector3f[] tips, float reach, float secs, boolean upsideDown) {
		up = upsideDown ? -1 : 1;
		float k = m.transformDirection(new Vector3f(1, 0, 0)).length();
		for (int i = 0; i < 4; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			float[][] q = REACH[i >> 1], fo = FOLD[i >> 1];
			Vector3f[] j = new Vector3f[5];
			j[0] = m.transformPosition(new Vector3f(s * q[0][0], q[0][1], q[0][2]));
			if (open[i] <= .002f) {
				points[i].set(j[0]);
				continue;
			}
			float grow = Hex.smooth(0, .4f, open[i]), size = .12f + .88f * grow, sum = 0;
			float[] len = new float[4];
			for (int b = 0; b < 4; b++) {
				float u = Hex.smooth(b * .13f, b * .13f + .6f, open[i]), l = Mth.sqrt(sq(q[b + 1][0] - q[b][0]) + sq(q[b + 1][1] - q[b][1]) + sq(q[b + 1][2] - q[b][2])), sway = .035f * u * (b + 1), arc = Mth.sin(u * Mth.PI) * .7f;
				float[] fold = fo[b];
				float fl = Mth.sqrt(sq(fold[0]) + sq(fold[1]) + sq(fold[2]));
				Vector3f d = new Vector3f();
				for (int c = 0; c < 3; c++) {
					d.setComponent(c, Mth.lerp(u, fold[c] / fl, (q[b + 1][c] - q[b][c]) / l) + (c == 0 ? .5f : c == 2 ? .9f : 0) * arc + Hex.n1(secs * .8 + i * 5, b + c * 9) * sway);
				}
				d.normalize();
				d.x *= s;
				len[b] = l * size * k;
				sum += len[b];
				j[b + 1] = m.transformDirection(d).mul(l * size).add(j[b]);
			}
			Vector3f goal = tips == null ? null : tips[i];
			if (goal != null && reach > 0) {
				Vector3f g = new Vector3f(j[4]).lerp(goal, reach), a = new Vector3f(j[0]);
				float st = Math.max(1, g.distance(a) / sum * 1.01f);
				for (int it = 0; it < 12; it++) {
					j[4].set(g);
					for (int b = 3; b > 0; b--) {
						j[b] = add(j[b + 1], dir(j[b + 1], j[b]), len[b] * st);
					}
					j[0].set(a);
					for (int b = 0; b < 4; b++) {
						j[b + 1] = add(j[b], dir(j[b], j[b + 1]), len[b] * st);
					}
				}
			}
			points[i].set(j[4]);
			Vector3f back = m.transformDirection(new Vector3f(0, 0, 1)).normalize(), side = new Vector3f(j[2]).sub(j[1]).cross(new Vector3f(j[3]).sub(j[2]));
			side = side.lengthSquared() < 1e-9f ? new Vector3f(back) : side.normalize();
			if (side.dot(back) < 0) {
				side.negate();
			}
			float w = 1.12f * k * size;
			Vector3f cen = new Vector3f(j[1]).lerp(j[3], .5f);
			bone(j[0], j[1], .86f, .25f, w, k, cen, side);
			bone(j[1], j[2], 1, .7f, w, k, cen, side);
			bone(j[2], j[3], .94f, .45f, w, k, cen, side);
			Vector3f[] d = { dir(j[0], j[1]), dir(j[1], j[2]), dir(j[2], j[3]), dir(j[3], j[4]) };
			Vector3f away = new Vector3f(j[3]).lerp(j[4], .5f).sub(j[1]), out = add(away, d[3], -away.dot(d[3]));
			out = out.lengthSquared() < 1e-10f ? new Vector3f(side) : out.normalize();
			loft(curve(add(j[3], d[3], .95f * w), j[4], out, 1.5f * k, 12), keyed(BLADE, 12, w), side, 16, 0, 38);
			fork(j[1], d[0], 1, w, .92f, side);
			fork(j[1], d[1], -1, w, 1.02f, side);
			fork(j[2], d[1], 1, w, 1, side);
			fork(j[2], d[2], -1, w, .9f, side);
			fork(j[3], d[2], 1, w, .92f, side);
			fork(j[3], d[3], -1, w, 1, side);
			fork(j[0], d[0], -1, w, .9f, side);
			spike(j, d, 2, 4.6f, 1.05f, w, k, side);
			spike(j, d, 1, 2.4f, .8f, w, k, side);
			spike(j, d, 3, 2.7f, .85f, w, k, side);
			Vector3f f = dir(d[3], d[2]);
			loft(curve(add(add(j[3], d[3], 2.6f * w), f, .9f * w), add(add(j[3], d[3], w), f, 2.7f * w), side, 0, 4), times(BARB, w), side, 16, 8, 14);
			for (int b = 0; b < 4; b++) {
				ball(j[b], w, side);
			}
		}
	}

	private static float sq(float v) {
		return v * v;
	}

	private void bone(Vector3f a, Vector3f b, float sc, float bow, float w, float k, Vector3f cen, Vector3f side) {
		Vector3f dr = dir(a, b), from = add(a, dr, 1.05f * w), to = add(b, dr, -1.05f * w);
		loft(curve(from, to, dir(cen, new Vector3f(a).lerp(b, .5f)), bow * k, 12), keyed(BONE, 12, w * sc), side, 0, 0, Math.min(40, from.distance(to) / k * 2));
	}

	private void spike(Vector3f[] j, Vector3f[] d, int i, float len, float r, float w, float k, Vector3f side) {
		Vector3f f = dir(d[i], d[i - 1]), a = add(add(j[i], d[i - 1], -1.5f * w), f, .55f * w), b = add(j[i], add(new Vector3f(d[i - 1]).mul(.8f), f, .6f).normalize(), len * k);
		loft(curve(a, b, f, .35f * w, 5), times(SPIKE, w * r), side, 16, 8, 20);
	}

	/** A box between two points, {@code w0} thick at one end and {@code w1} at the other, in one colour of the arms' texture (dark metal). */
	void strut(Vector3f a, Vector3f b, float w0, float w1, Vector3f side) {
		loft(new Vector3f[] { a, new Vector3f(a).lerp(b, .5f), b }, new float[][] { { w0, w0 }, { (w0 + w1) / 2, (w0 + w1) / 2 }, { w1, w1 } }, side, 48, 0, 30);
	}

	static Vec3 v(Vector3f p) {
		return new Vec3(p.x, p.y, p.z);
	}
}
