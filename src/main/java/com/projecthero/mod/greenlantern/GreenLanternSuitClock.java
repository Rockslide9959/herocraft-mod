package com.projecthero.mod.greenlantern;

/**
 * v0.18.11, explicit user request ("make the ring glow first and then the suit spreads out onto the player starting from the
 * ring"): the beats of the suit-up, in ticks of {@link GreenLanternConfig#SUIT_UP_TICKS}. The server plays the sounds and every
 * client draws the ring, the suit, the arm pose and the light from these same numbers off the synced start tick. A suit-down is
 * the same clock run backwards (mask first, everything back into the ring, the ring dims).
 */
public final class GreenLanternSuitClock {
	/** The ring alone: the fist comes up, the ring goes from a spark to a bright pulse. No suit yet. */
	public static final int CHARGE = 23;
	/** The fist is up and the ring starts to glow. */
	public static final int GLOW = 7;
	/** The suit has poured over everything but the face by now. */
	public static final int BODY_DONE = 54;
	/** The mask forms from here... */
	public static final float MASK = 52.5f;
	/** ...and its eyes flash here. */
	public static final float EYES = 57f;
	/** One pulse runs from the ring over the whole suit. */
	public static final float PULSE = 60f, PULSE_END = 69f;
	public static final int LENGTH = GreenLanternConfig.SUIT_UP_TICKS;

	private GreenLanternSuitClock() {
	}

	/** How bright the ring burns (0..about 1.2) at {@code t} ticks of the (forward) clock. */
	public static float ring(float t) {
		if (t <= 0f || t >= LENGTH) {
			return 0f;
		}
		if (t < CHARGE) {
			float u = Math.max(0f, t - GLOW) / (CHARGE - GLOW);
			return 0.06f + 0.94f * (float) Math.pow(u, 1.6);
		}
		float flash = Math.max(0f, 1f - (t - CHARGE) / 5f) * 0.25f;
		if (t < BODY_DONE) {
			return 0.75f + flash + 0.25f * Math.max(0f, 1f - (t - CHARGE) / 8f);
		}
		float pulse = Math.max(0f, 1f - Math.abs(t - PULSE) / 2.5f) * 0.35f;
		return 0.75f * Math.max(0f, 1f - Math.max(0f, t - PULSE) / (LENGTH - PULSE)) + pulse;
	}

	/** 0..1..0: the light bursting off the ring as the suit starts to pour. */
	public static float flash(float t) {
		return t < CHARGE - 1f || t > CHARGE + 6f ? 0f : t < CHARGE ? t - (CHARGE - 1f) : 1f - (t - CHARGE) / 6f;
	}
}
