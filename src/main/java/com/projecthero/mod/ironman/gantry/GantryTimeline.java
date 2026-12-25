package com.projecthero.mod.ironman.gantry;

import com.projecthero.mod.ironman.suit.IronManSuitPoses;

/**
 * The timetable of a Stark Gantry sequence, as pure functions of the ticks since it started: the server moves the real armour
 * stacks and plays the sounds on it, the client draws the arms, the lifts and every plate of the suit from it.
 *
 * <p>v0.18.11 (user: "remake the gantry animations to match more what happens in the video"): the armour goes on as plates that
 * close round him, several places at once, after the workshop gantries of the first Iron Man films.
 *
 * <h2>On ({@link Plan#up})</h2>
 * <ul>
 *   <li>{@link Plan#low}: the boots rise open out of the lift pad and close round his feet; both side arms bring an open leg shell
 *       each, the shells close and the tool heads drive the bolts;</li>
 *   <li>{@link Plan#chest}: the rear arm sets the spine of the suit on his back and a silver inner frame spreads from it over his
 *       chest and arms; the reactor lights in it; he holds his arms out and the side arms run a ring up each one, the plates
 *       closing behind it; the front lift pushes the chest plate home and the waist plates slide out under it;</li>
 *   <li>{@link Plan#head}: two helmet halves close from the sides, the rear arm brings the faceplate over the top and it swings
 *       down last (the Mk IV Hydro's glass dome after that).</li>
 * </ul>
 * <h2>Off (its own staging, not the reverse)</h2>
 * the dome, the faceplate and the helmet halves; the rings draw the arms' plates off while the chest opens forward on the front
 * lift; the inner frame draws back and the spine lifts off; the leg shells open and sink, the boots fall open; the lift comes
 * down and he steps forward out of the boots, which the floor takes before it closes. In a swap he stays on the lift: the boots
 * sink from under him and the next suit starts ({@code swap}).
 *
 * <p>A piece's real stack is on the body from the tick its first plate shows until the tick its last plate is in the floor
 * ({@link Plan#equipTick} / {@link Plan#removeTick}): the arms carry the worn piece's own plates, so nothing is ever drawn twice.
 */
public final class GantryTimeline {
	/** Lift + hatches + arms coming up before the work starts, and folding away after it. */
	public static final int LEAD = 40;
	public static final int OUTRO = 40;
	/** The three robotic arms -- the two side masts and the rear mast. */
	public static final int ARM_RIGHT = 0;
	public static final int ARM_LEFT = 1;
	public static final int ARM_BACK = 2;
	public static final int ARMS = 3;
	/** How high the centre lift raises the wearer (blocks). */
	public static final float LIFT = 0.5f;

	public static final int LIFT_TO = 14;
	public static final int HATCH_FROM = 3;
	public static final int HATCH_TO = 15;
	public static final int RISE_FROM = 14;
	public static final int RISE_TO = 32;
	public static final int UNFOLD_FROM = 30;
	public static final int UNFOLD_TO = 40;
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

	/** On, from {@link Plan#low}: the boots close, the leg shells are on, their bolts are in. */
	public static final int BOOT_R = 7, BOOT_L = 9, LEG_GRIP = 9, LEG_FIT = 20, LEG_BOLT = 25, LEG_FREE = 29;
	/** On, from {@link Plan#chest}. */
	public static final int BACK_GRIP = 7, BACK_FIT = 16, FRAME = 15, REACTOR = 28;
	public static final int RING_GRIP = 21, RING_HAND = 28, RING_SHOULDER = 43, RING_GONE = 51;
	public static final int FRONT_UP = 40, FRONT_FIT = 49, WAIST = 49, CHEST_BOLT = 54;
	/** On, from {@link Plan#head}. */
	public static final int HELM_GRIP = 13, HELM_FIT = 22, FACE_GRIP = 8, FACE_SWING = 27, FACE_SHUT = 31;
	/** On, from {@link Plan#domeAt}. */
	public static final int DOME_GRIP = 7, DOME_FIT = 19;

	/** Off, from {@link Plan#domeAt}. */
	public static final int OFF_DOME_GRIP = 4, OFF_DOME_PAD = 14, OFF_DOME_SUNK = 19;
	/** Off, from {@link Plan#head}. */
	public static final int OFF_FACE_UP = 4, OFF_FACE_GRIP = 6, OFF_FACE_PAD = 19, OFF_HELM_GRIP = 5, OFF_HELM_HATCH = 14, OFF_HEAD = 24;
	/** Off, from {@link Plan#chest}. */
	public static final int OFF_RING_GRIP = 5, OFF_RING_HAND = 11, OFF_RING_SHOULDER = 17, OFF_RING_OFF = 28, OFF_RING_GONE = 35;
	public static final int OFF_BOLT = 8, OFF_FRONT = 13, OFF_FRONT_OUT = 20, OFF_FRONT_SUNK = 29;
	public static final int OFF_REACTOR = 29, OFF_FRAME = 28, OFF_BACK_GRIP = 33, OFF_BACK = 37, OFF_BACK_PAD = 44, OFF_CHEST = 49;
	/** Off, from {@link Plan#low}. */
	public static final int OFF_LEG_GRIP = 5, OFF_LEG = 9, OFF_LEG_HATCH = 16, OFF_LEGS = 21, OFF_BOOTS = 10;
	/** Off, from {@link Plan#out}: he steps forward, the empty boots sink. */
	public static final int OUT_STEP = 9, OUT_STEPPED = 19, OUT_SINK = 17, OUT_SUNK = 25;
	/** How far forward he steps (blocks). */
	public static final double STEP = 1.0;

	/** When everything in one sequence happens. */
	public static final class Plan {
		private final int mask;
		private final boolean dome, up;
		private final int low, chest, head, domeAt, out, total;

		private Plan(int mask, boolean dome, boolean up) {
			this.mask = mask;
			this.dome = dome && (mask & 1) != 0;
			this.up = up;
			boolean lows = (mask & (1 << LEGS | 1 << FEET)) != 0, chests = (mask & 1 << CHEST) != 0, heads = (mask & 1) != 0;
			if (up) {
				low = LEAD;
				chest = lows ? low + 14 : LEAD;
				head = chests ? chest + 42 : lows ? low + 32 : LEAD;
				domeAt = head + 31;
				out = this.dome ? head + 54 : heads ? head + 36 : chests ? chest + 58 : lows ? low + 32 : LEAD;
			} else {
				domeAt = LEAD;
				head = this.dome ? domeAt + 14 : LEAD;
				chest = heads ? head + 16 : LEAD;
				low = chests ? chest + 38 : heads ? head + 24 : LEAD;
				out = lows ? low + 22 : chests ? chest + 50 : heads ? head + 26 : LEAD;
			}
			total = out + OUTRO;
		}

		public int mask() { return mask; }
		public boolean dome() { return dome; }
		public boolean up() { return up; }
		/** The first tick of the work on the boots and legs / the chest and arms / the helmet / the glass dome. */
		public int low() { return low; }
		public int chest() { return chest; }
		public int head() { return head; }
		public int domeAt() { return domeAt; }
		/** The work is done: the gantry folds away from here ({@link #OUTRO} ticks). */
		public int out() { return out; }
		public int total() { return total; }

		public boolean has(int rackSlot) {
			return (mask & 1 << rackSlot) != 0;
		}

		/** Putting on: the tick the real stack of {@code rackSlot} goes from the floor onto the body (-1: the suit has none). */
		public int equipTick(int rackSlot) {
			if (!up || !has(rackSlot)) {
				return -1;
			}
			return switch (rackSlot) {
				case HEAD -> head + 1;
				case CHEST -> chest;
				case LEGS -> low + 2;
				default -> low;
			};
		}

		/** Taking off: the tick the stack of {@code rackSlot} goes from the body into the floor (-1: there is none). */
		public int removeTick(int rackSlot, boolean swap) {
			if (up || !has(rackSlot)) {
				return -1;
			}
			return switch (rackSlot) {
				case HEAD -> head + OFF_HEAD;
				case CHEST -> chest + OFF_CHEST;
				case LEGS -> low + OFF_LEGS;
				default -> swap ? out - 1 : out + OUT_SUNK;
			};
		}

		/** The tick the faceplate shuts (on) / starts to open (off); -1 without a helmet. */
		public int faceTick() {
			return !has(HEAD) ? -1 : up ? head + FACE_SHUT : head;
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

	// ---------------- the floor, the lift, the masts ----------------

	/** Ticks into the lead-in, or to go until the end -- whichever is nearer. */
	private static float edge(float t, Plan plan) {
		return Math.min(t, plan.total() - t);
	}

	/** Lift height above the floor top (blocks). Taking a suit off it comes down first, so he can step out of the boots. */
	public static float lift(float t, Plan plan) {
		if (!plan.up() && t > plan.out()) {
			return LIFT * (1f - smooth((t - plan.out()) / 8f));
		}
		return LIFT * smooth(edge(t, plan) / LIFT_TO);
	}

	/** Hatch panels: 0 shut .. 1 fully slid open. */
	public static float hatch(float t, Plan plan) {
		return smooth((edge(t, plan) - HATCH_FROM) / (float) (HATCH_TO - HATCH_FROM));
	}

	/** The front hatch: taking a suit off it shuts early, he steps out onto it. */
	public static float frontHatch(float t, Plan plan) {
		return !plan.up() && t > plan.out() ? 1f - smooth((t - plan.out()) / 8f) : hatch(t, plan);
	}

	/** Arm masts: 0 sunk in the floor .. 1 fully up. */
	public static float rise(float t, Plan plan) {
		return smooth((edge(t, plan) - RISE_FROM) / (float) (RISE_TO - RISE_FROM));
	}

	/** Arms: 0 folded upright .. 1 at the ready hover. */
	public static float unfold(float t, Plan plan) {
		return smooth((edge(t, plan) - UNFOLD_FROM) / (float) (UNFOLD_TO - UNFOLD_FROM));
	}

	/** How far forward of the lift he has stepped (blocks). */
	public static double step(float t, Plan plan) {
		return plan.up() || !plan.has(FEET) ? 0.0 : STEP * smooth((t - plan.out() - OUT_STEP) / (float) (OUT_STEPPED - OUT_STEP));
	}

	/** How far the empty boots have sunk into the pad (0..1); in a swap from under his feet, before the hand-over. */
	public static float bootsSunk(float t, Plan plan, boolean swap) {
		float from = swap ? plan.out() - 6 : plan.out() + OUT_SINK, to = swap ? plan.out() - 1 : plan.out() + OUT_SUNK;
		return smooth((t - from) / (to - from));
	}

	// ---------------- the parts' way between the floor and the body ----------------

	/** What the arms and lifts carry: a leg shell, a helmet half (one a side), the chest front, the spine, the faceplate, the dome. */
	public static final int C_LEG = 0, C_HELM = 1, C_FRONT = 2, C_BACK = 3, C_FACE = 4, C_DOME = 5;

	private static final float SUNK = -2.4f;
	/** {tick, out to its side, up, back} (blocks from its place on the body). */
	private static final float[][][] ON = {
			{ { 2, 0.86f, -1.7f, -0.28f }, { 8, 0.86f, -0.55f, -0.28f }, { 10, 0.86f, -0.55f, -0.28f }, { 16, 0.45f, 0.05f, -0.2f },
					{ LEG_FIT, 0f, 0f, 0f } },
			{ { 6, 0.8f, SUNK - 0.5f, -0.28f }, { 12, 0.8f, -1.8f, -0.28f }, { 14, 0.8f, -1.8f, -0.28f }, { 19, 0.42f, 0.02f, -0.04f },
					{ HELM_FIT, 0f, 0f, 0f } },
			{ { 27, 0f, SUNK, -0.84f }, { FRONT_UP, 0f, 0f, -0.84f }, { FRONT_UP + 1, 0f, 0f, -0.84f }, { FRONT_FIT, 0f, 0f, 0f } },
			{ { 0, 0f, SUNK, 0.66f }, { 6, 0f, -1.2f, 0.66f }, { 8, 0f, -1.2f, 0.66f }, { 13, 0f, 0.04f, 0.42f }, { BACK_FIT, 0f, 0f, 0f } },
			{ { 1, 0f, SUNK - 0.6f, 1.1f }, { 7, 0f, -2.15f, 1.1f }, { 9, 0f, -2.15f, 1.1f }, { 16, 0f, 0.45f, 1.1f }, { 22, 0f, 0.5f, 0.1f },
					{ 26, 0f, 0f, 0f } },
			{ { 0, 0f, SUNK - 0.6f, 0.78f }, { 5, 0f, -2.2f, 0.78f }, { 8, 0f, -2.2f, 0.78f }, { 14, 0f, 0.62f, 0.7f }, { 17, 0f, 0.5f, 0f },
					{ DOME_FIT, 0f, 0f, 0f } } };
	private static final float[][][] OFF = {
			{ { OFF_LEG, 0f, 0f, 0f }, { 12, 0.45f, 0.05f, -0.2f }, { OFF_LEG_HATCH, 0.86f, -0.55f, -0.28f }, { OFF_LEGS, 0.86f, -1.7f, -0.28f } },
			{ { OFF_HELM_GRIP + 1, 0f, 0f, 0f }, { 9, 0.42f, 0.02f, -0.04f }, { OFF_HELM_HATCH, 0.8f, -1.8f, -0.28f }, { 20, 0.8f, SUNK - 0.5f, -0.28f } },
			{ { OFF_FRONT, 0f, 0f, 0f }, { OFF_FRONT_OUT, 0f, 0f, -0.84f }, { OFF_FRONT_SUNK, 0f, SUNK, -0.84f } },
			{ { OFF_BACK - 3, 0f, 0f, 0f }, { OFF_BACK, 0f, 0.04f, 0.42f }, { OFF_BACK_PAD, 0f, -1.2f, 0.66f }, { OFF_CHEST, 0f, SUNK, 0.66f } },
			{ { OFF_FACE_GRIP, 0f, 0f, 0f }, { 8, 0f, 0.5f, 0.1f }, { 12, 0f, 0.45f, 1.1f }, { OFF_FACE_PAD, 0f, -2.15f, 1.1f },
					{ OFF_HEAD, 0f, SUNK - 0.6f, 1.1f } },
			{ { OFF_DOME_GRIP, 0f, 0f, 0f }, { 6, 0f, 0.5f, 0f }, { 8, 0f, 0.62f, 0.7f }, { OFF_DOME_PAD, 0f, -2.2f, 0.78f },
					{ OFF_DOME_SUNK, 0f, SUNK - 0.6f, 0.78f } } };

	private static int anchor(int c, Plan plan) {
		return switch (c) {
			case C_LEG -> plan.low();
			case C_FRONT, C_BACK -> plan.chest();
			case C_DOME -> plan.domeAt();
			default -> plan.head();
		};
	}

	/**
	 * Where part {@code c} is, {out to its side, up, back} in blocks from its place on the body (the wearer up on the lift); null
	 * while it is under the floor.
	 */
	public static float[] carry(int c, float t, Plan plan) {
		float[][] k = (plan.up() ? ON : OFF)[c];
		float a = t - anchor(c, plan);
		if (plan.up() ? a <= k[0][0] : a >= k[k.length - 1][0]) {
			return null;
		}
		return at(k, a);
	}

	private static float[] at(float[][] k, float a) {
		if (a <= k[0][0]) {
			return new float[] { k[0][1], k[0][2], k[0][3] };
		}
		for (int i = 0; i + 1 < k.length; i++) {
			if (a < k[i + 1][0]) {
				float u = smooth((a - k[i][0]) / (k[i + 1][0] - k[i][0]));
				return new float[] { k[i][1] + (k[i + 1][1] - k[i][1]) * u, k[i][2] + (k[i + 1][2] - k[i][2]) * u,
						k[i][3] + (k[i + 1][3] - k[i][3]) * u };
			}
		}
		float[] l = k[k.length - 1];
		return new float[] { l[1], l[2], l[3] };
	}

	/** The faceplate's swing: 0 = up over the brow, 1 = shut. */
	public static float face(float t, Plan plan) {
		float a = t - plan.head();
		return plan.up() ? clamp((a - FACE_SWING) / (FACE_SHUT - FACE_SWING)) : 1f - clamp(a / OFF_FACE_UP);
	}

	/** The arm ring: {how far along its way from the hatch to the arm (0..1), pixels down the arm from the shoulder}; null = stowed. */
	public static float[] ring(float t, Plan plan) {
		if (!plan.has(CHEST)) {
			return null;
		}
		float a = t - plan.chest(), hand = 13.5f, shoulder = -0.5f;
		if (plan.up()) {
			if (a <= 15 || a >= RING_GONE) {
				return null;
			}
			float way = a < RING_SHOULDER ? smooth((a - RING_GRIP) / (RING_HAND - RING_GRIP)) : 1f - smooth((a - RING_SHOULDER - 2) / (RING_GONE - RING_SHOULDER - 2));
			return new float[] { way, a < RING_SHOULDER + 2 ? hand + (shoulder - hand) * clamp((a - RING_HAND) / (RING_SHOULDER - RING_HAND)) : shoulder };
		}
		if (a <= -1 || a >= OFF_RING_GONE) {
			return null;
		}
		float way = a < OFF_RING_OFF ? smooth((a - OFF_RING_GRIP) / (OFF_RING_HAND - OFF_RING_GRIP)) : 1f - smooth((a - OFF_RING_OFF) / (OFF_RING_GONE - OFF_RING_OFF));
		float d = a < OFF_RING_SHOULDER ? hand + (shoulder - hand) * smooth((a - OFF_RING_HAND) / (OFF_RING_SHOULDER - OFF_RING_HAND))
				: shoulder + (hand - shoulder) * clamp((a - OFF_RING_SHOULDER - 1) / (OFF_RING_OFF - OFF_RING_SHOULDER - 1));
		return new float[] { way, d };
	}

	/** The tick (from {@link Plan#chest}) the ring passes {@code d} pixels down the arm, doing its work. */
	public static float ringAt(float d, Plan plan) {
		float k = (13.5f - d) / 14f;
		return plan.up() ? RING_HAND + k * (RING_SHOULDER - RING_HAND) : OFF_RING_OFF - k * (OFF_RING_OFF - OFF_RING_SHOULDER - 1);
	}

	/** A lift pad's top (blocks above the floor; -0.86 = sunk): the front one carries the chest plate, the rear one the rear arm's parts. */
	public static double pad(boolean front, float t, Plan plan) {
		double h = PAD_DOWN;
		if (front) {
			if (plan.has(CHEST)) {
				float a = t - plan.chest();
				float k = plan.up() ? smooth((a - 27) / (FRONT_UP - 27f)) * (1f - smooth((a - FRONT_FIT - 1) / 8f))
						: smooth(a / 8f) * (1f - smooth((a - OFF_FRONT_OUT) / (float) (OFF_FRONT_SUNK - OFF_FRONT_OUT)));
				h = PAD_DOWN + (FRONT_PAD_UP - PAD_DOWN) * k;
			}
			return h;
		}
		for (int c : new int[] { C_BACK, C_FACE, C_DOME }) {
			if (!plan.has(c == C_BACK ? CHEST : HEAD) || c == C_DOME && !plan.dome()) {
				continue;
			}
			float a = t - anchor(c, plan);
			float[] w = plan.up() ? c == C_BACK ? new float[] { 0, 6, 9, 14 } : c == C_FACE ? new float[] { 1, 7, 10, 15 } : new float[] { 0, 5, 9, 14 }
					: c == C_BACK ? new float[] { 37, 42, 44, 49 } : c == C_FACE ? new float[] { 12, 17, 19, 24 } : new float[] { 8, 12, 14, 19 };
			h = Math.max(h, PAD_DOWN * (1f - smooth((a - w[0]) / (w[1] - w[0])) * (1f - smooth((a - w[2]) / (w[3] - w[2])))));
		}
		return h;
	}

	public static final double PAD_DOWN = -0.86;
	/** The front pad's highest: at his hips, so it does not hide the chest plate its fork holds up. */
	public static final double FRONT_PAD_UP = 0.8;

	/** The front lift's two rams: how far they reach back toward him (0..1). */
	public static float rams(float t, Plan plan) {
		float a = t - plan.chest();
		return plan.up() ? smooth((a - FRONT_UP - 1) / (float) (FRONT_FIT - FRONT_UP - 1)) * (1f - smooth((a - FRONT_FIT) / 4f))
				: smooth((a - 8) / 4f) * (1f - smooth((a - OFF_FRONT) / (float) (OFF_FRONT_OUT - OFF_FRONT)));
	}

	// ---------------- the inner frame ----------------

	/** How far band {@code row} of {@code rows} of the silver frame is out: the torso from the spine, then down the arms ({@code arm}). */
	public static float frameOut(boolean arm, int row, float t, Plan plan) {
		if (!plan.has(CHEST)) {
			return 0f;
		}
		float a = t - plan.chest(), d = arm ? 4f + row * 2f : row * 1.6f;
		return plan.up() ? smooth((a - FRAME - d) / 3f) : 1f - smooth((a - OFF_FRAME - (10f - d) * 0.8f) / 3f);
	}

	/** The chest reactor's light while the front plate is off it, 0..1.6 (over 1 = the flash as it starts). */
	public static float reactor(float t, Plan plan) {
		float a = t - plan.chest();
		if (plan.up()) {
			return a < REACTOR ? 0f : a < REACTOR + 2 ? 1.6f : Math.max(1f, 1.6f - (a - REACTOR - 2) * 0.1f);
		}
		return 1f - clamp((a - OFF_REACTOR) / 4f);
	}

	// ---------------- the wearer's body pose ----------------

	/** The wearer's resting arm pose during a sequence: tilted forward / out (radians). */
	public static final float ARM_X = -0.18f;
	public static final float ARM_Z = 0.62f;
	/** Held out for the rings: level, this far round from straight ahead. */
	public static final float OUT_X = -1.5f;
	public static final float OUT_Y = 0.8f;

	/** How far (0..1) his arms are held out for the rings. */
	public static float armsOut(float t, Plan plan) {
		if (!plan.has(CHEST)) {
			return 0f;
		}
		float a = t - plan.chest();
		return plan.up() ? smooth((a - 18) / 8f) * (1f - smooth((a - RING_SHOULDER - 3) / 8f))
				: smooth(a / 9f) * (1f - smooth((a - OFF_RING_OFF - 1) / 7f));
	}

	/** A point {@code d} model pixels down the arm held out {@code round} from straight ahead ({@link #OUT_Y}), from the shoulder, in the wearer's frame (blocks; y from the feet). */
	public static double[] armPoint(boolean right, double d, double round) {
		double c = Math.sin(-OUT_X), x = 5 + d * c * Math.sin(round), y = 22 - d * Math.cos(OUT_X), z = -d * c * Math.cos(round);
		return new double[] { (right ? x : -x) / 16.0, y / 16.0, z / 16.0 };
	}

	/** The wearer's pose at tick {@code t}, as {weight, key...} in {@link IronManSuitPoses}' key layout. */
	public static float[] pose(float t, Plan plan) {
		return pose(t, plan, OUT_Y);
	}

	/** The same with his arms held out {@code round} from straight ahead (his own view brings them nearer together). */
	public static float[] pose(float t, Plan plan, float round) {
		int total = plan.total();
		// taking a suit off he is his own man again as he steps out
		float w = smooth(t / 10f) * (plan.up() ? smooth((total - t) / 10f) : 1f - smooth((t - plan.out()) / 9f));
		float[] out = new float[1 + IronManSuitPoses.SIZE];
		out[0] = w;
		float a = armsOut(t, plan);
		out[1 + IronManSuitPoses.RAX] = ARM_X + (OUT_X - ARM_X) * a;
		out[1 + IronManSuitPoses.LAX] = out[1 + IronManSuitPoses.RAX];
		out[1 + IronManSuitPoses.RAY] = round * a;
		out[1 + IronManSuitPoses.LAY] = -round * a;
		out[1 + IronManSuitPoses.RAZ] = ARM_Z * (1f - a);
		out[1 + IronManSuitPoses.LAZ] = -ARM_Z * (1f - a);
		out[1 + IronManSuitPoses.RLZ] = 0.03f;
		out[1 + IronManSuitPoses.LLZ] = -0.03f;
		// the head follows the work: down at the boots, along one arm, straight ahead for the helmet
		boolean lows = plan.has(LEGS) || plan.has(FEET);
		float down = !lows ? 0f : plan.up() ? smooth((t - plan.low() + 6) / 8f) * (1f - smooth((t - plan.low() - 22) / 10f))
				: smooth((t - plan.low()) / 8f) * (1f - smooth((t - plan.out()) / 8f));
		float glance = !plan.has(CHEST) ? 0f : plan.up() ? smooth((t - plan.chest() - 28) / 5f) * (1f - smooth((t - plan.chest() - 40) / 6f))
				: smooth((t - plan.chest() - 16) / 5f) * (1f - smooth((t - plan.chest() - 27) / 6f));
		out[1 + IronManSuitPoses.HX] = 0.05f + 0.5f * down + 0.15f * glance;
		out[1 + IronManSuitPoses.HY] = 0.4f * glance;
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
