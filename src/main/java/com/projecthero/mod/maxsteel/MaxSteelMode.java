package com.projecthero.mod.maxsteel;

/**
 * The suit's current configuration. {@link #BASE} is the always-available fallback; the four
 * specialised modes are mutually exclusive and each drains T.U.R.B.O. Energy while held.
 * {@link #CANNON} is not a "mode" the player rests in -- it temporarily overrides whatever mode was
 * active for the charge/launch and the suit returns to {@link #BASE} on impact -- but it has its own
 * form model so it is tracked here too.
 *
 * <p>Persisted and synced as an ordinal, so the order of these constants must not be reordered.
 */
public enum MaxSteelMode {
	BASE,
	STRENGTH,
	SPEED,
	FLIGHT,
	STEALTH,
	CANNON,
	/** v0.17.7 revamp: arm whips, grapple swing, pufferfish burst. */
	SPIKE,
	/** v0.17.7 revamp: the underwater form. */
	SCUBA;

	/** v0.17.7 revamp: the Turbo Mode wheel's wedges, clockwise from the top. */
	public static final MaxSteelMode[] WHEEL = { BASE, STRENGTH, SPEED, FLIGHT, STEALTH, CANNON, SPIKE, SCUBA };

	public static MaxSteelMode byOrdinal(int i) {
		MaxSteelMode[] v = values();
		return i >= 0 && i < v.length ? v[i] : BASE;
	}

	/**
	 * A rest-in mode other than Base. v0.17.7 revamp: every wheel mode, Cannon included (it used to be a transient
	 * charge form; it is now a mode you pick on the wheel and stay in).
	 */
	public boolean isSpecialised() {
		return this != BASE;
	}

	public String lower() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
