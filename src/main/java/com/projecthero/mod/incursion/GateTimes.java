package com.projecthero.mod.incursion;

import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: when everything happens in the opening scene, in seconds of the approved preview ("1. The Gate"). The full scene and the
 * short one (everybody has seen it before) are both cut from that same reel: {@link Reel#at} turns a tick of the scene into its second.
 */
public final class GateTimes {
	public static final float PRESS = 3.5f, BEAM = 8.0f, HOLE = 8.7f, OPEN = 10.6f, SETTLE = 14.3f, GREEN = 17.2f, BURST = 23.0f, EYES = 24.4f, STEP = 25.0f,
			SPEAK = 27.6f, HOLD = 31.7f, FIST = 34.9f, OWN = 38.2f, GATE = 40.6f, HOME = 41.2f, GONE = 44.0f, WITCH = 44.7f, END = 48.4f;

	/** One cut of the reel. */
	public static final class Reel extends CinematicScript {
		private final float[] cuts;

		Reel(String id, float... cuts) {
			super(id, ticks(cuts));
			this.cuts = cuts;
		}

		private static int ticks(float[] cuts) {
			float s = 0;
			for (int i = 0; i < cuts.length; i += 2) {
				s += cuts[i + 1] - cuts[i];
			}
			return Math.round(s * 20);
		}

		/** The preview's second at tick {@code t}. */
		public float at(float t) {
			float s = t / 20f;
			for (int i = 0; i < cuts.length; i += 2) {
				float d = cuts[i + 1] - cuts[i];
				if (s < d || i + 2 >= cuts.length) {
					return Math.min(cuts[i + 1], cuts[i] + Math.max(0, s));
				}
				s -= d;
			}
			return END;
		}

		/** The first tick at or after the preview's second {@code second}. */
		public int tickOf(float second) {
			for (int t = 0; t <= length; t++) {
				if (at(t) >= second) {
					return t;
				}
			}
			return length;
		}

		@Override
		public boolean skippable() {
			return true;
		}

		/** Doom's magic lifts them off the ground while it holds them. */
		@Override
		public Vec3 body(float t, float extra) {
			return new Vec3(0, lift(at(t)), 0);
		}
	}

	public static final Reel FULL = CinematicScript.register(new Reel("incursion_gate", 2.7f, END));
	public static final Reel SHORT = CinematicScript.register(new Reel("incursion_gate_short", 7.8f, 9.4f, 13.4f, 14.9f, 21.6f, 24.0f, 31.0f, 35.9f, 37.9f, END));

	private GateTimes() {
	}

	public static void initialize() {
		// the fields register the scripts
	}

	public static Reel reel(boolean brief) {
		return brief ? SHORT : FULL;
	}

	public static double lift(float s) {
		if (s < HOLD + 0.1f || s > GONE + 0.45f) {
			return 0;
		}
		double up = 1 - Math.pow(1 - Math.min(1, (s - HOLD - 0.1) / 0.8), 3), drop = Math.max(0, (s - GONE - 0.1) / 0.32);
		return (0.55 + 0.08 * Math.sin(s * 1.9)) * up * Math.max(0, 1 - drop * drop);
	}
}
