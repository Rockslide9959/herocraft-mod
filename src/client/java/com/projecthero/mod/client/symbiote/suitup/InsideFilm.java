package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.back;
import static com.projecthero.mod.client.symbiote.suitup.Goo.cl;
import static com.projecthero.mod.client.symbiote.suitup.Goo.hash;
import static com.projecthero.mod.client.symbiote.suitup.Goo.key;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sin;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sm;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.projecthero.mod.symbiote.SymbioteSuitUps;

import net.minecraft.sounds.SoundEvents;

/** v0.18.12, 3 "From inside": dark veins, blisters that merge, a burst of spikes, and it all snaps flat into the suit. */
final class InsideFilm extends SuitUpFilm {
	private static final float OUT = 2.52f, HELD = 2.66f, SNAP = 2.92f, FLAT = 3.06f;

	private record Blister(int cell, float t, float r, float h, float[] dir, float reach) {
	}

	private final float[] vein = new float[c.n], beat = new float[c.n], ache = new float[c.n];
	private final Blister[] blisters;
	/** Up to five blisters near each square, closest first (-1 = none), and how far off they are. */
	private final short[] near = new short[c.n * 5];
	private final float[] nearBy = new float[c.n * 5];

	InsideFilm() {
		super(SymbioteSuitUps.FROM_INSIDE);
		float[] heart = new float[c.n];
		Arrays.fill(heart, -1);
		heart[c.nearest(1, 19.5f, -2, null)] = 0;
		GooCells.Spread tree = c.spread(heart, (a, b, l) -> l * (c.ridge[b] > .82f ? .35f : 1.3f) * (.7f + .9f * hash(b, 3)));
		float far = tree.far;
		Arrays.fill(vein, 9);
		for (int g : c.pick(95, k -> true, 5)) {
			for (int k = g; k >= 0; k = tree.from[k]) {
				vein[k] = Math.min(vein[k], .121f + 1.35f * (float) Math.pow(tree.time[k] / far, .9));
			}
		}
		List<Blister> l = new ArrayList<>();
		for (int i = 0; i < 1400 && l.size() < 175; i++) {
			int k = (int) Math.floor(hash(i, 77) * c.n), p = c.part[k];
			boolean free = true;
			for (Blister b : l) {
				free &= Goo.len(c.x[b.cell] - c.x[k], c.y[b.cell] - c.y[k], c.z[b.cell] - c.z[k]) > 1.75f;
			}
			if (!free) {
				continue;
			}
			float[] q = GooCells.BOX[p], n = GooCells.NORMAL[c.face[k]];
			int m = l.size();
			float[] dir = Goo.nrm(n[0] * 2.2f + (c.x[k] - q[0] - q[3] / 2) / q[3] * 1.5f + (hash(m, 20) - .5f) * .5f,
					n[1] * 2.2f + (c.y[k] - q[1] - q[4] / 2) / q[4] * 1.5f + (hash(m, 21) - .5f) * .5f,
					n[2] * 2.2f + (c.z[k] - q[2] - q[5] / 2) / q[5] * 1.5f + (hash(m, 22) - .5f) * .5f);
			l.add(new Blister(k, p == 0 ? 1.72f + .5f * hash(i, 8) + (c.face[k] == 3 ? .18f : 0) : 1.12f + .75f * hash(i, 8) + .2f * tree.time[k] / far,
					2.1f + 1.1f * hash(i, 9), (1.3f + 1.1f * hash(i, 10)) * (p == 0 ? .72f : 1), dir, (3 + 4.2f * hash(m, 31)) * (p == 0 ? .8f : 1)));
		}
		blisters = l.toArray(Blister[]::new);
		Arrays.fill(near, (short) -1);
		for (int k = 0; k < c.n; k++) {
			for (int b = 0; b < blisters.length; b++) {
				int o = blisters[b].cell;
				if (c.part[o] != c.part[k]) {
					continue;
				}
				float d = Goo.len(c.x[o] - c.x[k], c.y[o] - c.y[k], c.z[o] - c.z[k]);
				if (d >= blisters[b].r) {
					continue;
				}
				for (int i = 0; i < 5; i++) {
					int at = k * 5 + i;
					if (near[at] < 0 || d < nearBy[at]) {
						for (int j = k * 5 + 4; j > at; j--) {
							near[j] = near[j - 1];
							nearBy[j] = nearBy[j - 1];
						}
						near[at] = (short) b;
						nearBy[at] = d;
						break;
					}
				}
			}
			cover[k] = c.part[k] == 0 ? 2.36f + .1f * c.lump[k] : 2.2f + .16f * c.lump[k];
			beat[k] = tree.time[k] * .5f;
			ache[k] = .6f + .5f * tree.time[k] / far;
			done[k] = (c.part[k] == 0 ? 3.34f : 3.23f) + .16f * c.lump[k];
		}
		int[] d = c.pick(34, k -> true, 31);
		drops = new Drop[d.length];
		for (int i = 0; i < d.length; i++) {
			drops[i] = new Drop(d[i], i < 22 ? 2.54f + .1f * hash(i, 2) : 1.4f + .8f * hash(i, 2), i < 22 ? 34 : 10, i < 22 ? 10 : 6, .28f + .34f * hash(i, 6));
		}
		beats = new Beat[] { new Beat(.1f, SoundEvents.WARDEN_HEARTBEAT, .8f, .7f, true), new Beat(.7f, SoundEvents.WARDEN_HEARTBEAT, .8f, .8f, false),
				new Beat(1.15f, SoundEvents.SLIME_SQUISH, .6f, .5f, true), new Beat(1.3f, SoundEvents.WARDEN_HEARTBEAT, .9f, .9f, false),
				new Beat(1.6f, SoundEvents.SLIME_SQUISH, .6f, .6f, false), new Beat(1.95f, SoundEvents.SLIME_SQUISH, .7f, .7f, false),
				new Beat(2.25f, SoundEvents.SCULK_BLOCK_SPREAD, .7f, .6f, true), new Beat(OUT, SoundEvents.SLIME_ATTACK, .9f, .5f, true),
				new Beat(OUT + .01f, SoundEvents.SCULK_BLOCK_BREAK, .9f, .6f, false), new Beat(SNAP, SoundEvents.HONEY_BLOCK_BREAK, .9f, .5f, false) };
		finish();
	}

	@Override
	void field(int k, float t, Out o) {
		float a = t - vein[k], h = 0;
		if (a > 0) {
			o.v = .9f * cl(a * 9) * (.8f + .2f * sin(t * 11 - beat[k]));
		}
		o.v = Math.max(o.v, .34f * sm(t - ache[k]));
		for (int i = k * 5, e = i + 5; i < e && near[i] >= 0; i++) {
			Blister s = blisters[near[i]];
			float b = t - s.t;
			if (b <= 0) {
				continue;
			}
			float r = s.r * (.25f * cl(b / .1f) + .75f * sm((b - .05f) / .7f)), d = nearBy[i];
			if (d < r) {
				float high = s.h * back(b / .34f) * (1 + .14f * sin(t * 15 + near[i] * 2)) * Math.min(1, (r - .45f) / 1.3f);
				h = Math.max(h, high * (float) Math.sqrt(1 - d * d / r / r) + .12f);
			}
		}
		float j = sm((t - cover[k] + .1f) / .2f);
		if (j > 0) {
			h = Math.max(h, j * (.85f + .5f * c.lump[k]) + .35f * j * sin(t * 16 + c.y[k] * 1.1f + c.x[k]));
		}
		o.h = h * (1 - .45f * sm((t - SNAP) / .12f));
		float w = c.part[k] == 0 ? .26f : .3f;
		o.s = sm((t - (done[k] - w)) / w);
	}

	@Override
	void extra(GooPen pen, GooRig rig, float t, Ground ground) {
		float g = t < OUT || t > FLAT ? 0 : t < SNAP ? back((t - OUT) / (HELD - OUT)) * (1 + .05f * sin(t * 70)) : 1 - sm((t - SNAP) / (FLAT - SNAP));
		if (g <= .02f) {
			return;
		}
		float w = .95f * cl(g * 2.4f);
		for (Blister b : blisters) {
			int p = c.part[b.cell];
			float l = b.reach * g;
			float[] d = rig.dir(p, b.dir[0], b.dir[1], b.dir[2]), a = rig.on(b.cell, .3f);
			pen.tube(new float[][] { a, out(a, d, l * .35f), out(a, d, l * .72f), out(a, d, l) }, w, w * .62f, w * .28f, .05f);
		}
	}

	private static float[] out(float[] a, float[] d, float l) {
		return new float[] { a[0] + d[0] * l, a[1] + d[1] * l, a[2] + d[2] * l };
	}

	private static float jolt(float t) {
		return sin(t * 47) * .5f * sm((t - .6f) / .8f) * (1 - sm((t - 2.9f) / .15f));
	}

	@Override
	void pose(float t, float[][] p) {
		float j = jolt(t);
		set(p[0], key(t, 0, 0, .3f, -4, .9f, -16, 1.6f, -22, 2.3f, -26, 2.5f, -27, 2.64f, 12, 2.92f, 13, 3.1f, 2, 3.75f, -5, 3.98f, -15, 4.5f, -9) + j * 1.6f, 0,
				jolt(t + .3f) * 1.2f);
		set(p[1], key(t, 0, 0, .3f, -20, .9f, -16, 1.6f, -22, 2.5f, -26, 2.64f, 17, 2.92f, 16, 3.15f, -12, 3.75f, -4, 3.98f, 16, 4.5f, 6) + j * 3,
				key(t, .5f, 0, .9f, 13, 1.3f, -13, 1.7f, 8, 2.2f, 0), 0);
		set(p[2], key(t, 0, 0, .35f, 40, .9f, 62, 1.3f, 44, 2.3f, 36, 2.5f, 40, 2.64f, -16, 2.92f, -14, 3.2f, 0, 3.75f, 4, 4, -22, 4.5f, 8) + j * 3, 0,
				key(t, 0, -3, .35f, 14, .9f, 10, 1.3f, 8, 2.5f, 20, 2.64f, -66, 2.92f, -62, 3.2f, -14, 3.75f, -10, 4, -42, 4.5f, -16));
		set(p[3], key(t, 0, 0, .5f, 24, 1, 56, 1.5f, 48, 2.3f, 38, 2.5f, 42, 2.64f, -16, 2.92f, -14, 3.2f, 0, 3.75f, 4, 4, -22, 4.5f, 8) - j * 3, 0,
				key(t, 0, 3, .5f, -4, 1, -10, 2.5f, -20, 2.64f, 66, 2.92f, 62, 3.2f, 14, 3.75f, 10, 4, 42, 4.5f, 16));
		set(p[4], key(t, 0, 0, 1.6f, 10, 2.5f, 12, 2.64f, -6, 3.1f, -2, 3.75f, -4, 4, -7), 0, key(t, 0, 0, 1.6f, -4, 2.64f, -9, 3.2f, -4, 4, -9));
		set(p[5], key(t, 0, 0, 1.6f, 2, 2.5f, 4, 2.64f, 8, 3.1f, 4, 3.75f, 5, 4, 9), 0, key(t, 0, 0, 1.6f, 4, 2.64f, 9, 3.2f, 4, 4, 9));
	}
}
