package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.GooCells.BODY;
import static com.projecthero.mod.client.symbiote.suitup.GooCells.HEAD;
import static com.projecthero.mod.client.symbiote.suitup.GooCells.R_LEG;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.client.symbiote.SymbioteSuitTint;
import com.projecthero.mod.symbiote.SymbioteSuitStyle;

import net.minecraft.resources.ResourceLocation;

/** v0.18.12: what the goo turns into, square by square: one suit texture's colours, and where its eyes, emblem and mouth are. */
final class SuitSkin {
	/** The Normal host's suit, the Black Suit (skin-tight) and Agent Venom. */
	enum Kind {
		HOST, BLACK, VENOM
	}

	private static final int[] CLASSIC = { 0xFF0A0B12, 0xFF11141F, 0xFF1C2030, 0xFF31374F, 0xFF6C7592 };

	final Kind kind;
	/** Has the jaw and teeth (the Lethal Protector)? */
	final boolean maw;
	/** The whole texture at 128 px, ABGR. */
	final int[] px = new int[128 * 128];
	/** Per square: colour (ARGB) of the base layer, of the raised layer (0 = nothing there), and the one seen from outside. */
	final int[] base, shell, seen;
	/** How high the base layer stands on each square (px). */
	final float[] rest;
	final boolean[] eye, emblem, mouth;
	/** When in the opening of the eyes / the emblem this square shows. */
	final float[] eyeOrder, emblemOrder;
	/** The goo's five flat tones, dark to light (ARGB). */
	final int[] tones;

	private SuitSkin(Kind kind, boolean maw, int primary) {
		GooCells c = GooCells.get();
		this.kind = kind;
		this.maw = maw;
		base = new int[c.n];
		shell = new int[c.n];
		seen = new int[c.n];
		rest = new float[c.n];
		eye = new boolean[c.n];
		emblem = new boolean[c.n];
		mouth = new boolean[c.n];
		eyeOrder = new float[c.n];
		emblemOrder = new float[c.n];
		tones = kind == Kind.HOST ? tones(primary) : CLASSIC;
	}

	/** How high the raised layer stands over part {@code p}. */
	float shellHeight(int p) {
		return switch (kind) {
			case HOST -> p == HEAD ? .62f : .55f;
			case BLACK -> .29f;
			case VENOM -> p == HEAD ? .8f : .55f;
		};
	}

	/** Wet goo in the suit's own body colour: dark, the colour itself, then a few steps toward a pale tint of it. */
	static int[] tones(int rgb) {
		float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f, m = Math.max(r, Math.max(g, b));
		boolean dark = m < .03f;
		int gloss = (int) ((.72f + .28f * (dark ? .82f : r / m)) * 255) << 16 | (int) ((.72f + .28f * (dark ? .86f : g / m)) * 255) << 8
				| (int) ((.72f + .28f * (dark ? 1f : b / m)) * 255);
		return new int[] { Goo.dark(rgb, .5f), Goo.dark(rgb, .9f), Goo.mix(rgb, gloss, .04f), Goo.mix(rgb, gloss, .14f), Goo.mix(rgb, gloss, .42f) };
	}

	static int argb(int abgr) {
		return abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
	}

	/** Reads {@code texture} (any multiple of 64 px on the player-skin layout), or null when it can't be. Render thread. */
	static SuitSkin read(ResourceLocation texture, Kind kind, int primary) {
		NativeImage img = SymbioteSuitTint.image(texture).orElseGet(() -> SymbioteSuitTint.read(texture));
		if (img == null) {
			return null;
		}
		boolean lethal = kind == Kind.HOST && SymbioteSuitTint.artStyle() == SymbioteSuitStyle.LETHAL_PROTECTOR;
		SuitSkin s = new SuitSkin(kind, lethal, primary);
		int w = img.getWidth(), h = img.getHeight();
		for (int i = 0; i < s.px.length; i++) {
			s.px[i] = img.getPixelRGBA(i % 128 * w / 128, i / 128 * h / 128);
		}
		img.close();
		int[] what = new int[s.px.length]; // the tint mask's "which colour" channel
		if (kind == Kind.HOST) {
			NativeImage mask = SymbioteSuitTint.read(lethal ? SymbioteSuitTint.LETHAL_MASK : SymbioteSuitTint.MASK);
			if (mask != null) {
				for (int i = 0; i < what.length; i++) {
					int p = mask.getPixelRGBA(i % 128 * mask.getWidth() / 128, i / 128 * mask.getHeight() / 128);
					what[i] = p >>> 24 == 0 ? 0 : p >> 16 & 0xFF;
				}
				mask.close();
			}
		}
		GooCells c = GooCells.get();
		float[][] mid = new float[2][4];
		for (int k = 0; k < c.n; k++) {
			int p = c.part[k], f = c.face[k], b = s.px[c.base[k]], o = s.px[c.shell[k]];
			boolean up = o >>> 24 > 127;
			s.base[k] = b >>> 24 > 127 ? argb(b) | 0xFF000000 : s.tones[1];
			s.shell[k] = up ? argb(o) | 0xFF000000 : 0;
			s.rest[k] = .3f;
			if (lethal && f == 3) { // the raised chest and thigh plates
				float x = Math.abs(c.x[k]), y = c.y[k];
				if (p == BODY && x < 3.87f && y > 18.38f && y < 22.52f) {
					s.rest[k] = .74f;
					up = false;
				} else if (p >= R_LEG && y > 6.9f && y < 10.7f && x > .15f && x < 3.65f) {
					s.rest[k] = .65f;
					up = false;
				}
			}
			s.seen[k] = up ? s.shell[k] : s.base[k];
			int m = what[up ? c.shell[k] : c.base[k]];
			s.eye[k] = p == HEAD && (kind == Kind.HOST ? m >= 192 : f == 3 && Goo.lum(s.seen[k]) > 185);
			s.emblem[k] = p != HEAD && m >= 64 && m < 192;
			s.emblemOrder[k] = Math.min(1, Goo.len(c.x[k], (c.y[k] - 18.5f) * .8f, 0) / 8) * .85f + .15f * Goo.hash(k, p);
			s.mouth[k] = lethal && p == HEAD && c.y[k] < 26.4f && (f == 3 || (f == 2 || f == 4) && c.z[k] < -.8f);
			if (s.eye[k]) {
				float[] e = mid[c.x[k] > 0 ? 1 : 0];
				e[0] += c.x[k];
				e[1] += c.y[k];
				e[2] += c.z[k];
				e[3]++;
			}
		}
		for (int k = 0; k < c.n; k++) {
			if (s.eye[k]) {
				float[] e = mid[c.x[k] > 0 ? 1 : 0];
				s.eyeOrder[k] = Math.abs(c.y[k] - e[1] / e[3]) / 2.6f + Math.abs(c.x[k] - e[0] / e[3]) * .05f + Math.abs(c.z[k] - e[2] / e[3]) * .05f;
			}
		}
		return s;
	}
}
