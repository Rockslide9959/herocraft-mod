package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.12: what a suit that nobody has painted a pet look for wears on a pet: clean plates in its own two colours, its own face, chest and
 * reactor. Only sums on ARGB pixels (no Minecraft in here). The plan per animal is {@code plan.png}, written by {@code petarmor/skin.js}:
 * blue says what a pixel is, red and green which.
 */
final class PetPlainPaint {
	private static final int JOINT = 50, LAMP = 30, MAIN = 100, TRIM = 110, SKIN = 200, FACE = 210;
	private static final float[] SHADE = { 1.13f, 1f, 0.8f, 0.58f }, DARK = { 1.15f, 0.9f, 0.7f, 0.45f };
	/** For a suit without a skin of this shape. */
	private static final int[] GREY = { 0xB0, 0xB4, 0xBC }, STEEL = { 0x62, 0x68, 0x74 }, WHITE = { 255, 250, 220 };

	private final int[] skin, lamps;
	private final int size;
	private final int[] main, trim, dark, lamp;

	/** {@code skin}, {@code lamps}: the suit's own, {@code size} pixels square (64 or a multiple), or null. */
	PetPlainPaint(int[] skin, int[] lamps, int size) {
		this.skin = skin;
		this.lamps = lamps;
		this.size = size;
		List<int[]> own = new ArrayList<>(), body = new ArrayList<>();
		for (int y = 16; y < 48 && skin != null; y++) { // body, right leg and right arm, both layers
			for (int x = 0; x < 56; x++) {
				int c = at(skin, x, y);
				if (c >>> 24 > 100 && !lit(x, y)) {
					own.add(rgb(c));
					if (x >= 16 && x < 40) {
						body.add(rgb(c));
					}
				}
			}
		}
		main = own.isEmpty() ? GREY : most(own, null);
		int[] second = own.isEmpty() ? STEEL : most(own, main);
		trim = second == null ? new int[] { lighter(main[0]), lighter(main[1]), lighter(main[2]) } : second;
		body.sort((a, b) -> Float.compare(lum(a), lum(b)));
		dark = body.isEmpty() ? STEEL : body.get(body.size() / 10);
		lamp = lamp();
	}

	private static int lighter(int c) {
		return Math.min(255, c * 3 / 4 + 80);
	}

	private int at(int[] image, int x, int y) {
		int k = size / 64;
		return image[(y * k + k / 2) * size + x * k + k / 2];
	}

	private boolean lit(int x, int y) {
		int g = lamps == null ? 0 : at(lamps, x, y);
		return g >>> 24 > 20 && lum(rgb(g)) > 20f;
	}

	private static int[] rgb(int c) {
		return new int[] { c >> 16 & 255, c >> 8 & 255, c & 255 };
	}

	private static float lum(int[] c) {
		return c[0] * 0.3f + c[1] * 0.59f + c[2] * 0.11f;
	}

	private static float apart(int[] a, int[] b, float by) {
		float n = 0f;
		for (int i = 0; i < 3; i++) {
			n += (a[i] - b[i] * by) * (a[i] - b[i] * by);
		}
		return n;
	}

	/** The colour most of the suit is near to; with {@code but}, of what is another colour than that and not just a shade of it. Null = there is none. */
	private static int[] most(List<int[]> own, int[] but) {
		int[] best = null;
		int many = but == null ? 0 : 11;
		for (int[] c : own) {
			if (but != null && (apart(c, but, (lum(c) + 1f) / (lum(but) + 1f)) < 1800f ? apart(c, but, 1f) < 12000f : apart(c, but, 1f) < 4000f)) {
				continue;
			}
			int n = 0;
			for (int[] o : own) {
				n += apart(c, o, 1f) < 1600f ? 1 : 0;
			}
			if (n > many) {
				many = n;
				best = c;
			}
		}
		return best;
	}

	/** Its lights: the most colourful of them. */
	private int[] lamp() {
		int[] best = null;
		for (int y = 0; y < 64 && lamps != null; y++) {
			for (int x = 0; x < 64; x++) {
				int[] c = rgb(at(lamps, x, y));
				if (lit(x, y) && (best == null || spread(c) > spread(best))) {
					best = c;
				}
			}
		}
		return best == null ? WHITE : best;
	}

	private static int spread(int[] c) {
		return Math.max(c[0], Math.max(c[1], c[2])) - Math.min(c[0], Math.min(c[1], c[2]));
	}

	/** An animal's plan -> its plates and their lights. */
	int[][] paint(int[] plan) {
		int[] plates = new int[plan.length], glow = new int[plan.length];
		for (int i = 0; i < plan.length; i++) {
			int c = plan[i], what = (c & 255) / 10 * 10, more = (c & 255) % 10, a = c >> 16 & 255, b = c >> 8 & 255;
			if (c >>> 24 == 0) {
				continue;
			}
			float shade = more == 1 ? 0.78f : more == 2 ? 1.08f : 1f;
			switch (what) {
				case JOINT -> plates[i] = argb(dark, DARK[a & 3] * shade, 0);
				case LAMP -> {
					plates[i] = argb(lamp, 0.5f * shade, 127);
					glow[i] = argb(lamp, 0.55f, 0);
				}
				case MAIN -> plates[i] = argb(main, SHADE[a & 3], 0);
				case TRIM -> plates[i] = argb(trim, SHADE[a & 3], 0);
				default -> {
					int at = skin == null ? -1 : top(a & 63, b & 63, what == FACE);
					plates[i] = at < 0 ? argb(what == FACE ? trim : main, shade, 0) : argb(rgb(at(skin, at & 63, at >> 6)), shade, 0);
					if (at >= 0 && more != 1 && lit(at & 63, at >> 6)) {
						glow[i] = argb(rgb(at(lamps, at & 63, at >> 6)), 0.55f, 0);
					}
				}
			}
		}
		return new int[][] { plates, glow };
	}

	/** The outermost pixel there is over (x, y) of the inner layer: y * 64 + x. */
	private int top(int x, int y, boolean face) {
		int outer = y < 16 ? y * 64 + x + 32 : y < 32 ? (y + 16) * 64 + x : x < 32 ? y * 64 + x - 16 : y * 64 + x + 16;
		for (int at : new int[] { face ? (y - 8) * 64 + x + 48 : -1, outer, y * 64 + x }) {
			if (at >= 0 && at < 4096 && at(skin, at & 63, at >> 6) >>> 24 > 100) {
				return at;
			}
		}
		return -1;
	}

	private static int argb(int[] c, float by, int plus) {
		int o = 0xFF;
		for (int q : c) {
			o = o << 8 | Math.max(0, Math.min(255, Math.round(q * by) + plus));
		}
		return o;
	}
}
