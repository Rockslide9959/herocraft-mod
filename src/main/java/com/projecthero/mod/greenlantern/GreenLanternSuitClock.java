package com.projecthero.mod.greenlantern;

/**
 * v0.18.11, explicit user request ("just make it the ring glow and then the suit materialized and spreads out through to the rest of
 * the body starting from the ring"): the suit-up in ticks of {@link GreenLanternConfig#SUIT_UP_TICKS}. The ring arm lifts, the ring
 * glows alone, then one front leaves the ring and crosses the whole body at one even speed ({@link GreenLanternSuitPath}). The server
 * plays the sounds and every client draws from these same numbers off the synced start tick; a suit-down is the clock run backwards.
 */
public final class GreenLanternSuitClock {
	/** The ring starts to glow. */
	public static final int GLOW = 4;
	/** The suit starts to spread from the ring. */
	public static final int START = 20;
	/** Skin pixels the front covers each tick (17.6 a second). */
	public static final float SPEED = 0.88f;
	/** How far (px) behind the front the suit has settled into its own colours. */
	public static final float SETTLE = 6f;
	/** How far (px) ahead of the front its light reaches. */
	public static final float REACH = 2.5f;
	/** The front has crossed everything and the last of it has settled. */
	public static final int DONE = START + (int) Math.ceil((GreenLanternSuitPath.LONGEST + SETTLE) / SPEED);
	public static final int LENGTH = GreenLanternConfig.SUIT_UP_TICKS;

	private GreenLanternSuitClock() {
	}

	/** Pixels from the ring the front has come at {@code t}; negative before it starts. */
	public static float front(float t) {
		return (t - START) * SPEED;
	}

	/** How bright the ring glows, 0..1. */
	public static float ring(float t) {
		return smooth((t - GLOW) / (START - 1f - GLOW)) * (1f - smooth((t - DONE + 2f) / 10f));
	}

	/** How far the ring arm is up, 0..1. */
	public static float raise(float t) {
		return smooth(t / 9f) * (1f - smooth((t - DONE + 1f) / (LENGTH - DONE + 1f)));
	}

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}
}
