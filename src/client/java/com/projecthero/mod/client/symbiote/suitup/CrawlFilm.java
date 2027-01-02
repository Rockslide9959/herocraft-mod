package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.back;
import static com.projecthero.mod.client.symbiote.suitup.Goo.bump;
import static com.projecthero.mod.client.symbiote.suitup.Goo.cl;
import static com.projecthero.mod.client.symbiote.suitup.Goo.hash;
import static com.projecthero.mod.client.symbiote.suitup.Goo.key;
import static com.projecthero.mod.client.symbiote.suitup.Goo.mix;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sin;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sm;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.projecthero.mod.symbiote.SymbioteSuitUps;

import net.minecraft.sounds.SoundEvents;

/** v0.18.12, 1 "Crawl": a lump swells on the chest and back, strands creep out and lace round the body, then thicken and join. */
final class CrawlFilm extends SuitUpFilm {
	private final float[] way;
	private final int[][] path;
	private final float[][] pathTime;
	private final int[][] threads = new int[8][2];

	CrawlFilm() {
		super(SymbioteSuitUps.CRAWL);
		float[] seeds = new float[c.n];
		Arrays.fill(seeds, -1);
		seeds[c.nearest(0, 19, -2, null)] = 0;
		seeds[c.nearest(0, 19.5f, 2, null)] = 1.2f;
		GooCells.Spread tree = c.spread(seeds, (a, b, l) -> l * (c.ridge[b] > .8f ? .45f : 1.25f) * (isFace(b) ? 2.2f : 1));
		List<Integer> to = new ArrayList<>();
		for (int p = 2; p < 6; p++) {
			float[] o = GooCells.BOX[p];
			boolean odd = p % 2 == 1;
			float[][] ends = { { 3, 2, 0 }, { 5, 2.6f, 4 }, { odd ? 4 : 2, odd ? 4 : 0, 2 }, { odd ? 2 : 4, odd ? 0 : 4, 1.5f } };
			for (float[] e : ends) {
				int q = p;
				to.add(c.nearest(o[0] + e[1] + hash(p, e[0]) * 1.4f - .7f, o[1] + .4f, o[2] + e[2], k -> c.part[k] == q));
			}
		}
		for (float[] v : new float[][] { { -3.5f, 12.5f, -2 }, { 3.5f, 13, -2 }, { 1, 12.2f, -2 }, { -3, 12.4f, 2 }, { 2.6f, 12.3f, 2 }, { -4, 15, 0 }, { 4, 16, 0 } }) {
			to.add(c.nearest(v[0], v[1], v[2], k -> c.part[k] == 1));
		}
		for (float[] v : new float[][] { { -2, 32, 0 }, { 2, 32, -3 }, { 0, 32, 3.5f }, { -4, 29, -1 }, { 4, 29.5f, -1 }, { -4, 26, -3.5f }, { 4, 26, -3.5f },
				{ -1.5f, 31, -4 }, { 2.5f, 30.6f, -4 }, { 0, 24.5f, -4 }, { 3, 30, 4 }, { -3, 29, 4 } }) {
			to.add(c.nearest(v[0], v[1], v[2], k -> c.part[k] == 0));
		}
		float far = tree.far;
		float[] src = new float[c.n];
		Arrays.fill(src, -1);
		path = new int[to.size()][];
		pathTime = new float[to.size()][];
		for (int i = 0; i < path.length; i++) {
			List<Integer> l = new ArrayList<>();
			for (int k = to.get(i); k >= 0; k = tree.from[k]) {
				l.add(0, k);
			}
			path[i] = l.stream().mapToInt(Integer::intValue).toArray();
			pathTime[i] = new float[path[i].length];
			for (int j = 0; j < path[i].length; j++) {
				int k = path[i][j];
				pathTime[i][j] = when(tree.time[k], far) + (c.part[k] == 0 ? .45f : 0);
				put(src, k, when(tree.time[k], far));
			}
		}
		// strands that wind round the limbs, the ribs and the skull, so it laces across itself
		for (int k = 0; k < c.n; k++) {
			int f = c.face[k], p = c.part[k];
			if (f < 2) {
				continue;
			}
			float[] q = GooCells.BOX[p];
			float w = q[3], d = q[5], per = 2 * (w + d), x = c.x[k] - q[0], z = c.z[k] - q[2];
			float a = f == 3 ? x : f == 4 ? w + z : f == 5 ? w + d + (w - x) : 2 * w + d + (d - z), pitch = p == 0 ? 9 : p == 1 ? 11 : 7;
			for (int s = 1; s >= -1; s -= 2) {
				float y = c.y[k] + 1.1f * sin(a * .7f + p * 2 + s) + p * 1.7f, m = y / pitch + s * a / per;
				if ((m - (float) Math.floor(m)) * pitch < .55f) {
					put(src, k, when(tree.time[k] * .8f + far * .13f, far) + .12f);
				}
			}
		}
		GooCells.Spread cov = c.spread(src, (a, b, l) -> l * (isFace(b) ? .34f : .3f) * (.7f + .6f * c.lump[b]) + (src[a] >= 0 ? .3f : 0));
		way = cov.way;
		for (int k = 0; k < c.n; k++) {
			float v = cov.time[k], l = c.lump[k];
			int p = c.part[k], f = c.face[k];
			if (p == 1 && (f == 3 || f == 5)) {
				float r = Goo.len(c.x[k], c.y[k] - 19, 0);
				if (r < 2.75f) {
					v = Math.min(v, .3f + .05f * r);
				}
			}
			if (p == 0) {
				v += .45f;
			}
			if (isFace(k)) { // the face closes last, from its edges in
				float r = Math.min(1, Goo.len(c.x[k], c.y[k] - 28, 0) / 5.2f);
				v = Math.min(Math.max(v, 2.62f - .45f * r), 2.92f - .34f * r);
			} else {
				v = Math.min(v, p == 0 ? 2.38f + .18f * l : 2.4f + .2f * l);
			}
			cover[k] = v;
			done[k] = settle(k) + (p == 0 ? .3f : .5f);
		}
		for (int i = 0; i < 8; i++) { // threads between the arms and the ribs, chin and chest
			int j = i;
			if (i < 6) {
				int q = i % 2 == 0 ? 2 : 3, s = q == 2 ? -1 : 1;
				threads[i][0] = c.nearest(s * 4, 20 - i * 1.35f, -1 + hash(i, 2) * 2.4f, k -> c.part[k] == 1 && c.face[k] == (s < 0 ? 2 : 4));
				threads[i][1] = c.nearest(s * 4, 18.6f - i * 1.15f, -1 + hash(i, 3) * 2, k -> c.part[k] == q && c.face[k] == (s < 0 ? 4 : 2));
			} else {
				threads[i][0] = c.nearest(j % 2 == 1 ? 2 : -2.4f, 24.3f, -4, k -> c.part[k] == 0 && c.face[k] == 3);
				threads[i][1] = c.nearest(j % 2 == 1 ? 2.8f : -3, 21.5f, -2, k -> c.part[k] == 1 && c.face[k] == 3);
			}
		}
		int[] d = c.pick(26, k -> c.part[k] < 4 && c.y[k] < 30, 11);
		drops = new Drop[d.length];
		for (int i = 0; i < d.length; i++) {
			drops[i] = new Drop(d[i], i < 9 ? .3f + .03f * i : cover[d[i]] + .08f, i < 9 ? 16 : 7, i < 9 ? 16 : 5, .28f + .3f * hash(i, 6));
		}
		beats = new Beat[] { new Beat(.05f, SoundEvents.SCULK_BLOCK_CHARGE, .7f, .6f, true), new Beat(.5f, SoundEvents.SLIME_BLOCK_PLACE, .6f, .5f, false),
				new Beat(.85f, SoundEvents.SCULK_VEIN_PLACE, .7f, .6f, false), new Beat(1.25f, SoundEvents.SCULK_BLOCK_SPREAD, .7f, .55f, true),
				new Beat(1.65f, SoundEvents.SCULK_VEIN_PLACE, .7f, .75f, false), new Beat(2.1f, SoundEvents.HONEY_BLOCK_SLIDE, .7f, .55f, true),
				new Beat(2.65f, SoundEvents.HONEY_BLOCK_PLACE, .7f, .5f, false) };
		rope = new float[c.n];
		close = new float[c.n];
		for (int k = 0; k < c.n; k++) {
			rope[k] = way[k] > 3 ? 0 : 2.1f * (float) Math.exp(-way[k] * way[k] / .55f);
			close[k] = way[k] > 6 ? 0 : .9f * (float) Math.exp(-way[k]);
		}
		finish();
	}

	private static float when(float d, float far) {
		return .3f + 1.75f * (float) Math.pow(d / far, .85);
	}

	private static void put(float[] src, int k, float t) {
		if (src[k] < 0 || src[k] > t) {
			src[k] = t;
		}
	}

	private float[] rope, close;

	private float settle(int k) {
		int p = c.part[k];
		float st = p == 0 ? 2.95f : 2.05f + .4f * hash(p, 3) + (24 - c.y[k]) * .012f;
		return Math.max(st, cover[k] + .32f);
	}

	@Override
	void field(int k, float t, Out o) {
		float a = t - cover[k];
		int p = c.part[k], f = c.face[k];
		if (a <= 0) {
			if (p == 1 && (f == 3 || f == 5) && t > .05f) { // the first lump
				float r = Goo.len(c.x[k], c.y[k] - 19, 0);
				if (r < 3) {
					float q = r / (2.6f * sm((t - .05f) / .3f) + .01f);
					o.h = 1.7f * (float) Math.sqrt(Math.max(0, 1 - q * q)) * (1 - sm((t - .5f) / .4f));
				}
			}
			return;
		}
		float width = p == 0 ? .3f : .5f;
		float rope = this.rope[k] * (1 - .6f * sm((a - .9f) / .5f));
		o.h = Math.max(.08f, back(a / .3f) * (rope + .42f + .38f * c.lump[k]) + close[k] * bump(a - .07f, .09f)
				+ .16f * sin(t * 7 - c.y[k] * .9f + p) * cl(a * 3));
		o.s = sm((t - (done[k] - width)) / width);
	}

	@Override
	void extra(GooPen pen, GooRig rig, float t, Ground ground) {
		// the crawling tips: each strand's end lifts off the skin, reaches ahead and slaps down
		for (int i = 0; i < path.length; i++) {
			int[] l = path[i];
			float[] at = pathTime[i];
			float e = at[at.length - 1];
			if (t < at[0] || t > e + .25f || l.length < 9 || i % 3 == 2 && t > .7f) {
				continue;
			}
			int n = 0;
			while (n < l.length && at[n] <= t) {
				n++;
			}
			n = Math.min(n, l.length - 1);
			float ph = (t * 3.4f + hash(i, 5)) % 1, up = sin(ph * (float) Math.PI), w = sin(t * 19 + i * 2) * .5f;
			float[] a = rig.on(l[Math.max(0, n - 4)], .7f), b = rig.on(l[n], .9f + 1.5f * up),
					d = rig.on(l[Math.min(l.length - 1, n + 2 + Math.round(4 * ph))], .25f + 1.7f * (1 - ph) * up);
			if (Goo.len(a[0] - d[0], a[1] - d[1], a[2] - d[2]) > 9) {
				continue;
			}
			float k = 1 - sm((t - e) / .25f);
			b[0] += w * .5f;
			float[] m = mix(a, b, .55f);
			m[1] += .25f;
			pen.tube(new float[][] { a, m, b, mix(b, d, .6f), d }, .62f * k, .56f * k, .44f * k, .3f * k, .1f * k);
		}
		for (int i = 0; i < 8; i++) {
			float t0 = .85f + .09f * i + (i < 6 ? 0 : .55f), t1 = t0 + .95f + .3f * hash(i, 8);
			if (t < t0 || t > t1) {
				continue;
			}
			float g = sm((t - t0) / .22f), k = 1 - sm((t - t1 + .3f) / .3f);
			float[] a = rig.on(threads[i][0], .5f), e = mix(a, rig.on(threads[i][1], .5f), g), m = mix(a, e, .5f);
			m[1] -= .9f * g;
			pen.tube(new float[][] { a, mix(a, m, .6f), m, mix(m, e, .5f), e }, .6f * k, .32f * k, .22f * k, .32f * k, .55f * k);
		}
	}

	@Override
	void pose(float t, float[][] p) {
		set(p[0], key(t, 0, 0, .25f, -3, .55f, -13, 1.1f, -6, 1.7f, -4, 2.4f, 6, 3.3f, 3, 3.55f, -4, 3.78f, -15, 4.3f, -9), 0,
				2.5f * sin(t * 5) * cl(t * 2) * (1 - sm((t - 2) / .8f)));
		set(p[1], key(t, 0, 0, .35f, -26, 1, -22, 1.5f, -10, 2.2f, 20, 2.9f, 24, 3.3f, -10, 3.55f, -4, 3.78f, 16, 4.3f, 6),
				key(t, 0, 0, 1.05f, 0, 1.35f, 24, 1.75f, -20, 2.2f, 0), 0);
		set(p[2], key(t, 0, 0, .35f, 34, .7f, 20, 1.3f, 48, 2, 12, 2.7f, -8, 3.55f, 4, 3.8f, -22, 4.3f, 8), 0,
				key(t, 0, -3, .35f, 10, .75f, -28, 1.3f, -26, 2.1f, -44, 2.8f, -20, 3.55f, -10, 3.8f, -42, 4.3f, -16));
		set(p[3], key(t, 0, 0, .35f, 30, .7f, 16, 1.35f, 30, 2, 14, 2.7f, -8, 3.55f, 4, 3.8f, -22, 4.3f, 8), 0,
				key(t, 0, 3, .35f, -10, .75f, 26, 1.35f, 34, 2.1f, 42, 2.8f, 20, 3.55f, 10, 3.8f, 42, 4.3f, 16));
		set(p[4], key(t, 0, 0, .5f, -6, 1.5f, -3, 3.5f, -4, 3.8f, -7), 0, key(t, 0, 0, .6f, -5, 3.5f, -4, 3.8f, -9));
		set(p[5], key(t, 0, 0, .5f, 7, 1.5f, 4, 3.5f, 5, 3.8f, 9), 0, key(t, 0, 0, .6f, 5, 3.5f, 4, 3.8f, 9));
	}
}
