package com.projecthero.mod.client.shangchi;

import java.util.function.DoubleFunction;

import com.projecthero.mod.shangchi.rings.EnergyRing;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: draws an {@link EnergyRing}: one strip of light bent into a circle. Which part of it shines comes from how far behind the
 * nearest racing ring it is, so it starts as short trails, closes as they speed up and opens the same way. Light only: it must not look like metal.
 */
final class RingBand {
	private static final double ALL = Math.PI * 2;

	private RingBand() {
	}

	/** Where ring {@code i} of {@code n} is; {@code way} 1 or -1: which way they race. */
	static double angle(int i, int n, double t, int way, double start) {
		return start + way * EnergyRing.turned(t) + i * ALL / n;
	}

	/**
	 * @param n      how many small rings race in it
	 * @param t      ticks since they began to race
	 * @param closed 0 only trails .. 1 one band ({@link EnergyRing#closed})
	 * @param half   half the band's height
	 */
	static void draw(RingFire.Brush g, RingInk ink, Vec3 middle, Vec3 axis, double radius, double half, int n, double t, int way, double start, float closed, float strong) {
		Vec3[] plane = EnergyRing.plane(axis);
		draw(g, ink, a -> EnergyRing.at(middle, plane, radius, a), middle, radius, axis.normalize().scale(half), n, t, way, start, closed, strong);
	}

	/** The same along any closed way ({@code line}: the point at an angle); {@code up}: half its height, {@code radius}: how far it reaches from its middle. */
	static void draw(RingFire.Brush g, RingInk ink, DoubleFunction<Vec3> line, Vec3 middle, double radius, Vec3 up, int n, double t, int way, double start, float closed, float strong) {
		phase(g, ink, line, middle, radius, up, n, angle(0, n, t, way, start), way, t, closed, strong);
	}

	/** The same with the first ring at {@code lead} (radians). */
	static void phase(RingFire.Brush g, RingInk ink, DoubleFunction<Vec3> line, Vec3 middle, double radius, Vec3 up, int n, double lead, int way, double t, float closed, float strong) {
		double off = middle.distanceTo(g.eye());
		if (closed <= 0.01f || strong <= 0.01f || n <= 0 || off > 160 + radius) {
			return;
		}
		boolean far = off > 48 + radius;
		int seg = far ? 32 : radius > 5 ? 96 : 64;
		float core = (float) Math.max(0.012, up.length() * 0.16);
		double gap = ALL / n, trail = gap * closed * (closed > 0.98f ? 1.04 : 1);
		float join = Mth.clamp((closed - 0.8f) / 0.2f, 0, 1);
		Vec3 last = null;
		float was = 0;
		for (int i = 0; i <= seg; i++) {
			double a = i * ALL / seg, u = Math.min(1, Mth.positiveModulo(way * (lead - a), gap) / trail);
			float open = (float) Math.pow(1 - u, 1.15), full = n > 1 ? 0.6f + 0.4f * (float) Math.pow(1 - u, 2.2) : 0.36f + 0.64f * (float) Math.pow(1 - u, 2.2);
			float k = Mth.lerp(join, open, full) * strong * (0.78f + 0.22f * RingFire.noise((i % seg) * 0.7 - way * t * 1.9, 17));
			Vec3 p = line.apply(a);
			if (last != null) {
				strip(g, ink, last, p, up, was, k, 0.86f, 0.95f);
				if (!far) {
					strip(g, ink, last, p, up.scale(2.7), was, k, 0.5f, 0.3f);
					RingFire.line(g, last, p, core, core, ink.at(0.95f, 0.9f * was), ink.at(0.95f, 0.9f * k)); // it is seen edge-on too
				}
			}
			last = p;
			was = k;
		}
		float dot = (float) Mth.clamp(0.16 + off * 0.012, 0.2, 1.1);
		for (int i = 0; i < n; i++) { // the small rings stay bright points in it
			RingFire.glow(g, line.apply(lead + i * gap), dot, ink.at(0.95f, 0.85f * strong), ink.at(0.5f, 0));
		}
	}

	/** Bright along the middle, a fifth of it left at both edges. */
	private static void strip(RingFire.Brush g, RingInk ink, Vec3 a, Vec3 b, Vec3 up, float ka, float kb, float heat, float alpha) {
		int ma = ink.at(heat * (0.6f + 0.4f * ka), alpha * ka), mb = ink.at(heat * (0.6f + 0.4f * kb), alpha * kb), ea = ink.at(0.35f, alpha * ka * 0.2f), eb = ink.at(0.35f, alpha * kb * 0.2f);
		for (int s = -1; s <= 1; s += 2) {
			Vec3 o = up.scale(s);
			v(g, a, ma);
			v(g, b, mb);
			v(g, b.add(o), eb);
			v(g, a.add(o), ea);
		}
	}

	static void quad(RingFire.Brush g, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ab, int cd) {
		v(g, a, ab);
		v(g, b, cd);
		v(g, c, cd);
		v(g, d, ab);
	}

	/** Each corner its own colour. */
	static void quad(RingFire.Brush g, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
		v(g, a, ca);
		v(g, b, cb);
		v(g, c, cc);
		v(g, d, cd);
	}

	private static void v(RingFire.Brush g, Vec3 p, int c) {
		Vec3 e = g.eye();
		g.vc().addVertex(g.m(), (float) (p.x - e.x), (float) (p.y - e.y), (float) (p.z - e.z)).setColor(c);
	}
}
