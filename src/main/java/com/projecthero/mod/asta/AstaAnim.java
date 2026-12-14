package com.projecthero.mod.asta;

/**
 * v0.18.7 rework: Asta's body clips. The server picks one per move ({@link Asta#anim}); every client plays it on his model and in first
 * person ({@code AstaPose}). {@link #hit} is the tick the blade meets the target in the clip: the server lands the damage and draws the
 * slash on that same tick, so the cut, the trail and the hit line up.
 */
public final class AstaAnim {
	public static final int NONE = 0;
	/** Flat cut from his right across to his left (combo 1). */
	public static final int SWING_R = 1;
	/** Backhand, left to right (combo 2). */
	public static final int SWING_L = 2;
	/** Overhead chop, top to bottom (combo 3, Demon Slash). */
	public static final int OVERHEAD = 3;
	/** Stab ahead (thrust). */
	public static final int THRUST = 4;
	/** Low right up to high left (the counter, Magic Return). */
	public static final int RISING = 5;
	/** Arm out, turning (Black Hurricane). */
	public static final int SPIN = 6;
	/** Both hands up, a long wind-up, then a huge chop (Cleave, Divider). */
	public static final int BIG_CHOP = 7;
	/** A throw (Grimoire Toss). */
	public static final int THROW = 8;
	/** The blade across in front (parry). */
	public static final int GUARD = 9;
	/** Point down from above, then driven into the ground (smash, meteorite). */
	public static final int PLUNGE = 10;
	/** Cuts in every direction, faster and faster (Annihilation, Bull Rush's run). */
	public static final int FLURRY = 11;
	/** Held low behind, then a cut through as he arrives (Blink Strike, dashes). */
	public static final int DRAW_CUT = 12;
	/** The sword raised high (cleanse, aura, Sword Rain / Storm call). */
	public static final int RAISE = 13;
	/** Leaning into a run, the sword trailing low behind (Bull Rush). */
	public static final int CHARGE = 14;

	private AstaAnim() {
	}

	/** The clip's length in ticks. */
	public static int length(int anim) {
		return switch (anim) {
			// v0.18.7 rework round 2 (user: the animations too): a readable wind-up before the hit and a held follow-through after it
			case SWING_R, SWING_L, DRAW_CUT -> 13;
			case THRUST, THROW -> 12;
			case OVERHEAD, RISING -> 14;
			case GUARD -> 12;
			case BIG_CHOP -> 18;
			case PLUNGE -> 22;
			case RAISE -> 16;
			case SPIN -> 36;
			case FLURRY -> 62;
			case CHARGE -> 30;
			default -> 0;
		};
	}

	/** The tick the blade lands. */
	public static int hit(int anim) {
		return switch (anim) {
			case SWING_R, SWING_L, DRAW_CUT -> 5;
			case THRUST, THROW -> 4;
			case OVERHEAD, RISING -> 6;
			case GUARD -> 1;
			case BIG_CHOP -> 10;
			case PLUNGE -> 12;
			case RAISE -> 6;
			default -> 0;
		};
	}
}
