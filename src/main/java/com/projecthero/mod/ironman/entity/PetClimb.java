package com.projecthero.mod.ironman.entity;

/**
 * v0.18.11 (user: "make the armour kinda build arm off of the dog and then pick itself off of the dog"): the clock of a suit climbing off a
 * dog, shared by the server (sounds, holding the dog, handing over) and the client's drawing of it ({@code DogClimbRig}). Counted in the
 * ticks of the full show; the quick one (its owner wants it on) runs through the same ones faster.
 */
public final class PetClimb {
	/** How far beside the dog's middle it gets up. */
	public static final float BESIDE = 0.85f;
	/** The full show, and the quick one. */
	public static final int TICKS = 47, QUICK_TICKS = 24;
	/** Moments in it: the hand hits the ground, the helmet is shut, the last plate is home, the eyes light. */
	public static final float SLAM = 14.5f, PUSH = 19f, FACE = 37.5f, WHOLE = 41f, EYES = 43f;

	/**
	 * Where on an animal it happens, in blocks from the middle between its feet: how far beside it the suit stands up, the top of its back, how
	 * far ahead its shoulders are, and where the hand goes down it gets up on -- on the ground, or (onBack) on the animal's own back. {@code out}:
	 * how much further to the side than on the dog the body is while it is being built. {@code root}: how far beside the middle the arm grows out of
	 * the animal (0: where it does on the dog), {@code arm}: how big it is before it lifts the body, against the suit's own.
	 */
	public record Points(float beside, float back, float shoulderFwd, float handSide, float handFwd, boolean onBack, float out, float root, float arm) {
		/** From where the arm grows out to its hand on the ground, sideways and ahead, for one of the suit's own size. */
		static final float REACH = 0.34f, REACH_FWD = 0.3f;

		/** The one everything in {@code DogClimbRig} is timed and posed on; another animal is its difference from this. */
		public static final Points DOG = new Points(BESIDE, 0.85f, 0.1f, 0.76f, 0.4f, false, 0f, 0f, 1f);

		public Points scaled(float s) {
			return s == 1f ? this : new Points(beside * s, back * s, shoulderFwd * s, handSide * s, handFwd * s, onBack, out * s, root * s, arm);
		}

		/** The same while the animal's back is {@code by} lower ({@code PetBody.low}): only what gets up on its back goes down with it. */
		public Points lowered(float by) {
			return by == 0f || !onBack ? this : new Points(beside, back - by, shoulderFwd, handSide, handFwd, true, out, root, arm);
		}

		/** Off body {@code b} at {@code size} times its own numbers. */
		static Points of(PetBody b, float size) {
			if (b == PetBody.WOLF && size > 0.8f) { // (a pup: as any small animal)
				return DOG.scaled(size);
			}
			if (b.onBack()) {
				float room = (float) (b.climbSide() - b.side()); // (the suit is as big beside a donkey as beside a horse)
				return new Points((float) b.side() * size + room, (float) b.back() * size, (float) b.shoulderFwd() * size, (float) b.handSide() * size, (float) b.handFwd() * size, true, 0f, 0f, 1f);
			}
			// smaller than a dog: the arm comes out of its side no bigger than it is itself, and grows as it lifts the body
			float arm = Math.max(0.5f, Math.min(1f, (float) b.back() * size / DOG.back())), root = (float) b.side() * size, fwd = (float) b.shoulderFwd() * size;
			return new Points((float) b.climbSide() + root - (float) b.side(), (float) b.back() * size, fwd, root + REACH * arm, fwd + REACH_FWD * arm, false, 0f, root, arm);
		}

		/**
		 * The same with somebody in the saddle: nothing goes over its back, where they sit. The arm grows out of its flank under their leg and gets
		 * down to the ground, and the body is built beside it, as low as off a dog.
		 */
		static Points ridden(PetBody b, float size) {
			float flank = (float) b.side() * size;
			float root = flank - 0.03f, fwd = (float) b.shoulderFwd() * size;
			return new Points(flank + 0.8f, DOG.back(), fwd, root + REACH, fwd + REACH_FWD, false, flank + 0.2f, root, 1f);
		}
	}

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
