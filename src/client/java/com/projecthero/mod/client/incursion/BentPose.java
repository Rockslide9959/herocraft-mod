package com.projecthero.mod.client.incursion;

import net.minecraft.util.Mth;

/**
 * v0.18.11: how somebody with elbows and knees stands (previews 6 and 15). Every limb is given as the direction it points in, seen from the figure
 * itself: {to its right, up, forward}: {@code ra la rl ll} the upper halves, {@code fr fl sr sl} the forearms and shins (null = a natural bend).
 * {@code own}: the directions are the figure's own, whatever its body leans.
 */
final class BentPose {
	static final BentPose REST = new BentPose();
	float[] ra = { .12f, -1, .05f }, la = { -.12f, -1, .05f }, rl = { .04f, -1, 0 }, ll = { -.04f, -1, 0 }, hd = { 0, 0, 0 }, fr, fl, sr, sl;
	float tw, bend, side, pitch, roll, up, turn;
	boolean own;

	static float[] v(double a, double b, double c) {
		return new float[] { (float) a, (float) b, (float) c };
	}

	static BentPose of(float[] ra, float[] la, float[] rl, float[] ll) {
		BentPose p = new BentPose();
		p.ra = ra;
		p.la = la;
		p.rl = rl;
		p.ll = ll;
		return p;
	}

	BentPose copy() {
		BentPose p = of(ra, la, rl, ll);
		p.hd = hd;
		p.fr = fr;
		p.fl = fl;
		p.sr = sr;
		p.sl = sl;
		p.tw = tw;
		p.bend = bend;
		p.side = side;
		p.pitch = pitch;
		p.roll = roll;
		p.up = up;
		p.turn = turn;
		p.own = own;
		return p;
	}

	BentPose low(float[] fr, float[] fl, float[] sr, float[] sl) {
		this.fr = fr;
		this.fl = fl;
		this.sr = sr;
		this.sl = sl;
		return this;
	}

	BentPose head(double up, double left, double tilt) {
		hd = v(up, left, tilt);
		return this;
	}

	BentPose body(double twist, double bend, double side) {
		tw = (float) twist;
		this.bend = (float) bend;
		this.side = (float) side;
		return this;
	}

	BentPose whole(double pitch, double roll, double up, double turn) {
		this.pitch = (float) pitch;
		this.roll = (float) roll;
		this.up = (float) up;
		this.turn = (float) turn;
		return this;
	}

	BentPose own() {
		own = true;
		return this;
	}

	private static float[] norm(float[] a) {
		float l = Math.max(1e-5f, Mth.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]));
		return new float[] { a[0] / l, a[1] / l, a[2] / l };
	}

	/** 0 right forearm, 1 left forearm, 2 right shin, 3 left shin. */
	float[] lower(int i) {
		float[] have = i == 0 ? fr : i == 1 ? fl : i == 2 ? sr : sl;
		if (have != null) {
			return have;
		}
		float[] u = norm(i == 0 ? ra : i == 1 ? la : i == 2 ? rl : ll);
		if (i < 2) {
			return norm(v(u[0] + (i == 0 ? -.16 : .16), u[1] + .12, u[2] + .4));
		}
		float q = Hex.smooth(.12f, .75f, Math.max(u[2], Math.abs(u[0])));
		return norm(Hex.mix(v(u[0], u[1], u[2] - .14), v(u[0] * .25, -1, -.22), q));
	}

	private static float[] mix(float[] a, float[] b, float[] ka, float[] kb, float u) {
		return ka == null && kb == null ? null : Hex.mix(a, b, u);
	}

	static BentPose mix(BentPose a, BentPose b, float u) {
		if (u <= 0) {
			return a;
		}
		if (u >= 1) {
			return b;
		}
		BentPose p = of(Hex.mix(a.ra, b.ra, u), Hex.mix(a.la, b.la, u), Hex.mix(a.rl, b.rl, u), Hex.mix(a.ll, b.ll, u));
		p.hd = Hex.mix(a.hd, b.hd, u);
		p.low(mix(a.lower(0), b.lower(0), a.fr, b.fr, u), mix(a.lower(1), b.lower(1), a.fl, b.fl, u), mix(a.lower(2), b.lower(2), a.sr, b.sr, u), mix(a.lower(3), b.lower(3), a.sl, b.sl, u));
		p.body(Mth.lerp(u, a.tw, b.tw), Mth.lerp(u, a.bend, b.bend), Mth.lerp(u, a.side, b.side));
		p.whole(Mth.lerp(u, a.pitch, b.pitch), Mth.lerp(u, a.roll, b.roll), Mth.lerp(u, a.up, b.up), Mth.lerp(u, a.turn, b.turn));
		p.own = u < .5f ? a.own : b.own;
		return p;
	}

	/** The pose at {@code t} between {@code does[i]} at {@code when[i]}. */
	static BentPose steps(float t, float[] when, BentPose... does) {
		if (t <= when[0]) {
			return does[0];
		}
		for (int i = 1; i < when.length; i++) {
			if (t < when[i]) {
				return mix(does[i - 1], does[i], Hex.smooth(when[i - 1], when[i], t));
			}
		}
		return does[does.length - 1];
	}

	/** Walking: {@code phase} runs with the way, {@code a} how far the legs go, {@code arms} the arms. */
	static BentPose gait(float phase, float a, float arms) {
		float s = Mth.sin(phase) * a, q = Mth.sin(phase) * arms;
		return of(v(.14, -Mth.cos(q), -Mth.sin(q)), v(-.14, -Mth.cos(q), Mth.sin(q)), v(.05, -Mth.cos(s), Mth.sin(s)), v(-.05, -Mth.cos(s), -Mth.sin(s))).body(-Mth.sin(phase) * .07, 0, Mth.cos(phase) * .015);
	}
}
