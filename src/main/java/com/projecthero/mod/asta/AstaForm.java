package com.projecthero.mod.asta;

/**
 * v0.18.7 Asta's forms, picked on the H wheel (tap H: the next unlocked form). Each has its own moves on the same keys
 * ({@link AstaAbilityManager#moveFor}) with its own numbers in {@link AstaDamageTable}, and a stamina drain while held.
 */
public enum AstaForm {
	/** The Black Bull robe: a sword fighter with huge jumps. */
	BASE("base", 0xFFE8D8B0, 0f),
	/** Black Form: one anti-magic wing on his back, one horn, the black right arm. X is a wing dash with a short hover (no free flight). */
	BLACK_PARTIAL("black_partial", 0xFF9A9A9A, AstaConfig.PARTIAL_DRAIN),
	/** Black Form, evolved: both wings, two horns, both arms black. Free flight on X, faster, stronger anti-magic. Earned: 20 min in the Black Form, then 300 anti-magic hits. */
	BLACK_FULL("black_full", 0xFF5A5A6A, AstaConfig.FULL_DRAIN),
	/** Full black body, horns, feathered wings, red eyes. v0.18.8: lasts as long as his stamina (it drains), then a cooldown. */
	DEVIL_UNION("devil_union", 0xFFE0283A, AstaConfig.UNION_DRAIN);

	public final String id;
	public final int colour;
	/** Stamina a second while in the form (Devil Union too since v0.18.8: it lasts as long as the bar). */
	public final float drain;

	AstaForm(String id, int colour, float drain) {
		this.id = id;
		this.colour = colour;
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
