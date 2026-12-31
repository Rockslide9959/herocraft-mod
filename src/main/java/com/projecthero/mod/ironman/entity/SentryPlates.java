package com.projecthero.mod.ironman.entity;

import net.minecraft.util.Mth;

/**
 * v0.18.11 (user: "use all the new iron man preview suitup animations in game"): when every plate of a suit that opens round somebody moves,
 * and how. Many small ones that overlap: open they swing a little past their stop, shut they bounce once, small. The faceplate is the last
 * one home and, opening for somebody who gets out, the first one up. Both sides of the body move together. Client draws it
 * ({@code SentryFrontPlates}), server times its sounds by it.
 */
public final class SentryPlates {
	public static final int FACE = 0, HELMET = 1, SHOULDER = 2, CHEST = 3, CHEST_INNER = 4, BELLY_TOP = 5, BELLY = 6, BELLY_LOW = 7,
			UPPER_ARM = 8, ELBOW = 9, FOREARM = 10, THIGH = 11, SHIN = 12, BOOT = 13;
	public static final int COUNT = 14;

	/** Every plate is (as good as) open this many ticks after the suit starts to open... */
	public static final int OPEN_TICKS = 14;
	/** ...or this many later, when the faceplate goes up first by itself. */
	public static final int MASK_FIRST = 5;
	/** The last one (the faceplate) has settled this many ticks after it starts to close. */
	public static final int CLOSE_TICKS = 25;
	/** Closing: the faceplate starts to drop here, and first touches home here. */
	public static final int FACE_DROP_TICK = 19, FACE_SHUT_TICK = 22;
	/** Closing at the back the faceplate never moved: the doors behind the ears are the last, home here. */
	public static final int BACK_SHUT_TICK = 19;
	/** In a mid-air catch the clock runs double or triple, so the faceplate starts sooner and takes longer over it. */
	public static final int CATCH_FACE_DROP = 12, CATCH_FACE_SHUT = 16;

	/** Ticks of the game to a second of the film. */
	private static final float RATE = 15f;
	private static final float OPEN_FOR = 0.62f * RATE, CLOSE_FOR = 0.55f * RATE, FACE_FOR = 0.4f * RATE, CATCH_FACE_FOR = 8f;
	private static final float BACK_HELMET_LATER = 5f;
	/** Seconds of the film. */
	private static final float[] OPEN_AT = { 0f, 0.02f, 0.06f, 0.05f, 0.12f, 0.1f, 0.145f, 0.19f, 0.1f, 0.16f, 0.22f, 0.2f, 0.26f, 0.32f };
	private static final float[] CLOSE_AT = { 0f, 0.68f, 0.4f, 0.3f, 0.37f, 0.46f, 0.41f, 0.36f, 0.02f, 0.09f, 0.16f, 0.26f, 0.19f, 0.1f };
	/** Closing: the ticks plates lock home on (one click each). */
	private static final int[] CLICKS = { 4, 6, 8, 10, 12, 14 };

	private SentryPlates() {
	}

	/** Out, a little past the stop, and back to it: 0 .. 1. */
	private static float swing(float x) {
		if (x <= 0f) {
			return 0f;
		}
		if (x >= 1.4f) {
			return 1f;
		}
		double y = Math.pow(x, 1.5);
		return (float) (1.0 - Math.exp(-5.0 * y) * Math.cos(5.4 * y));
	}

	/** Shut, one small bounce, and still: 1 .. 0. */
	private static float shut(float x) {
		if (x <= 0f) {
			return 1f;
		}
		if (x >= 1f) {
			return 0f;
		}
		double y = Math.pow(x, 1.35);
		return (float) Math.abs(Math.exp(-4.6 * y) * Math.cos(4.4 * y));
	}

	/**
	 * How far open {@code plate} is (0 shut .. 1 open, a hair over in the swing), {@code clock} ticks after the suit was told to open or close
	 * with that plate at {@code from}. {@code back} = its back opens; {@code lead} = ticks the faceplate is ahead of the rest.
	 */
	public static float at(int plate, float from, boolean opening, float clock, boolean back, float lead, boolean catching) {
		if (plate == (back ? FACE : HELMET)) {
			return 0f; // the helmet opens on one side only, and never at the top (user)
		}
		if (opening) {
			return from + (1f - from) * swing((clock - (plate == FACE ? 0f : lead) - OPEN_AT[plate] * RATE) / OPEN_FOR);
		}
		if (from <= 0f) {
			return 0f;
		}
		float at, over;
		if (plate == FACE) {
			at = catching ? CATCH_FACE_DROP : FACE_DROP_TICK;
			over = catching ? CATCH_FACE_FOR : FACE_FOR;
		} else {
			at = CLOSE_AT[plate] * RATE + (plate == HELMET ? BACK_HELMET_LATER : 0f);
			over = CLOSE_FOR;
		}
		return from * shut((clock - at) / over);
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

	/** The tick the last plate meets the suit: the heavy sound. */
	public static int lastShut(boolean back, boolean catching) {
		return catching ? CATCH_FACE_SHUT : back ? BACK_SHUT_TICK : FACE_SHUT_TICK;
	}

	/** Eased 0..1 between {@code a} and {@code b}. */
	static float ramp(float a, float b, float t) {
		float k = Mth.clamp((t - a) / (b - a), 0f, 1f);
		return k * k * (3f - 2f * k);
	}
}
