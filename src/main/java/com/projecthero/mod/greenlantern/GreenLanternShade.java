package com.projecthero.mod.greenlantern;

/**
 * v0.18.11, explicit user request ("5 different shades of green from the suits ... applicable to every suit"): the greens a suit
 * and its mask can be drawn in. Hue (degrees), saturation and average lightness were measured from the suit each shade is named
 * after in the comments (Emerald: from the Hal Jordan suit this version replaced). Append only: the ordinal is saved.
 */
public enum GreenLanternShade {
	/** Each suit's (and mask's) own colours. */
	ORIGINAL("original", 0f, 0f, 0f),
	/** Default suit. */
	DARK("dark", 128f, 0.40f, 0.165f),
	/** Corps Uniform. */
	BRIGHT("bright", 125f, 0.62f, 0.35f),
	/** John Stewart. */
	SOFT("soft", 153f, 0.40f, 0.30f),
	/** Hal Jordan (the skin before v0.18.11). */
	EMERALD("emerald", 156f, 0.92f, 0.20f),
	/** Guy Gardner. */
	RICH("rich", 138f, 0.90f, 0.24f);

	private final String id;
	public final float hue;
	public final float saturation;
	public final float lightness;

	GreenLanternShade(String id, float hue, float saturation, float lightness) {
		this.id = id;
		this.hue = hue;
		this.saturation = saturation;
		this.lightness = lightness;
	}

	/** {@code screen.projecthero.green_lantern_suit.shade.<id>}. */
	public String nameKey() {
		return "screen.projecthero.green_lantern_suit.shade." + id;
	}

	public static GreenLanternShade byOrdinal(int ordinal) {
		GreenLanternShade[] all = values();
		return ordinal >= 0 && ordinal < all.length ? all[ordinal] : ORIGINAL;
	}

	/** Is this colour one of a suit's greens (and not its black, white, gloves, symbol or lenses)? {@code l}: lightness. */
	public static boolean isGreen(float h, float s, float l) {
		return h > 75f && h < 185f && s > 0.18f && l > 0.06f && l < 0.60f;
	}

	/** This shade's lightness for a green texel of lightness {@code l} on a texture whose greens average {@code mean}. */
	public float lightnessFor(float l, float mean) {
		return Math.min(0.85f, lightness * (float) Math.pow(l / Math.max(0.01f, mean), 0.95));
	}

	/** {h (0..360), s, l} of an RGB colour. */
	public static float[] hsl(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255f, g = ((rgb >> 8) & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min, l = (max + min) / 2f, h = 0f;
		if (d > 0f) {
			h = max == r ? ((g - b) / d) % 6f : max == g ? (b - r) / d + 2f : (r - g) / d + 4f;
			h = (h * 60f + 360f) % 360f;
		}
		return new float[] { h, d > 0f ? d / (1f - Math.abs(2f * l - 1f)) : 0f, l };
	}

	/** RGB (no alpha) of a hue / saturation / lightness. */
	public static int rgb(float h, float s, float l) {
		float a = s * Math.min(l, 1f - l);
		return channel(h, l, a, 0f) << 16 | channel(h, l, a, 8f) << 8 | channel(h, l, a, 4f);
	}

	private static int channel(float h, float l, float a, float n) {
		float k = (n + h / 30f) % 12f;
		return Math.max(0, Math.min(255, Math.round(255f * (l - a * Math.max(-1f, Math.min(Math.min(k - 3f, 9f - k), 1f))))));
	}
}
