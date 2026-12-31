package com.projecthero.mod.sentry;

/** v0.18.11 Sentry, moveset 3: the body clips of his new moves ({@code SentryState.anim}); the client's {@code SentryClips} has the keys. */
public final class SentryAnim {
	public static final int NONE = 0;
	/** Golden Fury: right, left, knee, uppercut, the Haymaker. */
	public static final int PUNCH_R = 1, PUNCH_L = 2, KNEE = 3, UPPERCUT = 4, HAYMAKER = 5;
	public static final int CHASE = 6, SMASH = 7;
	public static final int BREAKER_CHARGE = 8, BREAKER = 9;
	public static final int REACH = 10, DRAG = 11, SLAM = 12;
	public static final int COMET = 13;
	public static final int BLAST_R = 14, BLAST_L = 15;
	public static final int LANCES = 16;
	public static final int STORM = 17;
	public static final int CYCLONE = 18, THROW = 19;
	/** Light and Shadow: his two doubles thrown out to the sides, then brought together. */
	public static final int TWIN = 20;

	private static final int HELD = 1 << 20;

	private SentryAnim() {
	}

	/** How long the clip runs, in ticks (the held ones: until the server ends them). */
	public static int length(int anim) {
		return switch (anim) {
			case PUNCH_R, PUNCH_L -> 11;
			case KNEE -> 12;
			case UPPERCUT -> 14;
			case HAYMAKER -> 18;
			case SMASH, SLAM -> 18;
			case BREAKER -> 20;
			case BLAST_R, BLAST_L -> 9;
			case LANCES -> 30;
			case STORM -> 26;
			case THROW -> 16;
			case TWIN -> 38;
			case CHASE, BREAKER_CHARGE, REACH, DRAG, COMET, CYCLONE -> HELD;
			default -> 0;
		};
	}

	/** Golden Cyclone: how far round he has turned {@code age} ticks in, in degrees (it gathers speed for the first 8). Both sides. */
	public static float spin(float age) {
		float t = Math.max(0f, age);
		return SentryConfig.CYCLONE_SPIN * (t < 8f ? t * t / 16f : t - 4f);
	}
}
