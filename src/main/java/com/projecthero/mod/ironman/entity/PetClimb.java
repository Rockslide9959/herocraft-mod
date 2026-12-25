package com.projecthero.mod.ironman.entity;

/**
 * v0.18.11 (user: "make the armour kinda build arm off of the dog and then pick itself off of the dog"): the clock of a suit climbing off a
 * dog, shared by the server (sounds, holding the dog, handing over) and the client's drawing of it ({@code DogClimbRig}). Counted in the
 * ticks of the full show; the quick one (its owner wants it on) runs through the same ones faster.
 */
public final class PetClimb {
	/** How far beside the dog's middle it gets up. */
	public static final float BESIDE = 0.85f;
	/** The same, off any body. */
	static double beside(PetBody b) {
		return b == PetBody.WOLF ? BESIDE : b.side() + (b.onBack() ? 0.65 : 0.5);
	}

	/** The full show, and the quick one. */
	public static final int TICKS = 47, QUICK_TICKS = 24;
	/** Moments in it: the hand hits the ground, the helmet is shut, the last plate is home, the eyes light. */
	public static final float SLAM = 14.5f, PUSH = 19f, FACE = 37.5f, WHOLE = 41f, EYES = 43f;

	private PetClimb() {
	}

	/** Where in the full show it is, {@code age} ticks after it started. */
	public static float clock(float age, boolean quick) {
		return quick ? age * TICKS / QUICK_TICKS : age;
	}

	/** Is this tick the first at or after {@code moment}? */
	static boolean at(int age, boolean quick, float moment) {
		return clock(age, quick) >= moment && clock(age - 1, quick) < moment;
	}
}
