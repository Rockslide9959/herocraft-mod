package com.projecthero.mod.asta;

/**
 * v0.18.7 Asta's forms, picked on the H wheel (tap H: the next unlocked form). Each has its own moves on the same keys
 * ({@link AstaAbilityManager#moveFor}), a damage multiplier and a stamina drain while held.
 */
public enum AstaForm {
	/** The Black Bull robe: a sword fighter with huge jumps. */
	BASE("base", 0xFFE8D8B0, 1.0f, 0f),
	/** Black Form: one anti-magic wing on his back, one horn, the black right arm. X is a wing dash with a short hover (no free flight). */
	BLACK_PARTIAL("black_partial", 0xFF9A9A9A, 1.2f, AstaConfig.PARTIAL_DRAIN),
	/** Black Form, evolved: both wings, two horns, both arms black. Free flight on X, faster, stronger anti-magic. Unlocked by training. */
	BLACK_FULL("black_full", 0xFF5A5A6A, 1.4f, AstaConfig.FULL_DRAIN),
	/** Full black body, horns, tattered wings, red eyes: timed, with a cooldown afterwards. */
	DEVIL_UNION("devil_union", 0xFFE0283A, 1.75f, 0f);

	public final String id;
	public final int colour;
	/** Every hit of the form's moves is multiplied by this (then capped). */
	public final float damage;
	/** Stamina a second while in the form (Devil Union is timed instead). */
	public final float drain;

	AstaForm(String id, int colour, float damage, float drain) {
		this.id = id;
		this.colour = colour;
		this.damage = damage;
		this.drain = drain;
	}

	public boolean black() {
		return this != BASE;
	}

	/** The move tier: 0 base, 1 Black Form (one wing or the evolved two wings: the same moves, stronger), 2 Devil Union. */
	public int tier() {
		return this == BASE ? 0 : this == DEVIL_UNION ? 2 : 1;
	}

	public boolean flies() {
		return this == BLACK_FULL || this == DEVIL_UNION;
	}

	/** The evolved two-wing Black Form. */
	public boolean evolved() {
		return this == BLACK_FULL;
	}

	public String nameKey() {
		return "projecthero.asta.form." + id;
	}

	public static AstaForm of(int ordinal) {
		AstaForm[] v = values();
		return v[Math.max(0, Math.min(v.length - 1, ordinal))];
	}
}
