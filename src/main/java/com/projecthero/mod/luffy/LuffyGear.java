package com.projecthero.mod.luffy;

/**
 * v0.18.7 Luffy: the seven Gears (H = the Gear wheel). Each changes every move ({@link LuffyMoves}); this holds what the Gear itself
 * does to the body. Ids are saved: never reorder or rename them.
 */
public enum LuffyGear {
	/** The rubber body itself: long reach, swinging. */
	BASE("base", 0xE04A3A, 0f, 0.0, false, false),
	/** Pumped blood: pink skin, steam, 40% faster, Jet moves. Drains stamina over time. */
	GEAR2("gear2", 0xFF7FA6, 1.25f, 0.40, false, false),
	/** Bone balloon: the giant inflated fist / foot. Slow; every move costs a lot. */
	GEAR3("gear3", 0xE8A64A, 0f, -0.15, false, false),
	/** Gear 4 Boundman: the bulky bouncing body, Kong punches, bounce flight. */
	BOUNDMAN("boundman", 0xC8402A, 2.5f, 0.10, true, false),
	/** Gear 4 Snakeman: slimmer, black arms, fast homing and bending punches. */
	SNAKEMAN("snakeman", 0x9A2E5E, 2.5f, 0.25, true, false),
	/** Gear 4 Tankman: round and swollen; absorbs hits and fires them back. */
	TANKMAN("tankman", 0xE07A2A, 2.5f, -0.30, true, false),
	/** Gear 5 (Nika): the cartoon body. Stamina burns very fast, then 60 s exhausted. */
	GEAR5("gear5", 0xF4F1E8, 4.0f, 0.30, false, true);

	public final String key;
	/** The Gear's colour (HUD, wheel, particles). */
	public final int colour;
	/** Stamina a second just for being in it. */
	public final float drain;
	/** Walking speed change (+0.4 = 40% faster). */
	public final double speed;
	/** One of the three Gear 4 forms (the 30 s lockout after). */
	public final boolean fourth;
	public final boolean fifth;

	LuffyGear(String key, int colour, float drain, double speed, boolean fourth, boolean fifth) {
		this.key = key;
		this.colour = colour;
		this.drain = drain;
		this.speed = speed;
		this.fourth = fourth;
		this.fifth = fifth;
	}

	public String nameKey() {
		return "projecthero.luffy.gear." + key;
	}

	public String descKey() {
		return "projecthero.luffy.gear." + key + ".desc";
	}

	/** The GeckoLib body forms (Gear 4 x3, Gear 5); the rest use the player model. */
	public boolean customBody() {
		return fourth || fifth;
	}

	public static LuffyGear byKey(String key) {
		for (LuffyGear g : values()) {
			if (g.key.equals(key)) {
				return g;
			}
		}
		return BASE;
	}

	public static LuffyGear byOrdinal(int i) {
		LuffyGear[] v = values();
		return i >= 0 && i < v.length ? v[i] : BASE;
	}
}
