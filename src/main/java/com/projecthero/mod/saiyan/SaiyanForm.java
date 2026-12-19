package com.projecthero.mod.saiyan;

import java.util.Locale;

/**
 * v0.18.2 Saiyan forms: every form, its numbers and its colours. Shared by the server and the client.
 *
 * <p><b>Power %</b> ({@link #power}) is the one strength number: it places every move inside that move's fixed damage and
 * knockback range ({@link Saiyan#powered}). {@link #tough} is how much less damage it takes. {@link #entryKi} is 0 for every form since v0.18.5 (user: "Drain only, moves free too": transforming is free), {@link #drain} is Ki a second while it lasts,
 * {@link #burn} health a second (never below 1 heart, never a kill).
 * v0.18.5 (user: "great ape and golden great ape shouldnt use ki for their transformations"): both apes cost and drain no Ki; their
 * own timers end them.
 *
 * <p>{@link #key} is the stable id: saves, lang names ({@code projecthero.saiyan.form.<key>}), commands and the aura styles all use
 * it. Never rename one.
 */
public enum SaiyanForm {
	BASE("base", Line.NONE, 0f, 0.25f, 0f, 0f, 0f, 0xFF1C1A1A, 0xFFEFF4FF),
	// v0.18.5 (user): the Ki bar went from 200 to 100, so every entry and drain below is half what it was; each form lasts as long.
	// v0.18.5 Kaioken rework (user: "build the kaioken rework please"): ONE Kaioken form, always entered at x2 (3 Ki); Z raises it a step,
	// holding Z lowers it (SaiyanKaioken). The steps are these constants: kaioken_1/2/3 keep their old keys as x2/x3/x4 (so old saves in
	// Kaioken II or III load at x3 or x4), and x10 / x20 are appended at the end of the enum so no ordinal moves.
	KAIOKEN_1("kaioken_1", Line.KAIOKEN, 0.15f, 0.25f, 0f, 1f, 0.5f, 0xFF1C1A1A, 0xFFFF5A4A),
	KAIOKEN_2("kaioken_2", Line.KAIOKEN, 0.25f, 0.25f, 0f, 2f, 1f, 0xFF1C1A1A, 0xFFFF3A2E),
	KAIOKEN_3("kaioken_3", Line.KAIOKEN, 0.35f, 0.25f, 0f, 3f, 1.5f, 0xFF1C1A1A, 0xFFFF1E1E),
	SSJ("ssj", Line.SUPER, 0.30f, 0.40f, 0f, 0.5f, 0f, 0xFFFFD84A, 0xFFFFE066),
	/** Full Power Super Saiyan: replaces SSJ once it is mastered. */
	SSJ_FULL("ssj_full", Line.SUPER, 0.35f, 0.45f, 0f, 0.125f, 0f, 0xFFFFE27A, 0xFFFFEE9A),
	SSJ2("ssj2", Line.SUPER, 0.45f, 0.50f, 0f, 0.75f, 0f, 0xFFFFDC50, 0xFFFFE566),
	SSJ3("ssj3", Line.SUPER, 0.60f, 0.60f, 0f, 1.125f, 0f, 0xFFFFD23C, 0xFFFFD84A),
	SSJ4("ssj4", Line.PRIMAL, 0.65f, 0.65f, 0f, 1.25f, 0f, 0xFF1C1A1A, 0xFFFF4A32),
	/** Super Saiyan God. v0.18.5: unlocked by the Ritual Beacon cutscene (saiyan.scene.GodRitual). */
	SSG("ssg", Line.DIVINE, 0.70f, 0.70f, 0f, 1.25f, 0f, 0xFFD8304A, 0xFFFF5A46),
	/** Super Saiyan Blue. v0.18.5: unlocked by the awakening cutscene (saiyan.scene.BlueAwakening). */
	SSB("ssb", Line.DIVINE, 0.80f, 0.80f, 0f, 1.5f, 0f, 0xFF4AC8FF, 0xFF5AD2FF),
	SSB_KAIOKEN("ssb_kaioken", Line.DIVINE, 0.90f, 0.80f, 0f, 2f, 1.5f, 0xFF4AC8FF, 0xFFFF3A3A),
	UI_SIGN("ui_sign", Line.DIVINE, 0.75f, 0.60f, 0f, 2f, 0f, 0xFF2A2C34, 0xFFC8DCFF),
	MASTERED_UI("mastered_ui", Line.DIVINE, 1.00f, 0.80f, 0f, 2.25f, 0f, 0xFFD8DEE8, 0xFFE8F0FF),
	GREAT_APE("great_ape", Line.APE, 0.50f, 0.50f, 0f, 0f, 0f, 0xFF4A3020, 0xFFC89060),
	GOLDEN_GREAT_APE("golden_great_ape", Line.APE, 0.65f, 0.65f, 0f, 0f, 0f, 0xFFFFD84A, 0xFFFFD84A),
	/** v0.18.5 Kaioken x10: 10 minutes at x4 unlocks it. */
	KAIOKEN_10("kaioken_10", Line.KAIOKEN, 0.45f, 0.25f, 0f, 5f, 2.5f, 0xFF1C1A1A, 0xFFFF1010),
	/** v0.18.5 Kaioken x20: 10 minutes at x10 unlocks it. */
	KAIOKEN_20("kaioken_20", Line.KAIOKEN, 0.55f, 0.25f, 0f, 8f, 4f, 0xFF1C1A1A, 0xFFFF0000),
	/**
	 * v0.18.7 Vegeta path ({@link SaiyanPath}): Super Saiyan Blue Evolved -- a darker, deeper blue, tougher and harder-hitting than Blue,
	 * no health drain. Opens where Blue Kaioken opens on Kakarot's path (15 min in Blue, the same {@code bk} unlock).
	 */
	SSB_EVOLVED("ssb_evolved", Line.DIVINE, 0.90f, 0.85f, 0f, 1.75f, 0f, 0xFF1C46C0, 0xFF2A4CE6),
	/**
	 * v0.18.7 Vegeta path: Ultra Ego, his ultimate. A purple aura and magenta hair (no eye glow since v0.18.8). Every hit taken raises his Power
	 * ({@link SaiyanUltraEgo}); it never auto-dodges. Toughness 0.70 is the bare form: each stack adds 2%, 90% at 10
	 * ({@link SaiyanUltraEgo#tough}). Opens where Ultra Instinct opens on Kakarot's path (the same {@code ui} unlock).
	 */
	ULTRA_EGO("ultra_ego", Line.DIVINE, 0.85f, 0.70f, 0f, 2f, 0f, 0xFFE23CC4, 0xFF9A3CFF);

	/** v0.18.5: the Kaioken steps, bottom to top (x2, x3, x4, x10, x20). */
	public static final SaiyanForm[] KAIOKEN_STEPS = { KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 };
	private static final int[] KAIOKEN_TIMES = { 2, 3, 4, 10, 20 };

	/** The old name of the silver form, for code written before v0.18.2. */
	public static final SaiyanForm ULTRA = MASTERED_UI;

	/** What H steps along. */
	public enum Line {
		NONE, KAIOKEN, SUPER, PRIMAL, DIVINE, APE
	}

	public final String key;
	public final Line line;
	/** 0..1. */
	public final float power;
	/** The share of every hit this form shrugs off, 0..1 ({@code PlayerSaiyanToughnessMixin}). */
	public final float tough;
	public final float entryKi;
	/** Ki a second. */
	public final float drain;
	/** Health a second. */
	public final float burn;
	/** ARGB. */
	public final int hairColor;
	/** ARGB. Base's is the plain white Ki of a charge. */
	public final int auraColor;

	SaiyanForm(String key, Line line, float power, float tough, float entryKi, float drain, float burn, int hairColor, int auraColor) {
		this.key = key;
		this.line = line;
		this.power = power;
		this.tough = tough;
		this.entryKi = entryKi;
		this.drain = drain;
		this.burn = burn;
		this.hairColor = hairColor;
		this.auraColor = auraColor;
	}

	/** Kaioken is burning: I, II, III, or on top of Super Saiyan Blue. */
	public boolean kaioken() {
		return burn > 0f;
	}

	/** 1..5 for the Kaioken steps x2, x3, x4, x10, x20; 0 otherwise. */
	public int kaiokenLevel() {
		for (int i = 0; i < KAIOKEN_STEPS.length; i++) {
			if (KAIOKEN_STEPS[i] == this) {
				return i + 1;
			}
		}
		return 0;
	}

	/** The Kaioken multiplier of this step (2, 3, 4, 10, 20; 0 outside Kaioken). */
	public int kaiokenTimes() {
		int l = kaiokenLevel();
		return l == 0 ? 0 : KAIOKEN_TIMES[l - 1];
	}

	/** Super Saiyan or Full Power Super Saiyan. */
	public boolean firstSuper() {
		return this == SSJ || this == SSJ_FULL;
	}

	public boolean ultra() {
		return this == UI_SIGN || this == MASTERED_UI;
	}

	public boolean ape() {
		return line == Line.APE;
	}

	/** The visual style (aura and tail colour) this form wears. Kaioken I-III burn over Base's; the Great Apes are brown and gold. */
	public SaiyanLook look() {
		return line == Line.KAIOKEN || this == GREAT_APE ? SaiyanLook.BASE : this == GOLDEN_GREAT_APE ? SaiyanLook.SSJ : SaiyanLook.byId(key);
	}

	public String nameKey() {
		return "projecthero.saiyan.form." + key;
	}

	public String shortKey() {
		return nameKey() + ".short";
	}

	/** {@link #BASE} for an unknown key. */
	public static SaiyanForm byKey(String key) {
		String k = key == null ? "" : key.toLowerCase(Locale.ROOT);
		for (SaiyanForm f : values()) {
			if (f.key.equals(k)) {
				return f;
			}
		}
		return BASE;
	}
}
