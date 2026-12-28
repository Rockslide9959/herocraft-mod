package com.projecthero.mod.client.incursion;

import java.util.Arrays;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderType;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Doom's magic as it moves, the way the user approved it: smooth thin threads, dark smoke that burns green, black flakes,
 * bindings, and portals made of squares. Everything follows from {@link #time} alone. Colours are {r, g, b}, 0..1 and over (then brighter).
 *
 * <p>Shapes are collected first ({@link #light} adds light, {@link #paint} covers) and drawn by {@link #flush}, what covers from far to near.
 */
public final class Hex {
	public record Ink(float[] mid, float[] hot) {
	}

	public static final Ink GREEN = new Ink(new float[] { .03f, 1, .09f }, new float[] { .22f, 1.25f, .26f });
	public static final Ink YELLOW = new Ink(new float[] { 1, .55f, .06f }, new float[] { 1.25f, .85f, .22f });
	public static final Ink BLUE = new Ink(new float[] { .06f, .22f, 1 }, new float[] { .35f, .6f, 1.3f });
	public static final Ink GOLD = new Ink(new float[] { 1, .68f, .12f }, new float[] { 1.3f, 1.1f, .55f });
	public static final Ink VIOLET = new Ink(new float[] { .62f, .1f, 1 }, new float[] { .95f, .5f, 1.3f });
	public static final Ink SCARLET = new Ink(new float[] { 1, .04f, .07f }, new float[] { 1.25f, .3f, .28f });
	private static final float[][] PAL_YELLOW = { { .24f, .085f, 0 }, { .55f, .24f, .003f }, { .95f, .5f, .01f }, { 1, .68f, .04f }, { 1, .84f, .2f } };
	private static final float[][] PAL_GREEN = { { .004f, .05f, .012f }, { .01f, .2f, .03f }, { .02f, .5f, .06f }, { .08f, .95f, .14f }, { .55f, 1, .5f } };
	private static final float[] SOOT = { .012f, .022f, .015f };
	/** Four corners of x, y, z, r, g, b, a. */
	private static final int QUAD = 28;

	/** Seconds. */
	public float time;
	private Vec3 cam = Vec3.ZERO, eye = Vec3.ZERO;
	private Vec3 camRight = new Vec3(1, 0, 0), camUp = new Vec3(0, 1, 0);
	private float[] lit = new float[QUAD * 4096], over = new float[QUAD * 4096];
	private int lits, overs;
	private long[] order = new long[4096];

	/** How far {@code p} is from the camera. */
	double away(Vec3 p) {
		return p.distanceTo(eye);
	}

	Vec3 camRight() {
		return camRight;
	}

	Vec3 camUp() {
		return camUp;
	}

	public void begin(Vec3 camera, Vector3f left, Vector3f up, float seconds) {
		begin(camera, camera, left, up, seconds);
	}

	/** For something drawn from its own place {@code origin} while the camera is at {@code camera}. */
	public void begin(Vec3 origin, Vec3 camera, Vector3f left, Vector3f up, float seconds) {
		cam = origin;
		eye = camera;
		camRight = new Vec3(-left.x, -left.y, -left.z);
		camUp = new Vec3(up.x, up.y, up.z);
		time = seconds;
		lits = overs = 0;
	}

	public void flush(PoseStack stack, MultiBufferSource buffers) {
		PoseStack.Pose m = stack.last();
		float dx = (float) (cam.x - eye.x) * 2, dy = (float) (cam.y - eye.y) * 2, dz = (float) (cam.z - eye.z) * 2;
		if (overs > 0) {
			if (order.length < overs) {
				order = new long[overs * 2];
			}
			for (int i = 0; i < overs; i++) {
				int o = i * QUAD;
				float x = over[o] + over[o + 14] + dx, y = over[o + 1] + over[o + 15] + dy, z = over[o + 2] + over[o + 16] + dz;
				order[i] = (long) (int) (-(x * x + y * y + z * z) * 64f) << 32 | i;
			}
			Arrays.sort(order, 0, overs);
			VertexConsumer vc = buffers.getBuffer(SaiyanAuraRenderType.TINT);
			for (int i = 0; i < overs; i++) {
				put(vc, m, over, (int) order[i] * QUAD);
			}
			if (buffers instanceof MultiBufferSource.BufferSource b) {
				b.endBatch(SaiyanAuraRenderType.TINT);
			}
		}
		if (lits > 0) {
			VertexConsumer vc = buffers.getBuffer(SaiyanAuraRenderType.GLOW);
			for (int i = 0; i < lits; i++) {
				put(vc, m, lit, i * QUAD);
			}
			if (buffers instanceof MultiBufferSource.BufferSource b) {
				b.endBatch(SaiyanAuraRenderType.GLOW);
			}
		}
	}

	/** The same shapes seen through whatever stands in front of them. */
	void through(PoseStack stack, MultiBufferSource.BufferSource buffers) {
		PoseStack.Pose m = stack.last();
		var type = com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType.STAGE;
		VertexConsumer vc = buffers.getBuffer(type);
		for (int i = 0; i < lits; i++) {
			put(vc, m, lit, i * QUAD);
		}
		for (int i = 0; i < overs; i++) {
			put(vc, m, over, i * QUAD);
		}
		boolean tested = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST); // the type itself only leaves it as it is
		com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
		buffers.endBatch(type);
		if (tested) {
			com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
		}
	}

	private static void put(VertexConsumer vc, PoseStack.Pose m, float[] a, int o) {
		for (int v = 0; v < 4; v++, o += 7) {
			vc.addVertex(m, a[o], a[o + 1], a[o + 2]).setColor(a[o + 3], a[o + 4], a[o + 5], a[o + 6]);
		}
	}

	// ------------------------------------------------------------------------------------------------ quads

	private int corner(float[] a, int o, Vec3 p, float r, float g, float b, float al) {
		a[o] = (float) (p.x - cam.x);
		a[o + 1] = (float) (p.y - cam.y);
		a[o + 2] = (float) (p.z - cam.z);
		float most = Math.max(1, Math.max(r, Math.max(g, b)));
		a[o + 3] = Mth.clamp(r / most, 0, 1);
		a[o + 4] = Mth.clamp(g / most, 0, 1);
		a[o + 5] = Mth.clamp(b / most, 0, 1);
		a[o + 6] = Mth.clamp(al * most, 0, 1);
		return o + 7;
	}

	/** Adds light. An alpha for each corner. */
	public void light(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] col, float k, float aa, float ab, float ac, float ad) {
		if (aa + ab + ac + ad < 0.004f) {
			return;
		}
		if ((lits + 1) * QUAD > lit.length) {
			lit = Arrays.copyOf(lit, lit.length * 2);
		}
		float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
		int o = lits++ * QUAD;
		o = corner(lit, o, a, r, g, bl, aa);
		o = corner(lit, o, b, r, g, bl, ab);
		o = corner(lit, o, c, r, g, bl, ac);
		corner(lit, o, d, r, g, bl, ad);
	}

	/** Covers what is behind it. */
	public void paint(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] col, float aa, float ab, float ac, float ad) {
		if (aa + ab + ac + ad < 0.004f) {
			return;
		}
		if ((overs + 1) * QUAD > over.length) {
			over = Arrays.copyOf(over, over.length * 2);
		}
		float r = Math.min(1, col[0]), g = Math.min(1, col[1]), bl = Math.min(1, col[2]);
		int o = overs++ * QUAD;
		o = corner(over, o, a, r, g, bl, aa);
		o = corner(over, o, b, r, g, bl, ab);
		o = corner(over, o, c, r, g, bl, ac);
		corner(over, o, d, r, g, bl, ad);
	}

	// ------------------------------------------------------------------------------------------------ numbers

	public static float hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296f;
	}

	public static float noise2(double x, double z) {
		int xi = Mth.floor(x), zi = Mth.floor(z);
		double a = x - xi, b = z - zi;
		a = a * a * (3 - 2 * a);
		b = b * b * (3 - 2 * b);
		return (float) Mth.lerp(b, Mth.lerp(a, hash(xi, 7, zi), hash(xi + 1, 7, zi)), Mth.lerp(a, hash(xi, 7, zi + 1), hash(xi + 1, 7, zi + 1)));
	}

	/** -1..1, wandering. */
	public static float n1(double t, double s) {
		return noise2(t, s * 17.3 + 5) * 2 - 1;
	}

	public static float clamp(float v) {
		return v < 0 ? 0 : v > 1 ? 1 : v;
	}

	public static float smooth(float a, float b, float x) {
		float t = clamp((x - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	public static float seg(float t, float a, float b) {
		return clamp((t - a) / (b - a));
	}

	/** In over a..b, out over c..d. */
	public static float inOut(float t, float a, float b, float c, float d) {
		return smooth(a, b, t) * (1 - smooth(c, d, t));
	}

	public static float out(float u) {
		return 1 - (1 - u) * (1 - u) * (1 - u);
	}

	public static float[] mix(float[] a, float[] b, float t) {
		return new float[] { Mth.lerp(t, a[0], b[0]), Mth.lerp(t, a[1], b[1]), Mth.lerp(t, a[2], b[2]) };
	}

	private static float[] white(float[] c, float k) {
		return mix(c, new float[] { Math.max(1, c[1]), Math.max(1, c[1]), Math.max(1, c[1]) }, k);
	}

	/** Two directions square to {@code axis}. */
	private static Vec3[] basis(Vec3 axis) {
		Vec3 y = axis.normalize(), a = Math.abs(y.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), x = a.cross(y).normalize();
		return new Vec3[] { x, x.cross(y) };
	}

	// ------------------------------------------------------------------------------------------------ light

	public interface Along {
		float at(float u);
	}

	/** A band of light through points, bright in the middle and gone at its edges. */
	public void ribbon(Vec3[] p, int n, Along w, float[] col, float k, Along a) {
		Vec3 ps = null;
		float pw = 0, pa = 0;
		for (int i = 0; i < n; i++) {
			Vec3 t = p[Math.min(n - 1, i + 1)].subtract(p[Math.max(0, i - 1)]), s = t.cross(p[i].subtract(eye));
			double l = s.length();
			s = l < 1e-7 ? camRight : s.scale(1 / l);
			float u = i / (float) (n - 1), wa = w.at(u) * clamp((float) p[i].distanceTo(eye) / 3.5f), aa = a.at(u); // thinner right before the camera
			if (i > 0) {
				Vec3 q = p[i - 1], r = p[i];
				light(q.add(ps.scale(pw)), q, r, r.add(s.scale(wa)), col, k, 0, pa, aa, 0);
				light(q, q.subtract(ps.scale(pw)), r.subtract(s.scale(wa)), r, col, k, pa, 0, 0, aa);
			}
			ps = s;
			pw = wa;
			pa = aa;
		}
	}

	/** Soft light round a point. */
	public void glow(Vec3 c, float size, float[] col, float k, float a) {
		fan(c, size, 12, (p, q) -> light(c, p, q, c, col, k, a, 0, 0, a));
	}

	/** A ball of smoke. */
	public void puff(Vec3 c, float size, float[] col, float a) {
		fan(c, size, 9, (p, q) -> {
			Vec3 pm = c.lerp(p, .55), qm = c.lerp(q, .55);
			paint(c, pm, qm, c, col, a, a * .8f, a * .8f, a);
			paint(pm, p, q, qm, col, a * .8f, 0, 0, a * .8f);
		});
	}

	private interface Slice {
		void of(Vec3 p, Vec3 q);
	}

	private void fan(Vec3 c, float size, int n, Slice s) {
		Vec3 last = c.add(camRight.scale(size));
		for (int i = 1; i <= n; i++) {
			double a = i * Math.PI * 2 / n;
			Vec3 p = c.add(camRight.scale(Math.cos(a) * size)).add(camUp.scale(Math.sin(a) * size));
			s.of(last, p);
			last = p;
		}
	}

	/** Lightning: jumps about 20 times a second. */
	public void bolt(Vec3 a, Vec3 b, float w, float jag, Ink ink, float al, int seed, int n) {
		int beat = (int) (time * 20);
		Vec3[] x = basis(b.subtract(a)), p = new Vec3[n + 1];
		for (int i = 0; i <= n; i++) {
			float u = i / (float) n, e = Mth.sin(Mth.PI * u);
			p[i] = a.lerp(b, u).add(x[0].scale((hash(i, beat, seed) - .5) * 2 * jag * e)).add(x[1].scale((hash(i, beat + 77, seed) - .5) * 2 * jag * e));
		}
		ribbon(p, n + 1, u -> w * 5, ink.mid, 1.3f, u -> al * .5f);
		ribbon(p, n + 1, u -> w * 1.6f, white(ink.hot, .5f), 2f, u -> al);
	}

	/** Sparks thrown out {@code t} seconds ago. */
	public void sparks(Vec3 c, float t, int n, float speed, float life, Ink ink, int seed) {
		if (t < 0 || t > life) {
			return;
		}
		for (int i = 0; i < n; i++) {
			int s = seed * 1000 + i;
			Vec3 v = new Vec3(hash(s, 1, 4) - .5, hash(s, 2, 4) - .5, hash(s, 3, 4) - .5).normalize().scale(speed * (.3 + .7 * hash(s, 4, 4)));
			float lf = life * (.4f + .6f * hash(s, 5, 4));
			if (t > lf) {
				continue;
			}
			float al = 1 - t / lf;
			ribbon(new Vec3[] { spark(c, v, Math.max(0, t - .05f)), spark(c, v, t) }, 2, u -> .045f, ink.hot, 2, u -> al);
		}
	}

	private static Vec3 spark(Vec3 c, Vec3 v, float q) {
		double e = (1 - Math.exp(-3 * q)) / 3;
		return new Vec3(c.x + v.x * e, c.y + v.y * e - 2.5 * q * q, c.z + v.z * e);
	}

	/** A ring of light that runs outwards on the plane square to {@code n}. */
	/** Cracks of light over somebody who can be hurt now. */
	void shards(Vec3 at, float secs) {
		for (int i = 0; i < 9; i++) {
			double a = i * 2.4 + secs * .6, r = .75;
			Vec3 p = at.add(Math.cos(a) * r, .4 + i * .28, Math.sin(a) * r);
			bolt(p, p.add(Math.cos(a + 1.2) * .7, .35 * Math.sin(i * 3.1), Math.sin(a + 1.2) * .7), .03f, .3f, SCARLET, .9f, i + (int) (secs * 6), 5);
		}
		glow(at.add(0, 1.5, 0), 2.6f, SCARLET.mid(), .35f, .6f + .3f * Mth.sin(secs * 5));
	}

	public void shock(Vec3 c, Vec3 n, float r, float w, float[] col, float a) {
		Vec3[] x = basis(n), p = new Vec3[57];
		for (int i = 0; i <= 56; i++) {
			double an = i * Math.PI / 28;
			p[i] = c.add(x[0].scale(Math.cos(an) * r)).add(x[1].scale(Math.sin(an) * r));
		}
		for (int i = 0; i < 56; i++) {
			Vec3 o0 = c.lerp(p[i], (r + w) / r), o1 = c.lerp(p[i + 1], (r + w) / r), i0 = c.lerp(p[i], Math.max(0, (r - w) / r)), i1 = c.lerp(p[i + 1], Math.max(0, (r - w) / r));
			light(o0, p[i], p[i + 1], o1, col, 1, 0, a, a, 0);
			light(p[i], i0, i1, p[i + 1], col, 1, a, 0, 0, a);
		}
	}

	/** A warning ring on the ground: dark under its light, so that it shows on snow as well. */
	public void sign(Vec3 c, float r, float w, Ink ink, float a) {
		if (r <= 0 || a <= 0.01f) {
			return;
		}
		float[] dark = { ink.mid[0] * .42f, ink.mid[1] * .42f, ink.mid[2] * .42f };
		for (int i = 0; i < 56; i++) {
			double p = i * Math.PI / 28, q = (i + 1) * Math.PI / 28, in = Math.max(0, r - w * 1.3), o = r + w * 1.3;
			Vec3 u = new Vec3(Math.cos(p), 0, Math.sin(p)), v = new Vec3(Math.cos(q), 0, Math.sin(q));
			paint(c.add(u.scale(o)), c.add(u.scale(r)), c.add(v.scale(r)), c.add(v.scale(o)), dark, 0, .9f * a, .9f * a, 0);
			paint(c.add(u.scale(r)), c.add(u.scale(in)), c.add(v.scale(in)), c.add(v.scale(r)), dark, .9f * a, 0, 0, .9f * a);
		}
		shock(c.add(0, .02, 0), new Vec3(0, 1, 0), r, w * .6f, ink.mid, a);
	}

	/** The same as a line. */
	public void sign(Vec3 a, Vec3 b, float w, Ink ink, float al) {
		Vec3 d = b.subtract(a), s = new Vec3(-d.z, 0, d.x).normalize().scale(w);
		float[] dark = { ink.mid[0] * .42f, ink.mid[1] * .42f, ink.mid[2] * .42f };
		paint(a.add(s), a, b, b.add(s), dark, 0, .9f * al, .9f * al, 0);
		paint(a, a.subtract(s), b.subtract(s), b, dark, .9f * al, 0, 0, .9f * al);
	}

	/** Bits of light sucked into a point. */
	public void drawIn(Vec3 c, float r, int n, float k, Ink ink) {
		for (int i = 0; i < n; i++) {
			float cc = time * (.9f + .5f * hash(i, 1, 0)) + hash(i, 2, 0);
			int j = Mth.floor(cc);
			float u = cc - j, a = hash(i, j, 1) * Mth.TWO_PI, el = hash(i, j, 2) * 1.2f - .25f;
			Vec3[] p = new Vec3[4];
			for (int q = 0; q < 4; q++) {
				float v = Math.max(0, u - q * .035f), e = (1 - v * v) * r, b = a + v * 2.6f;
				p[q] = c.add(Mth.cos(b) * Mth.cos(el) * e, Mth.sin(el) * e, Mth.sin(b) * Mth.cos(el) * e);
			}
			float al = k * Math.min(1, u * 5);
			ribbon(p, 4, w -> .02f * (1 - w), ink.hot, 2, w -> al);
		}
	}

	// ------------------------------------------------------------------------------------------------ threads

	/** What a thread may be told besides its two ends. */
	public static final class T {
		float grow = 1, a = 1, wob = .1f, w = .012f, waves = 3;
		int seed, n = 22;
		boolean free;
		double floor = -1e9;

		public T grow(float g) {
			grow = clamp(g);
			return this;
		}

		public T alpha(float v) {
			a = v;
			return this;
		}

		public T wob(float v) {
			wob = v;
			return this;
		}

		public T width(float v) {
			w = v;
			return this;
		}

		public T seed(int v) {
			seed = v;
			return this;
		}

		/** Its far end holds on to nothing. */
		public T free() {
			free = true;
			return this;
		}

		public T floor(double y) {
			floor = y;
			return this;
		}
	}

	/** A thread from {@code a} towards {@code b} that wanders, alive. */
	public void tendril(Vec3 a, Vec3 b, T o, Ink ink) {
		if (o.grow <= .01f || o.a <= .01f) {
			return;
		}
		double len = b.distanceTo(a), w = o.wob * len;
		Vec3[] x = basis(b.subtract(a)), p = new Vec3[o.n + 1];
		for (int i = 0; i <= o.n; i++) {
			float t = i / (float) o.n * o.grow, e = Mth.sin(Mth.PI * Math.min(1, t * (o.free ? .5f : 1)));
			Vec3 q = a.lerp(b, t).add(x[0].scale(n1(t * o.waves - time * .7 + o.seed * 3.1, o.seed) * w * e * 1.6))
					.add(x[1].scale(n1(t * o.waves - time * .56 + 9 + o.seed * 1.7, o.seed + 40) * w * e * 1.6));
			p[i] = q.y < o.floor ? new Vec3(q.x, o.floor, q.z) : q;
		}
		ribbon(p, o.n + 1, u -> o.w * 6 * (o.free ? 1 - u : 1), ink.mid, .42f, u -> o.a);
		ribbon(p, o.n + 1, u -> o.w * 1.6f * (o.free ? 1.1f - u : 1), white(ink.hot, .3f), 1.9f, u -> o.a);
		if (o.grow < .99f) {
			glow(p[o.n], o.w * 9, ink.hot, 1.6f, o.a);
		}
	}

	/** His magic crawling over something: a dark root that burns on top, so it shows on bright things too. */
	public void vein(Vec3 a, Vec3 b, float grow, int seed, float r, float wob, Vec3 front, Ink ink) {
		float g = clamp(grow);
		if (g <= .01f) {
			return;
		}
		double w = wob * b.distanceTo(a);
		Vec3 x = basis(b.subtract(a))[0], last = null;
		if (Math.abs(x.dot(front)) > .7) {
			x = b.subtract(a).normalize().cross(front);
		}
		for (int i = 0; i <= 26 * g; i++) {
			float t = i / 26f, e = Mth.sin(Mth.PI * Math.min(1, t * .7f)), k = 1 - t / g * .75f, h = hash(i, seed, 3);
			Vec3 q = a.lerp(b, t).add(x.scale((n1(t * 3.2 - time * .35 + seed * 3.1, seed) * 2.6 + n1(t * 9 + seed * 7, seed + 5) * 1.5) * w * e));
			if (last != null) {
				band(last, q, r * 1.7f * k, h < .5f ? SOOT : new float[] { .01f, .22f, .03f }, 1);
				Vec3 l = front.scale(r * 1.6);
				ribbon(new Vec3[] { last.add(l), q.add(l) }, 2, u -> r * k, mix(ink.mid, ink.hot, h), 1.3f, u -> 1);
			}
			last = q;
		}
	}

	/** A flat band that covers. */
	private void band(Vec3 a, Vec3 b, float w, float[] col, float al) {
		Vec3 s = b.subtract(a).cross(a.subtract(eye)).normalize().scale(w);
		paint(a.add(s), a.subtract(s), b.subtract(s), b.add(s), col, al, al, al, al);
	}

	/** Threads that wind round somebody standing at {@code p}: {@code g} = how far, 0..1. */
	public void binding(Vec3 p, float h, float r, float g, int seed, float a, Ink ink) {
		if (g <= 0 || a <= 0) {
			return;
		}
		for (int k = 0; k < 6; k++) {
			float ph = hash(seed, k, 2) * Mth.TWO_PI, tilt = (hash(seed, k, 5) - .5f) * .6f, turns = 1.3f + k * .22f, far = clamp(g * 1.4f - k * .07f);
			if (far <= .02f) {
				continue;
			}
			Vec3[] q = new Vec3[41];
			for (int i = 0; i <= 40; i++) {
				float t = i / 40f * far, an = ph + (k % 2 == 1 ? 1 : -1) * (t * Mth.TWO_PI * turns + time * .6f),
						rr = r * (1 + (1 - far) * .9f) * (.86f + .13f * Mth.sin(t * 11 + k * 2 + time * 3));
				q[i] = p.add(Mth.cos(an) * rr, h * (.05 + .84 * t) + Mth.sin(an + k) * tilt * .5, Mth.sin(an) * rr);
			}
			ribbon(q, 41, u -> .055f, ink.mid, .42f, u -> a);
			ribbon(q, 41, u -> .016f, white(ink.hot, .3f), 1.9f, u -> a);
		}
	}

	// ------------------------------------------------------------------------------------------------ flakes, fire, smoke

	/** One black flake, tumbling; some still burn at an edge. */
	public void flake(Vec3 p, float s, int i, float spin, float burn, Ink ink) {
		if (s < .002f) {
			return;
		}
		float h = hash(i, 3, 8);
		Matrix3f m = new Matrix3f().rotationZYX(h * 9, h * 17 + spin * .7f, h * 6 + spin * (1 + h));
		Vector3f a = m.transform(new Vector3f(s, 0, 0)), b = m.transform(new Vector3f(0, 0, s * .75f)), up = m.transform(new Vector3f(0, s * .2f, 0));
		Vec3 x = new Vec3(a), z = new Vec3(b), y = new Vec3(up);
		paint(p.subtract(x).subtract(z), p.add(x).subtract(z), p.add(x).add(z), p.subtract(x).add(z), SOOT, 1, 1, 1, 1);
		paint(p.subtract(x).subtract(y), p.add(x).subtract(y), p.add(x).add(y), p.subtract(x).add(y), SOOT, 1, 1, 1, 1);
		if (hash(i, 5, 2) < burn) {
			Vec3 e = p.subtract(x);
			light(e.subtract(z), e.add(x.scale(.55)).subtract(z), e.add(x.scale(.55)).add(z), e.add(z), ink.mid, 1.3f, 1, 1, 1, 1);
		}
	}

	public interface Born {
		Vec3 at(int j, float a, float b, float c);
	}

	/** Flakes that keep rising from a place, born since {@code since} and until {@code until}. */
	public void flakesUp(Born at, int n, float life, float size, Vec3 drift, float since, float until, Ink ink) {
		for (int i = 0; i < n; i++) {
			float c = time / life * (.7f + .6f * hash(i, 1, 1)) + hash(i, 2, 1);
			int k = Mth.floor(c), j = i + k * 131;
			float u = c - k, age = u * life;
			if (time - age < since || time - age > until) {
				continue;
			}
			Vec3 b = at.at(j, hash(j, 1, 3), hash(j, 2, 3), hash(j, 3, 3));
			flake(b.add(drift.x * age + n1(u * 2 + j, 2) * .3 * u, drift.y * age * (.5 + hash(j, 4, 3)), drift.z * age + n1(u * 2 + j, 7) * .3 * u),
					size * (.4f + 1.3f * hash(j, 6, 3) * hash(j, 7, 3)) * Math.min(1, u * 8) * (1 - u * u), j, time * 2, .3f, ink);
		}
	}

	/** Flakes blown out from {@code c}, {@code t} seconds ago; the air slows them and they drift up. */
	public void flakeBurst(Vec3 c, float t, int n, float speed, float life, Vec3 from, Vec3 dir, float size, Ink ink) {
		if (t < 0 || t > life) {
			return;
		}
		double e = (1 - Math.exp(-2.6 * t)) / 2.6;
		for (int i = 0; i < n; i++) {
			float u = t / (life * (.4f + .6f * hash(i, 5, 9)));
			if (u > 1) {
				continue;
			}
			double sp = speed * (.2 + hash(i, 4, 9));
			Vec3 v = new Vec3(hash(i, 1, 9) - .5, hash(i, 2, 9) - .4, hash(i, 3, 9) - .5).normalize().scale(sp).add(dir);
			float h = hash(i, 10, 9);
			flake(c.add((hash(i, 6, 9) - .5) * from.x + v.x * e, (hash(i, 7, 9) - .5) * from.y + v.y * e + .05 * t * t, (hash(i, 8, 9) - .5) * from.z + v.z * e),
					size * (.35f + 1.4f * h * h) * (1 - u * u), i, t * 5, .35f, ink);
		}
	}

	/** His fire: dark smoke with green burning in it, a bright heart, a few threads, flakes. {@code k} = strength 0..1. */
	public void flame(Vec3 c, float r, float k, float len, int smoke, int threads, int flakes, int s, Ink ink) {
		if (k <= .02f) {
			return;
		}
		float rr = r * (.5f + .5f * k), l = len * (.4f + .6f * k);
		float[] low = { ink.mid[0] * .2f + .01f, ink.mid[1] * .25f, ink.mid[2] * .2f + .01f }, soot = { .004f + .02f * ink.mid[0], .022f * ink.mid[1], .008f };
		for (int i = 0, n = Math.round(smoke * k); i < n; i++) {
			float cc = time * (.8f + .7f * hash(i, 1, s)) + hash(i, 2, s);
			int j = Mth.floor(cc);
			float u = cc - j, h = hash(i, j, s + 5), h2 = hash(i, j, s + 6), an = h * Mth.TWO_PI + u * 2.4f, w = rr * (.25f + u) * (.3f + .7f * h2), f = Math.min(1, u * 6) * (1 - u);
			Vec3 p = c.add(Mth.cos(an) * w, u * l, Mth.sin(an) * w);
			if (h < .5f) {
				puff(p, rr * (.28f + .5f * u), soot, .62f * f);
			} else {
				puff(p, rr * (.2f + .3f * u) * (1.1f - u * .5f), mix(ink.mid, low, u), .5f * f);
				glow(p, rr * (.25f + .3f * u), mix(ink.mid, low, u), .5f, .6f * f);
			}
		}
		for (int i = 0; i < 5; i++) {
			Vec3[] p = new Vec3[11];
			float a = i * 1.256f + s;
			for (int q = 0; q <= 10; q++) {
				float u = q / 10f, w = rr * (.2f + .65f * u);
				p[q] = c.add((Mth.cos(a) * .7 + n1(u * 2.4 - time * 2.2 + i * 5, s)) * w, u * l * (.7 + .4 * hash(i, 3, s)), (Mth.sin(a) * .7 + n1(u * 2.4 - time * 2 + i * 9, s + 3)) * w);
			}
			ribbon(p, 11, u -> rr * .34f * (1 - u * .8f), ink.mid, .75f, u -> k * (1 - u));
		}
		for (int i = 0; i < threads; i++) {
			float c2 = time * .5f + hash(i, 7, s);
			int j = Mth.floor(c2);
			float u = c2 - j;
			Vec3 to = c.add((hash(i, j, 11 + s) - .5) * rr * 4, l * (.5 + .7 * hash(i, j, 3)) + (hash(i, j, 12 + s) - .5) * rr * 3, (hash(i, j, 13 + s) - .5) * rr * 4);
			tendril(c, to, new T().seed(i + s * 7 + j).free().wob(.22f).width(rr * .028f).grow(u * 3).alpha(k * Math.min(1, (1 - u) * 3)), ink);
		}
		glow(c, rr * 1.5f, ink.mid, .8f * k, 1);
		glow(c, rr * .62f, white(ink.hot, .6f), 1.3f * k, 1);
		flakesUp((i, a, b, e) -> c.add((a - .5) * rr * 2.4, (b - .3) * rr * 2, (e - .5) * rr * 2.4), Math.round(flakes * k), 1.3f, rr * .16f, new Vec3(0, l * .6 + .3, 0), -1e9f, 1e9f, ink);
	}

	/** Low fog that lies over the ground and drifts. */
	public void groundFog(Vec3 c, float r, int n, float a, float h, float s, float[] col) {
		if (a <= .01f) {
			return;
		}
		for (int i = 0; i < n; i++) {
			float an = hash(i, 1, 60) * Mth.TWO_PI, rr = r * Mth.sqrt(hash(i, 2, 60)), dr = time * (.25f + .3f * hash(i, 3, 60));
			puff(c.add(Mth.cos(an) * rr + Mth.sin(dr + i) * 1.4, .2 + hash(i, 4, 60) * h, Mth.sin(an) * rr + Mth.cos(dr * .8f + i) * 1.2), s * (.6f + .8f * hash(i, 5, 60)), col,
					a * (.6f + .4f * Mth.sin(time * .6f + i)));
		}
	}

	/** Dark smoke that stands and rolls round a place. */
	public void murk(Vec3 c, float r, float h, int n, float a, float s) {
		if (a <= .01f) {
			return;
		}
		for (int i = 0; i < n; i++) {
			float cc = time * (.16f + .16f * hash(i, 1, 90)) + hash(i, 2, 90), u = cc - Mth.floor(cc), an = hash(i, 3, 90) * Mth.TWO_PI + time * .5f * (hash(i, 6, 90) - .3f),
					rr = r * Mth.sqrt(hash(i, 4, 90)) * (.7f + .6f * u);
			puff(c.add(Mth.cos(an) * rr, h * u, Mth.sin(an) * rr), s * (.5f + .8f * u), SOOT, a * Math.min(1, u * 4) * (1 - u) * 1.3f);
		}
	}

	/** Dust thrown up {@code t} seconds ago. */
	public void dust(Vec3 c, float t, float r, int n, float life, float a, float[] col) {
		if (t < 0 || t > life) {
			return;
		}
		for (int i = 0; i < n; i++) {
			float u = t / (life * (.5f + .5f * hash(i, 1, 30)));
			if (u < 1) {
				float an = hash(i, 2, 30) * Mth.TWO_PI, g = r * (.35f + .65f * hash(i, 3, 30)) * out(u);
				puff(c.add(Mth.cos(an) * g, .2 + .5 * hash(i, 4, 30) * u, Mth.sin(an) * g), .28f * (.6f + hash(i, 5, 30)) * (.5f + 1.1f * u), col, a * (1 - u) * Math.min(1, t * 14));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ portals

	/**
	 * A swirling portal in squares, round {@code c}, square to {@code n} ({@code right} is its right as seen from the front). {@code rot}
	 * 0..1.1: how far his magic has eaten it, beginning at the angle {@code from}.
	 */
	public void portal(Vec3 c, Vec3 n, Vec3 right, float r, boolean green, float spin, float wob, float rot, float from) {
		portal(c, n, right, new Vec3(0, 1, 0), r, green, spin, wob, rot, from);
	}

	/** One that lies any way: {@code v} is up on its face. */
	public void portal(Vec3 c, Vec3 n, Vec3 right, Vec3 v, float r, boolean green, float spin, float wob, float rot, float from) {
		if (r < .04f) {
			return;
		}
		portal(c, n, right, v, r, green ? PAL_GREEN : PAL_YELLOW, green ? GREEN : YELLOW, spin, wob, rot, from);
	}

	/** One in the colour of a witch. */
	public void portal(Vec3 c, Vec3 n, Vec3 right, Vec3 v, float r, Ink ink, float spin, float wob) {
		float[][] pal = PAL_GREEN;
		if (ink != GREEN) {
			pal = new float[PAL_GREEN.length][];
			for (int i = 0; i < pal.length; i++) {
				float[] p = PAL_GREEN[i];
				pal[i] = ink == BLUE ? new float[] { p[0] * .8f, p[0] * .5f + p[1] * .28f, p[1] } : new float[] { p[1], p[0] * .5f + p[1] * .06f, p[2] * .5f + p[1] * .07f };
			}
		}
		portal(c, n, right, v, r, pal, ink, spin, wob, 0, 0);
	}

	private void portal(Vec3 c, Vec3 n, Vec3 right, Vec3 v, float r, float[][] pal, Ink ink, float spin, float wob, float rot, float from) {
		if (r < .04f) {
			return;
		}
		int cells = Mth.clamp(Math.round(r * 23), 14, 60);
		float s = 2.4f * r / cells;
		for (int j = 0; j < cells; j++) {
			for (int i = 0; i < cells; i++) {
				float x = (i + .5f - cells / 2f) * s, y = (j + .5f - cells / 2f) * s, d = Mth.sqrt(x * x + y * y) / r;
				if (d > 1.2f) {
					continue;
				}
				float a = (float) Math.atan2(y, x), h = hash(i, j, 3), edge = 1 - wob + wob * (Mth.sin(a * 5 + spin * 1.3f) + .8f * Mth.sin(a * 9 - spin * 2.1f) + .6f * Mth.sin(a * 14 + spin * 1.7f));
				if (d > edge) {
					continue;
				}
				float nz = noise2(x / r * 3.4 + 7 + Math.cos(spin * .3), y / r * 3.4 + spin * .5), sw = (float) Math.sin(a * 3 + Math.pow(d, .62) * 12 - spin * 2.4 + nz * 3.4),
						t = Mth.clamp(1.6f + sw * 1.6f + (1 - d) * 1.5f + (h - .5f) * .5f, 0, 3.99f), k = .62f * (1 + .5f * Math.max(0, .3f - d));
				float[] col = mix(pal[(int) t], pal[(int) t + 1], t % 1 > .5f ? .5f : 0);
				if (d > edge - .09f) {
					col = mix(pal[2], pal[4], h * .8f);
					k = .84f;
				}
				Vec3 q = c.add(right.scale(x)).add(v.scale(y)).add(n.scale(.05 * sw - .16 * (1 - d) * Math.sin(spin * .7)));
				if (rot > 0) {
					float q0 = noise2(x / r * 4.2 + 20, y / r * 4.2 + 3), away = (1 - Mth.cos(a - from)) * .42f * Math.max(0, 1 - rot * 1.7f), e = rot * 2.1f - (1 - d) * .55f - q0 * .75f - h * .12f - away;
					if (e > .95f) {
						continue;
					}
					if (e > .36f) { // already black: it breaks off and tumbles away
						float g = (e - .36f) * 1.7f;
						flake(q.add(right.scale((h - .5) * 1.8 * g)).add(0, (.35 + h * .8) * g, 0).add(n.scale((q0 - .3) * 1.6 * g)), s * .6f * (1 - g * .75f), i * 91 + j, g * 7, 0, GREEN);
						continue;
					}
					if (e > .26f) {
						col = new float[] { .01f, .09f, .02f };
						k = .1f;
					} else if (e > .02f) {
						col = mix(GREEN.mid, new float[] { .5f, 1.1f, .4f }, h * .7f * (e > .14f ? 1 : .4f));
						k = .5f + h * .55f;
					} else if (e > -.07f && h < .5f) {
						col = new float[] { .4f, .95f, .06f };
					}
				}
				Vec3 e = right.scale(s * .53), f = v.scale(s * .53);
				Vec3 p0 = q.subtract(e).add(f), p1 = q.subtract(e).subtract(f), p2 = q.add(e).subtract(f), p3 = q.add(e).add(f);
				paint(p0, p1, p2, p3, col, .94f, .94f, .94f, .94f);
				light(p0, p1, p2, p3, col, k * .45f, 1, 1, 1, 1);
			}
		}
		float al = 1 - clamp(rot * 1.1f);
		if (al > 0) {
			glow(c.add(n.scale(.1)), r * 2.1f, ink.mid, .3f, al);
		}
	}

	/** Curved arms of light that a portal draws in while it opens. */
	public void spiral(Vec3 c, Vec3 n, Vec3 right, float r, float k, float spin, Ink ink) {
		if (k <= .01f) {
			return;
		}
		for (int q = 0; q < 4; q++) {
			Vec3[] p = new Vec3[25];
			for (int i = 0; i <= 24; i++) {
				float t = i / 24f, rr = r * (1 + 1.15f * t * (.8f + .3f * Mth.sin(spin + q))), a = q * 1.571f + t * 2.7f - spin;
				p[i] = c.add(right.scale(Mth.cos(a) * rr)).add(0, Mth.sin(a) * rr, 0).add(n.scale(t * .5 * Mth.sin(q * 2 + spin)));
			}
			ribbon(p, 25, u -> .07f * (1 - u), white(ink.hot, .4f), 1.8f, u -> k * (1 - u));
			ribbon(p, 25, u -> .24f * (1 - u), ink.mid, .5f, u -> k * (1 - u));
		}
	}
}
