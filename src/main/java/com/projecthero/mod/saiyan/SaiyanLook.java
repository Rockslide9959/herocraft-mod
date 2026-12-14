package com.projecthero.mod.saiyan;

/**
 * v0.18.2: the visual style ids of the Saiyan revamp, looks only (no numbers, no unlocks). Each has its own aura (the client's
 * {@code SaiyanAuraStyle}, one per constant) and a tail colour. A playable form picks its look with {@link SaiyanForm#look()}; Kaioken is
 * a level (1 to 3) laid over any form's look, see {@link #kaioken}. The ids are {@link SaiyanForm#key}s, so a form that can't be entered
 * yet has its look ready here.
 */
public enum SaiyanLook {
	/** Base: no aura until he charges (white Ki). The tail is brown. */
	BASE("base", 0x6B4423),
	KAIOKEN_1("kaioken_1", 0xC0352C),
	KAIOKEN_2("kaioken_2", 0xCE2A24),
	KAIOKEN_3("kaioken_3", 0xDE1C1C),
	SSJ("ssj", 0xFFCF3A),
	/** Full Power Super Saiyan: a calmer, paler gold. */
	SSJ_FULL_POWER("ssj_full", 0xFFE08A),
	SSJ2("ssj2", 0xFFDE2E),
	SSJ3("ssj3", 0xF7B81E),
	SSJ4("ssj4", 0xB3202E),
	SSG("ssg", 0xE2345A),
	SSB("ssb", 0x35BDF8),
	/** Blue flame inside a red one; the tail stays blue. */
	SSB_KAIOKEN("ssb_kaioken", 0x35BDF8),
	UI_SIGN("ui_sign", 0x7F90B4),
	UI_MASTERED("mastered_ui", 0xDCE4EE),
	/** v0.18.7 Vegeta path: Blue Evolved's deeper blue. */
	SSB_EVOLVED("ssb_evolved", 0x1E46C8),
	/** v0.18.7 Vegeta path: Ultra Ego's purple. */
	ULTRA_EGO("ultra_ego", 0x8A3CD8);

	private static final SaiyanLook[] ALL = values();

	public final String id;
	/** RGB. */
	public final int tailColor;

	SaiyanLook(String id, int tailColor) {
		this.id = id;
		this.tailColor = tailColor;
	}

	/** The look with this id, or {@link #BASE}. */
	public static SaiyanLook byId(String id) {
		for (SaiyanLook l : ALL) {
			if (l.id.equals(id)) {
				return l;
			}
		}
		return BASE;
	}

	/** Kaioken's look at {@code level} (1 to 3), or null at 0. */
	public static SaiyanLook kaioken(int level) {
		return level <= 0 ? null : level == 1 ? KAIOKEN_1 : level == 2 ? KAIOKEN_2 : KAIOKEN_3;
	}
}
