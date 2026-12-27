package com.projecthero.mod.ironman;

import java.util.Set;

/**
 * v0.18.11 (user: "for the mark 10-15 make it so that the entire helmet folds back to the behind of the players head please, the
 * faceplate lifts up and the bottom half of the helmet snd top off disconnect, the bottom half wraps around the sides of the head to
 * the back and the top half wraps around the top of the head to the back of the head"): which suits do that on H instead of only
 * lifting the faceplate, and the timetable. The open / shut state, and all it means for play, stays {@link IronManFaceplate}'s.
 *
 * <p>Plain maths: the fold {@code f} runs 0 (shut) .. 1 (packed behind the neck), one {@link #step} a tick; every beat is a function
 * of {@code f}, so closing is the exact reverse and turning round half way never jumps. The shape is {@link IronManHelmetFoldMesh}.
 */
public final class IronManFoldingHelmet {
	private IronManFoldingHelmet() {
	}

	/** Shown Mk X to XV (the ids: {@code suit.EraThree}). */
	public static final Set<String> SUITS = Set.of("mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20");
	/** 0.9 s from shut to packed. */
	public static final int FOLD_TICKS = 18;
	/** Up to here nothing has moved: only the eyes go out. */
	public static final float STILL = 0.05f;
	/** From here every slice stands clear of the wearer's hair layer, so it may show. */
	public static final float CLEAR = 0.15f;

	public static boolean folds(String suitId) {
		return suitId != null && SUITS.contains(suitId);
	}

	public static float step(float f, boolean open) {
		float d = 1f / FOLD_TICKS;
		return open ? Math.min(1f, f + d) : Math.max(0f, f - d);
	}

	public static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	private static float beat(float f, float from, float to) {
		return smooth((f - from) / (to - from));
	}

	/** How bright the eyes still are: out before anything moves, back on once everything is home. */
	public static float eyes(float f) {
		return 1f - Math.max(0f, Math.min(1f, f / STILL));
	}

	/** The slices come off their seats, just clear of the hair. */
	public static float unseal(float f) {
		return beat(f, STILL, CLEAR);
	}

	/** The housing rises out of the back of the neck. */
	public static float housing(float f) {
		return beat(f, 0.03f, 0.18f);
	}

	/** The faceplate, up over the brow onto the crown. */
	public static float faceplate(float f) {
		return beat(f, 0.10f, 0.38f);
	}

	/** The bottom half, round both sides to the back. */
	public static float jaw(float f) {
		return beat(f, 0.22f, 0.52f);
	}

	/** The top half, over the crown and down the back, the faceplate on it. */
	public static float roll(float f) {
		return beat(f, 0.38f, 0.74f);
	}

	/** A slice going down into the housing: {@code layer} 0 (first in, nearest the back) .. 7 (the faceplate, last). */
	public static float tuck(float f, int layer) {
		float from = layer < 3 ? 0.46f + 0.008f * layer : 0.68f + 0.004f * (layer - 3);
		return beat(f, from, from + 0.21f);
	}

	/** The housing's lid leans in over the folded plates. */
	public static float lid(float f) {
		return beat(f, 0.90f, 1f);
	}

	/** Does the wearer's own hair layer show? */
	public static boolean hairFree(float f) {
		return f >= CLEAR;
	}
}
