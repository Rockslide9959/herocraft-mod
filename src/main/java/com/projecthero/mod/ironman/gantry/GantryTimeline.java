package com.projecthero.mod.ironman.gantry;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.suit.IronManSuitPoses;

/**
 * The clock of a Stark Gantry sequence, as pure functions of the ticks since it started: the server moves the real armour stacks and
 * plays the sounds on it, the client draws the arms, the lift and every piece of the suit from it.
 *
 * <p>v0.18.11 (user: "Use all the new iron man preview suitup animations in game please"): the sequence is the approved preview film
 * ({@link GantryFilm}), and a {@link Plan} says which moment of it ({@link Plan#film}, seconds) a tick shows. Putting on runs it at
 * the preview's own pace; pieces the suit has not got are cut out of it. Taking off runs the same film backwards, in under
 * six seconds, the helmet at its own pace. In a swap the lift stays up and the floor open between the two suits.
 *
 * <p>A piece's real stack is on the body from just before its first plate leaves the trays ({@link Plan#equipTick} /
 * {@link Plan#removeTick}): the arms carry the worn piece's own plates, so nothing is ever drawn twice.
 */
public final class GantryTimeline {
	/** The robotic arms -- the two side masts, the rear mast and (v0.18.11) the front one. */
	public static final int ARM_RIGHT = 0;
	public static final int ARM_LEFT = 1;
	public static final int ARM_BACK = 2;
	public static final int ARM_FRONT = 3;
	public static final int ARMS = 4;
	/** How high the centre lift raises the wearer (blocks). */
	public static final float LIFT = 0.5f;
	/** Sneaking only cancels after this many ticks (a shift still held from the screen must not cancel it at once). */
	public static final int CANCEL_GRACE = 10;

	// ---------------- the parts a suit is sorted into (shared with the portable forms' timetables) ----------------

	/** Rack slots (the Suit Platform's layout): 0 HEAD, 1 CHEST, 2 LEGS, 3 FEET. */
	public static final int HEAD = 0;
	public static final int CHEST = 1;
	public static final int LEGS = 2;
	public static final int FEET = 3;

	public static final int TORSO_TOP = 0;
	public static final int TORSO_BOTTOM = 1;
	public static final int JACKET = 2;
	public static final int R_GAUNTLET = 3;
	public static final int R_ARM = 4;
	public static final int R_SLEEVE = 5;
	public static final int L_GAUNTLET = 6;
	public static final int L_ARM = 7;
	public static final int L_SLEEVE = 8;
	/** v0.15.6, user request: one boot at a time -- the right, then the left (taken off left, then right). */
	public static final int R_BOOT = 9;
	public static final int L_BOOT = 10;
	public static final int THIGH_TOP = 11;
	public static final int THIGH_BOTTOM = 12;
	public static final int PANTS = 13;
	public static final int HELMET = 14;
	public static final int FACEPLATE = 15;
	/**
	 * v0.17.7, user request ("make the gantry put on the helmet, then the faceplate and then put the bowl over the helmet
	 * after"): the Mk IV Hydro's glass dome is its own carried part, lowered over the sealed helmet after the faceplate
	 * ({@link #hasDome}); lifted off first when the suit comes off. Only in a plan made with {@code dome} set.
	 */
	public static final int DOME = 16;
	public static final int STAGES = 17;

	/** v0.17.7: the suit whose helmet wears the glass dome (the Mk IV Hydro; client {@code IronManSkinSuits.GLASS_HELMET}). */
	public static final String DOME_SUIT = "mark_4";

	/** v0.17.7: does suit {@code suitId}'s helmet go on with a separate glass dome stage ({@link #DOME})? */
	public static boolean hasDome(String suitId) {
		return DOME_SUIT.equals(suitId);
	}

	/** Is stage s an arm carry (true) or a self-build (false)? */
	private static final boolean[] CARRIED = { true, false, false, true, false, false, true, false, false, true, true, true,
			false, false, true, true, true };
	/** The piece (rack slot) each stage belongs to (the pant layer: the leggings; it also covers the boots). */
	private static final int[] PIECE = { CHEST, CHEST, CHEST, CHEST, CHEST, CHEST, CHEST, CHEST, CHEST, FEET, FEET, LEGS, LEGS,
			LEGS, HEAD, HEAD, HEAD };
	public static boolean carried(int stage) {
		return CARRIED[stage];
	}

	public static int pieceOf(int stage) {
		return PIECE[stage];
	}

	/** Bit mask of the rack slots in {@code slots}. */
	public static int maskOf(int[] slots) {
		int m = 0;
		for (int s : slots) {
			if (s >= 0 && s < 4) {
				m |= 1 << s;
			}
		}
		return m;
	}

	// ---------------- the plan ----------------

	/** Film seconds in a tick, putting a suit on and taking it off. */
	public static final float ON_PACE = 0.05f, OFF_PACE = 0.17f;
	/** The moments of the film a piece's real stack goes onto the body (0 HEAD, 1 CHEST, 2 LEGS, 3 FEET). */
	private static final float[] FITTED = { GantryFilm.HEAD_FROM + 0.4f, 4.45f, 2.5f, 0.78f };
	/** The faceplate is home. */
	public static final float FACE_SHUT = GantryFilm.HEAD_FROM + 2.05f;

	/** Which moment of the film each tick of one sequence shows. */
	public static final class Plan {
		private final int mask, total;
		private final boolean dome, up;
		/** The stretches of the film it plays: {from, to, film seconds in a tick}. */
		private final float[][] runs;

		private Plan(int mask, boolean dome, boolean up) {
			this.mask = mask;
			this.dome = dome && (mask & 1) != 0;
			this.up = up;
			boolean lows = (mask & (1 << LEGS | 1 << FEET)) != 0, chests = (mask & 1 << CHEST) != 0, heads = (mask & 1) != 0;
			List<float[]> l = new ArrayList<>();
			float at = GantryFilm.START, end = GantryFilm.END + (this.dome ? GantryFilm.DOME_TIME : 0f);
			// cut only where the arms are down on both sides of the cut (his arms and his legs are done at the same time)
			if (!chests) {
				l.add(new float[] { at, (mask & 1 << LEGS) != 0 ? 6.6f : lows ? 2.7f : 0.75f });
				at = heads ? GantryFilm.HEAD_FROM - 0.6f : GantryFilm.PACK;
			} else if (!heads) {
				l.add(new float[] { at, 10.8f });
				at = GantryFilm.PACK;
			}
			l.add(new float[] { at, end });
			if (!up) { // the helmet comes off at its own old pace
				if (heads) {
					slow(l, FACE_SHUT - GantryFilm.OFF_FACE_PAD * ON_PACE, FACE_SHUT);
				}
				if (this.dome) {
					slow(l, GantryFilm.DOME_HOME - GantryFilm.OFF_DOME_PAD * ON_PACE, GantryFilm.DOME_HOME);
				}
			}
			runs = new float[l.size()][];
			float length = 0f;
			for (int i = 0; i < runs.length; i++) {
				float[] r = l.get(i);
				runs[i] = new float[] { r[0], r[1], r.length > 2 || up ? ON_PACE : OFF_PACE };
				length += (r[1] - r[0]) / runs[i][2];
			}
			total = (int) Math.ceil(length - 0.01f);
		}

		/** Splits the last stretch so that {@code a} .. {@code b} of it runs at {@link #ON_PACE}. */
		private static void slow(List<float[]> l, float a, float b) {
			float[] r = l.remove(l.size() - 1);
			l.add(new float[] { r[0], a });
			l.add(new float[] { a, b, ON_PACE });
			l.add(new float[] { b, r[1] });
		}

		public int mask() { return mask; }
		public boolean dome() { return dome; }
		public boolean up() { return up; }
		public int total() { return total; }

		public boolean has(int rackSlot) {
			return (mask & 1 << rackSlot) != 0;
		}

		/** The moment of the film (seconds) at tick {@code t}. */
		public float film(float t) {
			float s = Math.max(0f, up ? t : total - t);
			for (float[] r : runs) {
				float n = (r[1] - r[0]) / r[2];
				if (s <= n) {
					return r[0] + s * r[2];
				}
				s -= n;
			}
			return runs[runs.length - 1][1];
		}

		/** The first tick that shows the film at moment {@code s} or past it (taking off: before it). */
		public int tickAt(float s) {
			float ticks = 0f;
			for (float[] r : runs) {
				ticks += clampTo(s - r[0], r[1] - r[0]) / r[2];
			}
			return (int) Math.ceil((up ? ticks : total - ticks) - 0.01f);
		}

		private static float clampTo(float v, float max) {
			return Math.max(0f, Math.min(max, v));
		}

		/** Did tick {@code t} reach moment {@code s} of the film (from either side)? */
		public boolean at(int t, float s) {
			return t == tickAt(s);
		}

		/** Putting on: the tick the real stack of {@code rackSlot} goes from the floor onto the body (-1: the suit has none). */
		public int equipTick(int rackSlot) {
			return !up || !has(rackSlot) ? -1 : tickAt(FITTED[rackSlot]);
		}

		/** Taking off: the tick the stack of {@code rackSlot} goes from the body into the floor (-1: there is none). */
		public int removeTick(int rackSlot) {
			return up || !has(rackSlot) ? -1 : tickAt(FITTED[rackSlot]);
		}

		/** The tick the faceplate shuts (on) / starts to open (off); -1 without a helmet. */
		public int faceTick() {
			return has(HEAD) ? tickAt(FACE_SHUT) : -1;
		}

		/** The tick a skip jumps to: the suit is all on (or all on its trays) and the gantry packs itself away. */
		public int packsUp() {
			return tickAt(up ? GantryFilm.PACK + (dome ? GantryFilm.DOME_TIME : 0f) : GantryFilm.SWAP);
		}

		/** Where a swap goes over from this suit to the next one ({@link GantryFilm#HAND_OVER}). */
		public int handOver() {
			return tickAt(GantryFilm.HAND_OVER);
		}
	}

	/** Index: the rack-slot mask, + 16 for a domed helmet, + 32 for taking off. */
	private static final Plan[] PLANS = new Plan[64];

	public static Plan plan(int mask, boolean dome, boolean up) {
		mask &= 15;
		int at = mask | (dome ? 16 : 0) | (up ? 0 : 32);
		Plan p = PLANS[at];
		if (p == null) {
			p = new Plan(mask, dome, up);
			PLANS[at] = p;
		}
		return p;
	}

	/** The plan for suit {@code suitId}'s pieces in {@code slots} (the Hydro's dome is a part of its own). */
	public static Plan plan(int[] slots, String suitId, boolean up) {
		return plan(maskOf(slots), hasDome(suitId), up);
	}

	/** A whole suit going on / coming off. */
	public static final Plan FULL = plan(15, false, true);
	public static final Plan FULL_OFF = plan(15, false, false);

	private GantryTimeline() {
	}

	/**
	 * v0.15.15, explicit user request: is the faceplate on the helmet at tick {@code t}? The HUD and the mob highlight live in
	 * the faceplate, so they come on as it shuts and go dark as it opens. True when the plan has no helmet.
	 */
	public static boolean faceplateOn(Plan plan, float t) {
		int at = plan.faceTick();
		return at < 0 || (plan.up() ? t >= at : t < at);
	}

	// ---------------- the floor and the lift ----------------

	/** Lift height above the floor top (blocks). {@code held}: in a swap it stays up. */
	public static float lift(float t, Plan plan, boolean held) {
		return LIFT * GantryFilm.lift(plan.film(t), plan, held);
	}

	/** The tiles round the lift, in the order their panels go: {to his right, behind him} -- round the ring from in front of him. */
	public static final int[][] RING = { { 0, -1 }, { 1, -1 }, { 1, 0 }, { 1, 1 }, { 0, 1 }, { -1, 1 }, { -1, 0 }, { -1, -1 } };

	/** How thick a panel is (blocks). */
	public static final float SLAB = 3f / 16f;

	/** Where a panel is on its way (0 shut .. 1 open): {outward, up (blocks), tilt (degrees, its inner edge up)}. The whole slab unlocks and lifts first, slides out, then tips up at the edge of the pit. */
	public static float[] slab(float k) {
		return new float[] { 1.03f * SuitFilm.ss(0.18f, 0.72f, k), (SLAB + 0.02f) * SuitFilm.ss(0f, 0.25f, k), 32f * SuitFilm.ss(0.66f, 1f, k) };
	}

	/** The scale the game draws a player at: a point on the model is this much nearer his feet than its pixels say. */
	public static final float BODY = 0.9375f;

	// ---------------- the wearer's body pose ----------------

	/** His arms straight out to his sides, rather than some way round from straight ahead of him. */
	public static final double SIDEWAYS = Math.PI / 2;
	/** In his own view he holds them out in front instead (level, a little apart), where he can see the plates go on. */
	private static final float AHEAD = -1.5f;
	private static final float HANGING = 0.06f;

	/** The wearer's pose at moment {@code s} of the film, in {@link IronManSuitPoses}' key layout. */
	public static float[] key(float s, Plan plan, double round) {
		float[] k = new float[IronManSuitPoses.SIZE];
		float a = GantryFilm.armsOut(s, plan);
		if (round >= SIDEWAYS) {
			k[IronManSuitPoses.RAZ] = HANGING + (GantryFilm.ARMS_OUT - HANGING) * a;
		} else {
			k[IronManSuitPoses.RAX] = AHEAD * a;
			k[IronManSuitPoses.RAY] = (float) round * a;
			k[IronManSuitPoses.RAZ] = HANGING * (1f - a);
		}
		k[IronManSuitPoses.LAX] = k[IronManSuitPoses.RAX];
		k[IronManSuitPoses.LAY] = -k[IronManSuitPoses.RAY];
		k[IronManSuitPoses.LAZ] = -k[IronManSuitPoses.RAZ];
		if (plan.has(CHEST)) { // down at the reactor as it lights
			k[IronManSuitPoses.HX] = 0.09f * SuitFilm.ss(GantryFilm.REACTOR - 0.2f, GantryFilm.REACTOR + 0.1f, s) * (1f - SuitFilm.ss(GantryFilm.REACTOR + 0.35f, GantryFilm.REACTOR + 0.7f, s));
		}
		return k;
	}

	/** The wearer's pose at tick {@code t}, as {weight, key...}. */
	public static float[] pose(float t, Plan plan, double round) {
		float[] out = new float[1 + IronManSuitPoses.SIZE];
		out[0] = smooth(t / 10f) * smooth((plan.total() - t) / 10f);
		System.arraycopy(key(plan.film(t), plan, round), 0, out, 1, IronManSuitPoses.SIZE);
		return out;
	}

	public static float smooth(float x) {
		x = clamp(x);
		return x * x * (3f - 2f * x);
	}

	public static float clamp(float v) {
		return v < 0f ? 0f : (v > 1f ? 1f : v);
	}
}
