package com.projecthero.mod.ironman.entity;

import net.minecraft.util.Mth;

/**
 * v0.18.11 (user: "change how the player enters and exits the suit in sentry mode please and how the suit opens and closes
 * around the player aswell according to whats in the video"): the front plates of a Sentry Mode suit and when each one moves.
 *
 * <p>Opening: the faceplate lifts, then the chest, belly, arms and legs swing out from the middle, a few ticks apart. Closing:
 * arms first, then the legs and the two chest halves, the belly, the back of the helmet comes up with the face still showing, a
 * short pause, and the faceplate drops last. One clock drives both; each plate runs on its own window of it, so a suit told to
 * open again while it is still closing turns every plate round from where it is.
 */
public final class SentryPlates {
	public static final int FACE = 0, HELMET = 1, CHEST = 2, BELLY = 3, R_UPPER_ARM = 4, L_UPPER_ARM = 5, R_FOREARM = 6,
			L_FOREARM = 7, R_THIGH = 8, L_THIGH = 9, R_SHIN = 10, L_SHIN = 11, R_BOOT = 12, L_BOOT = 13;
	public static final int COUNT = 14;

	/** Every plate is open this many ticks after the suit starts to open... */
	public static final int OPEN_TICKS = 14;
	/** ...and the last one (the faceplate) is shut this many ticks after it starts to close. */
	public static final int CLOSE_TICKS = 25;
	/** Closing: the faceplate starts to drop here, after the pause. */
	public static final int FACE_DROP_TICK = 21;

	private static final int[] OPEN_AT = { 0, 2, 3, 5, 5, 6, 7, 8, 6, 7, 7, 8, 8, 9 };
	private static final int[] OPEN_FOR = { 4, 6, 7, 6, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5 };
	private static final int[] CLOSE_AT = { FACE_DROP_TICK, 12, 7, 9, 0, 1, 2, 3, 6, 7, 4, 5, 3, 4 };
	private static final int[] CLOSE_FOR = { 4, 5, 6, 6, 5, 5, 5, 5, 5, 5, 5, 5, 4, 4 };
	/** Closing: the ticks a plate locks home on, in step with the windows above (one click each). */
	private static final int[] CLICKS = { 5, 8, 11, 13, 15, 17 };

	private SentryPlates() {
	}

	/** Move {@code plate} (0 shut .. 1 open) one tick on, {@code clock} ticks after the suit was told to open / close. */
	public static float step(int plate, float now, boolean opening, int clock) {
		int at = opening ? OPEN_AT[plate] : CLOSE_AT[plate];
		if (clock < at) {
			return now;
		}
		float by = 1f / (opening ? OPEN_FOR[plate] : CLOSE_FOR[plate]);
		return Mth.clamp(now + (opening ? by : -by), 0f, 1f);
	}

	/** Does a plate lock home on this tick of the closing? */
	public static boolean clicks(int clock) {
		for (int c : CLICKS) {
			if (c == clock) {
				return true;
			}
		}
		return false;
	}

	/**
	 * v0.18.11: closing in a mid-air catch. The plates there run at two or three steps a tick and the suit is worn the moment the time is
	 * up, so on the usual clock the faceplate had hardly started to drop when the worn one jumped shut in its place. It starts right
	 * after the body, takes longer over it, and is home {@link #CATCH_FACE_SHUT} -- before the suit changes hands, on a client too.
	 */
	public static final int CATCH_FACE_DROP = 12, CATCH_FACE_SHUT = 21;

	public static float stepCatch(int plate, float now, boolean opening, int clock) {
		if (opening || plate != FACE) {
			return step(plate, now, opening, clock);
		}
		return clock < CATCH_FACE_DROP ? now : Mth.clamp(now - 1f / (CATCH_FACE_SHUT - CATCH_FACE_DROP), 0f, 1f);
	}
}
