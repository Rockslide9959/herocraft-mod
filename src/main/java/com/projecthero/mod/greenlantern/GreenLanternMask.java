package com.projecthero.mod.greenlantern;

/**
 * v0.18.11, explicit user request ("make it so that you're able to change the suit part separate from the mask"): the masks a
 * Lantern can wear with any suit. A mask is the head part (rows 0..15) of the suit texture it came with, so it is cut from that
 * suit's own skin. Append only: the ordinal is saved ({@link GreenLanternLook}).
 */
public enum GreenLanternMask {
	CORPS("corps", GreenLanternSuitStyle.CORPS),
	HAL("classic", GreenLanternSuitStyle.CLASSIC),
	HAL_MODERN("hal_modern", GreenLanternSuitStyle.HAL_MODERN),
	KYLE("midnight", GreenLanternSuitStyle.MIDNIGHT);

	private final String id;
	private final GreenLanternSuitStyle source;

	GreenLanternMask(String id, GreenLanternSuitStyle source) {
		this.id = id;
		this.source = source;
	}

	public String id() {
		return id;
	}

	/** The suit whose texture holds this mask. */
	public GreenLanternSuitStyle source() {
		return source;
	}

	/** {@code screen.projecthero.green_lantern_suit.mask.<id>}. */
	public String nameKey() {
		return "screen.projecthero.green_lantern_suit.mask." + id;
	}

	/** The mask that came with {@code suit}, or null for the suits that leave the face bare. */
	public static GreenLanternMask of(GreenLanternSuitStyle suit) {
		for (GreenLanternMask m : values()) {
			if (m.source == suit) {
				return m;
			}
		}
		return null;
	}

	public static GreenLanternMask byOrdinal(int ordinal) {
		GreenLanternMask[] all = values();
		return ordinal >= 0 && ordinal < all.length ? all[ordinal] : CORPS;
	}
}
