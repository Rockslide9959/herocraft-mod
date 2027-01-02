package com.projecthero.mod.client.symbiote.suitup;

/** v0.18.12: small maths shared by the Symbiote suit-ups (the same curves and noise the preview films were made with). */
final class Goo {
	private Goo() {
	}

	static float hash(double a, double b, double c) {
		double h = Math.sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453;
		return (float) (h - Math.floor(h));
	}

	static float hash(double a, double b) {
		return hash(a, b, 0);
	}

	static float cl(float x) {
		return x < 0f ? 0f : Math.min(x, 1f);
	}

	static float cl(float x, float a, float b) {
		return x < a ? a : Math.min(x, b);
	}

	static float sm(float x) {
		x = cl(x);
		return x * x * (3f - 2f * x);
	}

	static float lp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Goes past 1 and comes back. */
	static float back(float x) {
		x = cl(x) - 1f;
		return 1f + 3.2f * x * x * x + 2.2f * x * x;
	}

	private static final float[] BELL = new float[1025];

	static {
		for (int i = 0; i < BELL.length; i++) {
			BELL[i] = (float) Math.exp(-i * 12 / 1024.);
		}
	}

	static float bump(float x, float w) {
		float q = x / w;
		q *= q;
		return q >= 12f ? 0f : BELL[(int) (q * (1024 / 12f))];
	}

	static float sin(float x) {
		return net.minecraft.util.Mth.sin(x);
	}

	static float cos(float x) {
		return net.minecraft.util.Mth.cos(x);
	}

	/** Eased keyframes: {@code k} = time, value, time, value ... */
	static float key(float t, float... k) {
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < k.length; i += 2) {
			if (t <= k[i]) {
				return lp(k[i - 1], k[i + 1], sm((t - k[i - 2]) / (k[i] - k[i - 2])));
			}
		}
		return k[k.length - 1];
	}

	/** Smooth value noise, 0 .. 1. */
	static float vn(float x, float y, float z) {
		double X = Math.floor(x), Y = Math.floor(y), Z = Math.floor(z);
		float a = sm((float) (x - X)), b = sm((float) (y - Y)), c = sm((float) (z - Z));
		float r = 0f;
		for (int i = 0; i < 8; i++) {
			int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
			r += hash(X + dx + .5, Y + dy + .5, Z + dz + .5) * (dx == 1 ? a : 1 - a) * (dy == 1 ? b : 1 - b) * (dz == 1 ? c : 1 - c);
		}
		return r;
	}

	static float len(float x, float y, float z) {
		return (float) Math.sqrt(x * x + y * y + z * z);
	}

	static float[] nrm(float x, float y, float z) {
		float l = len(x, y, z);
		return l < 1e-6f ? new float[] { 0, 1, 0 } : new float[] { x / l, y / l, z / l };
	}

	static float[] mix(float[] a, float[] b, float t) {
		return new float[] { lp(a[0], b[0], t), lp(a[1], b[1], t), lp(a[2], b[2], t) };
	}

	/** RGB mix, opaque ARGB out. */
	static int mix(int a, int b, float t) {
		if (t <= 0f) {
			return a | 0xFF000000;
		}
		if (t >= 1f) {
			return b | 0xFF000000;
		}
		int k = (int) (t * 256f), q = 256 - k;
		int rb = ((a & 0xFF00FF) * q + (b & 0xFF00FF) * k) >>> 8 & 0xFF00FF;
		int g = ((a & 0xFF00) * q + (b & 0xFF00) * k) >>> 8 & 0xFF00;
		return 0xFF000000 | rb | g;
	}

	static int dark(int c, float k) {
		return 0xFF000000 | (int) ((c >> 16 & 0xFF) * k) << 16 | (int) ((c >> 8 & 0xFF) * k) << 8 | (int) ((c & 0xFF) * k);
	}

	static int lum(int rgb) {
		return ((rgb >> 16 & 0xFF) * 299 + (rgb >> 8 & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
	}

	// ---- the goo's light: fixed to the wearer, five flat tones, nothing that moves over it
	private static final float[] SUN = nrm(-.5f, 1f, -.62f), FILL = nrm(.8f, .35f, -.3f), BACK = nrm(-.35f, .45f, .85f);
	private static final float[] HALF = nrm(SUN[0], SUN[1] + .15f, SUN[2] - 1f), HALF_BACK = nrm(-.1f, .55f, 1f);

	private static float dot(float[] a, float x, float y, float z) {
		return Math.max(0f, a[0] * x + a[1] * y + a[2] * z);
	}

	/** 0 (darkest) .. 4 for a unit normal in the wearer's space (x to their left, y up, z to their back). */
	static int tone(float x, float y, float z) {
		float h = dot(HALF, x, y, z), hb = dot(HALF_BACK, x, y, z);
		if (h > .98518f || hb > .98940f) {
			return 4;
		}
		float a = dot(SUN, x, y, z) * .8f + dot(FILL, x, y, z) * .35f + dot(BACK, x, y, z) * .42f;
		return h > .96133f || hb > .96728f || a > .86f ? 3 : a > .5f ? 2 : a > .16f ? 1 : 0;
	}
}
