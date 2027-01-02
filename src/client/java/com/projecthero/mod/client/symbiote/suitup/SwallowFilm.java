package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.back;
import static com.projecthero.mod.client.symbiote.suitup.Goo.bump;
import static com.projecthero.mod.client.symbiote.suitup.Goo.cl;
import static com.projecthero.mod.client.symbiote.suitup.Goo.cos;
import static com.projecthero.mod.client.symbiote.suitup.Goo.hash;
import static com.projecthero.mod.client.symbiote.suitup.Goo.key;
import static com.projecthero.mod.client.symbiote.suitup.Goo.lp;
import static com.projecthero.mod.client.symbiote.suitup.Goo.mix;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sin;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sm;

import com.projecthero.mod.symbiote.SymbioteSuitUps;

import net.minecraft.sounds.SoundEvents;

/** v0.18.12, 2 "Swallow": goo slides into a pool, ropes take the hands, it climbs in waves and a hood closes over the face. */
final class SwallowFilm extends SuitUpFilm {
	private static final float[][] RISE = { { 0, .72f }, { 9, 1.12f }, { 10.5f, 1.42f }, { 18.5f, 1.82f }, { 20, 2.08f }, { 24, 2.3f } };
	private static final int N = 46;
	private final float[] above = new float[c.n], below = new float[c.n];
	private final int[] hand = new int[4], back = new int[5];
	private final float[] blob = new float[N * N], grain = new float[N * N];
	private final float[][] streak = new float[8][];

	private static float rise(float y) {
		for (int i = 1; i < RISE.length; i++) {
			if (y <= RISE[i][0]) {
				return lp(RISE[i - 1][1], RISE[i][1], (y - RISE[i - 1][0]) / (RISE[i][0] - RISE[i - 1][0]));
			}
		}
		return 2.3f;
	}

	SwallowFilm() {
		super(SymbioteSuitUps.SWALLOW);
		for (int k = 0; k < c.n; k++) {
			int p = c.part[k], f = c.face[k];
			float n = .16f * (c.ridge[k] - .5f) + .1f * (c.lump[k] - .5f), y = c.y[k], v;
			if (p == 0) {
				if (f == 3) {
					float r = Math.max(Math.abs(c.x[k]) / 4, Math.abs(y - 27.6f) / 4.4f);
					v = 3.12f - .4f * Math.min(1, r) + n * .5f;
				} else if (f == 1) {
					v = 2.3f;
				} else {
					v = 2.32f + (y - 24) / 8 * .3f + (f == 0 ? (4 - c.z[k]) * .02f + .02f : 0) + (f != 5 ? .05f : 0) + n;
				}
			} else {
				v = rise(y) - n * (y < 20 ? 1.5f : 1) + (p == 1 && f == 0 ? .12f : 0);
			}
			cover[k] = v;
			above[k] = rise(y + 5) + .18f;
			below[k] = rise(Math.max(0, y - 3)) + .55f;
			float st = p == 0 ? 3.14f + .1f * c.lump[k] - (f == 3 ? 0 : .12f) : 1.95f + y * .035f + .12f * c.lump[k];
			done[k] = top(k) ? 3.2f : Math.max(st, v + .3f) + (p == 0 ? .28f : .42f);
		}
		for (int i = 0; i < 4; i++) {
			int p = 2 + i % 2, s = p == 2 ? -1 : 1;
			hand[i] = i < 2 ? c.nearest(s * 8, 12.6f, 0, k -> c.part[k] == p) : c.nearest(s * 6, 13.5f, -2, k -> c.part[k] == p);
		}
		for (int i = 0; i < 5; i++) {
			back[i] = c.nearest(-3.6f + i * 1.8f, 23.5f, 2, k -> c.part[k] == 1 && c.face[k] == 5);
		}
		for (int i = 0; i < 8; i++) {
			streak[i] = new float[] { i * .785f + .35f * hash(i, 1), 30 + 12 * hash(i, 2), .28f * hash(i, 3), 1.1f + .9f * hash(i, 4) };
		}
		for (int j = 0; j < N; j++) {
			for (int i = 0; i < N; i++) {
				float x = i - N / 2 + .5f, z = j - N / 2 + .5f;
				blob[j * N + i] = 4.2f * (Goo.vn(x * .22f + 3, 1, z * .22f) - .5f) + hash(i, j) - Goo.len(x, z * 1.08f, 0);
				grain[j * N + i] = Goo.vn(x * .4f, 1, z * .4f);
			}
		}
		int[] d = c.pick(24, k -> c.y[k] > 3, 21);
		drops = new Drop[d.length];
		for (int i = 0; i < d.length; i++) {
			drops[i] = new Drop(d[i], cover[d[i]] + .1f, 9, 7, .28f + .3f * hash(i, 6));
		}
		beats = new Beat[] { new Beat(.03f, SoundEvents.SLIME_BLOCK_FALL, .6f, .5f, true), new Beat(.3f, SoundEvents.HONEY_BLOCK_SLIDE, .7f, .45f, false),
				new Beat(.8f, SoundEvents.SLIME_ATTACK, .6f, .55f, true), new Beat(1.2f, SoundEvents.SCULK_BLOCK_SPREAD, .7f, .5f, false),
				new Beat(1.55f, SoundEvents.HONEY_BLOCK_SLIDE, .7f, .55f, true), new Beat(2.1f, SoundEvents.SLIME_BLOCK_PLACE, .6f, .5f, false),
				new Beat(2.5f, SoundEvents.HONEY_BLOCK_SLIDE, .7f, .65f, true), new Beat(3f, SoundEvents.HONEY_BLOCK_PLACE, .8f, .45f, false) };
		finish();
	}

	/** The tops of the shoulders, out of sight under the head and neck. */
	private boolean top(int k) {
		return c.part[k] > 0 && c.part[k] < 4 && c.face[k] == 0;
	}

	@Override
	void field(int k, float t, Out o) {
		float a = t - cover[k], y = c.y[k];
		if (a <= 0) {
			return;
		}
		if (top(k)) {
			o.h = .5f * cl(a / .1f);
			o.s = sm((t - 2.9f) / .3f);
			return;
		}
		int p = c.part[k];
		boolean hd = p == 0;
		float neck = hd ? 0 : sm((y - 20) / 3);
		float lip = (hd ? c.face[k] == 3 ? 1.9f : 1.3f : 2.1f * (1 - .8f * neck)) * bump(a - .09f, .13f);
		float wave = hd ? 0 : .75f * bump(above[k] - t, .1f) + .6f * bump(below[k] - t, .12f);
		float h = Math.max(.1f, cl(a / .07f) * (.35f + 1.3f * c.lump[k]) * (1 - .4f * neck) + lip + wave + .14f * sin(t * 9 - y * .8f));
		if (p > 3 && y < 9 && t < 2.8f) {
			h += 3.1f * (float) Math.exp(-y / 1.5f) * cl(a * 4) * (1 - sm((t - 1.9f) / .9f));
		}
		o.h = h;
		float w = hd ? .28f : .42f;
		o.s = sm((t - (done[k] - w)) / w);
	}

	/** One-pixel columns on the ground, fed by streaks that slide in from all sides. */
	private void pool(GooPen pen, float t, Ground ground) {
		float r = key(t, 0, -3, .3f, 0, .75f, 9.5f, 1.1f, 11.5f, 1.9f, 9.5f, 2.9f, -5);
		if (t > 2.9f) {
			return;
		}
		float[] h = new float[N * N], g = new float[N * N];
		for (int j = 0; j < N; j++) {
			for (int i = 0; i < N; i++) {
				int c = j * N + i;
				float x = i - N / 2 + .5f, z = j - N / 2 + .5f, q = r + blob[c];
				float v = q > 0 ? Math.min(1.15f, .3f + q * .28f) * (.75f + .5f * grain[c]) + .35f * sin(Goo.len(x, z, 0) * 1.1f + t * 11) * cl(q * .3f) : 0;
				for (float[] s : streak) {
					float u = cl((t - s[2]) / .5f);
					if (u <= 0 || u >= 1) {
						continue;
					}
					float head = s[1] * (1 - sm(u)), tail = Math.min(s[1], head + 11 * sin(u * (float) Math.PI) + .5f), sw = s[0] + .22f * sin(head * .25f + s[0] * 5);
					float dx = cos(sw), dz = sin(sw), al = cl(x * dx + z * dz, head, tail), d = Goo.len(x - dx * al, z - dz * al, 0);
					float w = s[3] * (1 - .6f * (al - head) / (tail - head + .01f));
					if (d < w) {
						v = Math.max(v, 1.25f * (float) Math.sqrt(1 - d * d / w / w) + .2f);
					}
				}
				if (v > .12f) {
					g[c] = ground.at(x, z);
					h[c] = Float.isNaN(g[c]) ? 0 : v;
				}
			}
		}
		for (int j = 0; j < N; j++) {
			for (int i = 0; i < N; i++) {
				float v = h[j * N + i], f = g[j * N + i];
				if (v <= 0) {
					continue;
				}
				float x = i - N / 2, z = j - N / 2, l = at(h, i - 1, j), e = at(h, i + 1, j), u = at(h, i, j - 1), d = at(h, i, j + 1);
				float[] n = Goo.nrm((l - e) * .7f, 1, (u - d) * .7f);
				pen.quad(new float[] { x, f + v, z }, new float[] { x + 1, f + v, z }, new float[] { x + 1, f + v, z + 1 }, new float[] { x, f + v, z + 1 }, n[0], n[1], n[2]);
				side(pen, x, z, x, z + 1, f, v, l, -1, 0);
				side(pen, x + 1, z, x + 1, z + 1, f, v, e, 1, 0);
				side(pen, x, z, x + 1, z, f, v, u, 0, -1);
				side(pen, x, z + 1, x + 1, z + 1, f, v, d, 0, 1);
			}
		}
	}

	private static float at(float[] h, int i, int j) {
		return i < 0 || j < 0 || i >= N || j >= N ? 0 : h[j * N + i];
	}

	private static void side(GooPen pen, float x0, float z0, float x1, float z1, float f, float v, float w, float nx, float nz) {
		if (v - w > .02f) {
			pen.quad(new float[] { x0, f + v, z0 }, new float[] { x1, f + v, z1 }, new float[] { x1, f + w, z1 }, new float[] { x0, f + w, z0 }, nx * .958f, .287f, nz * .958f);
		}
	}

	@Override
	void extra(GooPen pen, GooRig rig, float t, Ground ground) {
		boolean floor = !Float.isNaN(ground.at(0, 0));
		if (floor) {
			pool(pen, t, ground);
			// ropes out of the pool take the hands and pull
			for (int i = 0; i < 4; i++) {
				float t0 = i == 0 ? .78f : i == 1 ? .88f : i == 2 ? .95f : 1.03f, t1 = 1.62f + .08f * i;
				if (t < t0 || t > t1 + .3f) {
					continue;
				}
				int s = i % 2 == 1 ? 1 : -1;
				float g = back((t - t0) / .2f), q = 1 - .5f * sm((t - t1) / .3f), u0 = sm((t - t1) / .3f);
				float[] a = { s * (8.5f + i * .6f), 0, i > 1 ? -5 : 1.5f }, b = rig.on(hand[i], .9f);
				float[][] pts = new float[7][];
				float[] r = new float[7];
				for (int j = 0; j < 7; j++) {
					float u = lp(u0 * .97f, Math.min(1.04f, g), j / 6f), w = sin(cl(u) * (float) Math.PI);
					pts[j] = mix(a, b, u);
					pts[j][0] += s * w * (2.6f * (1 - g) + 1.3f) + sin(t * 15 + j) * .3f * w;
					pts[j][2] += w * sin(t * 12 + j * 1.3f + i) * .5f;
					r[j] = (1.25f - .11f * j) * q;
				}
				pen.tube(pts, r);
			}
		}
		// arms of goo rear up behind the shoulders and fold over the skull
		for (int i = 0; i < 5; i++) {
			float t0 = 2.12f + .06f * hash(i, 7), t1 = 2.72f + .07f * i;
			if (t < t0 || t > t1 + .22f) {
				continue;
			}
			float x = -3.6f + i * 1.8f, g = sm((t - t0) / .3f), f = sm((t - t0 - .22f) / .34f), q = 1 - sm((t - t1) / .22f), len = 13 * g, an = 1.9f - .25f * f;
			float[][] pts = new float[8][];
			float[] r = new float[8];
			pts[0] = rig.on(back[i], .6f);
			r[0] = 1.35f * q;
			for (int j = 1; j < 8; j++) {
				an -= f * (.5f + .06f * j) + (1 - f) * .06f;
				float[] p = pts[j - 1];
				pts[j] = new float[] { p[0] + x * .05f * (1 - f) + sin(t * 14 + j + i) * .12f, p[1] + sin(an) * len / 7 * 1.05f, p[2] - cos(an) * len / 7 };
				r[j] = (1.35f - .14f * j) * q;
			}
			pen.tube(pts, r);
		}
	}

	private static float pull(float t) {
		return .6f * sin(t * 23) * sm((t - .95f) / .2f) * (1 - sm((t - 2.1f) / .3f));
	}

	@Override
	void pose(float t, float[][] p) {
		set(p[0], key(t, 0, 0, .5f, -7, .8f, -12, 1.15f, 2, 1.6f, 6, 2.2f, 9, 2.9f, 8, 3.45f, 2, 3.7f, -5, 3.93f, -15, 4.45f, -9), 0,
				pull(t) * 1.5f + key(t, 1, 0, 1.35f, 6, 1.75f, -6, 2.1f, 0));
		set(p[1], key(t, 0, 0, .4f, -28, 1, -24, 1.5f, 0, 2.2f, 26, 2.9f, 20, 3.45f, -10, 3.7f, -4, 3.93f, 16, 4.45f, 6),
				key(t, 0, 0, .5f, 12, .9f, -14, 1.3f, 10, 1.8f, -10, 2.2f, 0), 0);
		set(p[2], key(t, 0, 0, .5f, 14, .85f, 26, 1.1f, 8, 1.6f, -4, 2.2f, -6, 3.7f, 4, 3.95f, -22, 4.45f, 8), 0,
				pull(t) * 3 + key(t, 0, -3, .5f, -16, .85f, -50, 1.12f, -22, 1.6f, -16, 2.2f, -22, 3, -26, 3.7f, -10, 3.95f, -42, 4.45f, -16));
		set(p[3], key(t, 0, 0, .5f, 12, .9f, 20, 1.15f, 6, 1.6f, -4, 2.2f, -6, 3.7f, 4, 3.95f, -22, 4.45f, 8), 0,
				pull(t + .1f) * 3 + key(t, 0, 3, .5f, 18, .9f, 52, 1.18f, 22, 1.6f, 16, 2.2f, 22, 3, 26, 3.7f, 10, 3.95f, 42, 4.45f, 16));
		set(p[4], key(t, 0, 0, .5f, 0, .7f, 16, .95f, 3, 3.7f, -4, 3.95f, -7), 0, key(t, 0, 0, .5f, -3, 3.7f, -4, 3.95f, -9));
		set(p[5], key(t, 0, 0, 3.7f, 5, 3.95f, 9), 0, key(t, 0, 0, .5f, 3, 3.7f, 4, 3.95f, 9));
	}
}
