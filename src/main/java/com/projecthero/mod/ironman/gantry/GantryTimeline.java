package com.projecthero.mod.ironman.gantry;

import com.projecthero.mod.ironman.suit.IronManSuitPoses;

/**
 * The timetable of a Stark Gantry sequence, as pure functions of the ticks since it started: the server moves the real armour
 * stacks and plays the sounds on it, the client draws the arms, the lifts and every plate of the suit from it.
 *
 * <p>v0.18.11 (user: "remake the gantry animations to match more what happens in the video"): the armour goes on as plates that
 * close round him, several places at once, after the workshop gantries of the first Iron Man films.
 *
 * <p>v0.18.11 round 2 (user: "more of the floor opens up for arms to come out of and pieces to be grabbed from the open floor"): all
 * eight tiles round the lift open ({@link #panel}) and the parts stand on trays in the pit; the four arms ({@link GantryArms}) take each
 * one up out of it, and put it back there when the suit comes off.
 *
 * <h2>On ({@link Plan#up})</h2>
 * <ul>
 *   <li>{@link Plan#low}: each side arm brings a boot, which closes round his foot, then an open leg shell; the shells close and the
 *       tool heads drive the bolts;</li>
 *   <li>{@link Plan#chest}: the rear arm sets the spine of the suit on his back and a silver inner frame spreads from it over his
 *       chest and arms; the reactor lights in it; he holds his arms out and the side arms run a ring up each one, laying the sleeve's
 *       plates behind it; the front arm presses the chest plate home and the waist plates slide out under it;</li>
 *   <li>{@link Plan#head}: two helmet halves close from the sides, the rear arm brings the faceplate over the top and it swings
 *       down last (the Mk IV Hydro's glass dome after that).</li>
 * </ul>
 * <h2>Off (its own staging, not the reverse)</h2>
 * the dome, the faceplate and the helmet halves; the rings draw the arms' plates off while the front arm takes the chest plate; the
 * inner frame draws back and the spine lifts off; the leg shells open and go down, the boots fall open; the lift comes down and he
 * steps forward out of the boots, which the floor takes before it closes. In a swap he stays on the lift: the boots sink from under
 * him and the next suit starts ({@code swap}).
 *
 * <p>A piece's real stack is on the body from the tick its first plate shows until the tick its last plate is in the floor
 * ({@link Plan#equipTick} / {@link Plan#removeTick}): the arms carry the worn piece's own plates, so nothing is ever drawn twice.
 */
public final class GantryTimeline {
	/** Lift + hatches + arms coming up before the work starts, and folding away after it. */
	public static final int LEAD = 44;
	public static final int OUTRO = 44;
	/** The robotic arms -- the two side masts, the rear mast and (v0.18.11) the front one. */
	public static final int ARM_RIGHT = 0;
	public static final int ARM_LEFT = 1;
	public static final int ARM_BACK = 2;
	public static final int ARM_FRONT = 3;
	public static final int ARMS = 4;
	/** How high the centre lift raises the wearer (blocks). */
	public static final float LIFT = 0.5f;

	public static final int LIFT_TO = 14;
	public static final int HATCH_FROM = 3;
	public static final int HATCH_TO = 27;
	/** The panels go one after another round the ring, this far apart, each this long on its way. */
	public static final float PANEL_GAP = 1.6f, PANEL_TICKS = 12.8f;
	public static final int RISE_FROM = 24;
	public static final int RISE_TO = 38;
	public static final int UNFOLD_FROM = 35;
	public static final int UNFOLD_TO = 44;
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

	/** On, from {@link Plan#low}: the boots, then the leg shells and their bolts. */
	public static final int BOOT_GRIP = 8, BOOT_FIT = 21, BOOT_R = 26, BOOT_L = 28, BOOT_FREE = 24;
	public static final int LEG_GRIP = 33, LEG_FIT = 47, LEG_BOLT = 53, LEG_FREE = 55;
	/** On, from {@link Plan#chest}. */
	public static final int BACK_GRIP = 9, BACK_FIT = 21, FRAME = 20, REACTOR = 35;
	public static final int RING_GRIP = 33, RING_HAND = 43, RING_SHOULDER = 61, RING_CLEAR = 65, RING_GONE = 72;
	public static final int FRONT_GRIP = 37, FRONT_UP = 48, FRONT_FIT = 60, WAIST = 60, CHEST_BOLT = 66;
	/** On, from {@link Plan#head}. */
	public static final int HELM_GRIP = 18, HELM_FIT = 32, FACE_GRIP = 9, FACE_SWING = 36, FACE_SHUT = 41;
	/** On, from {@link Plan#domeAt}. */
	public static final int DOME_GRIP = 11, DOME_FIT = 25;

	/** Off, from {@link Plan#domeAt}. */
	public static final int OFF_DOME_GRIP = 5, OFF_DOME_PAD = 19;
	/** Off, from {@link Plan#head}. */
	public static final int OFF_FACE_UP = 5, OFF_FACE_GRIP = 11, OFF_FACE_PAD = 28, OFF_HELM_GRIP = 9, OFF_HELM_HATCH = 24, OFF_HEAD = 29;
	/** Off, from {@link Plan#chest}. */
	public static final int OFF_RING_GRIP = 8, OFF_RING_HAND = 17, OFF_RING_SHOULDER = 25, OFF_RING_OFF = 40, OFF_RING_GONE = 50;
	public static final int OFF_BOLT = 9, OFF_FRONT = 16, OFF_FRONT_OUT = 24, OFF_FRONT_SUNK = 36;
	public static final int OFF_REACTOR = 37, OFF_FRAME = 35, OFF_BACK_GRIP = 41, OFF_BACK = 47, OFF_BACK_PAD = 57, OFF_CHEST = 58;
	/** Off, from {@link Plan#low}. */
	public static final int OFF_LEG_GRIP = 11, OFF_LEG = 14, OFF_LEG_HATCH = 29, OFF_LEGS = 30, OFF_BOOTS = 14;
	/** Off, from {@link Plan#out}: the front arm folds, its panel shuts, he steps forward onto it, the empty boots sink. */
	public static final int OUT_ARM = 11, OUT_PANEL = 6, OUT_SHUT = 18, OUT_STEP = 19, OUT_STEPPED = 31, OUT_SINK = 30, OUT_SUNK = 39;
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
				chest = lows ? low + 28 : LEAD;
				head = chests ? chest + 64 : lows ? low + 55 : LEAD;
				domeAt = head + 42;
				out = this.dome ? domeAt + 31 : heads ? head + 45 : chests ? chest + 76 : lows ? low + 62 : LEAD;
			} else {
				domeAt = LEAD;
				head = this.dome ? domeAt + 26 : LEAD;
				chest = heads ? head + 24 : LEAD;
				low = chests ? chest + 46 : heads ? head + 27 : LEAD;
				out = lows ? low + 36 : chests ? chest + 64 : heads ? head + 36 : LEAD;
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
				case HEAD -> head + FACE_GRIP - 1;
				case CHEST -> chest + BACK_GRIP - 1;
				case LEGS -> low + LEG_GRIP - 1;
				default -> low + BOOT_GRIP - 1;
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

	/** The tiles round the lift, in the order their panels go: {to his right, behind him} -- round the ring from behind. */
	public static final int[][] RING = { { 0, 1 }, { 1, 1 }, { 1, 0 }, { 1, -1 }, { 0, -1 }, { -1, -1 }, { -1, 0 }, { -1, 1 } };
	public static final int FRONT_PANEL = 4;

	/** Panel {@code i} of {@link #RING}: 0 = shut flush .. 1 = standing at the edge of the pit. Taking a suit off the front one shuts early: he steps out onto it. */
	public static float panel(int i, float t, Plan plan) {
		if (!plan.up() && i == FRONT_PANEL && t > plan.out()) {
			return 1f - clamp((t - plan.out() - OUT_PANEL) / (OUT_SHUT - OUT_PANEL));
		}
		return clamp((edge(t, plan) - HATCH_FROM - PANEL_GAP * i) / PANEL_TICKS);
	}

	/** Every panel: 0 all shut .. 1 the whole pit open. */
	public static float hatch(float t, Plan plan) {
		return clamp((edge(t, plan) - HATCH_FROM) / (float) (HATCH_TO - HATCH_FROM));
	}

	public static float frontHatch(float t, Plan plan) {
		return panel(FRONT_PANEL, t, plan);
	}

	/** How thick a panel is (blocks). */
	public static final float SLAB = 3f / 16f;

	/** Where a panel is on its way ({@link #panel}): {outward, up (blocks), tilt (degrees, its inner edge up)}. The whole slab unlocks and lifts first, clear of the tile it slides out over. */
	public static float[] slab(float k) {
		float up = smooth(k / 0.3f), out = smooth((k - 0.22f) / 0.68f);
		return new float[] { 1.03f * out, (SLAB + 0.06f) * up, 4f * up + 10f * smooth((k - 0.4f) / 0.6f) };
	}

	/** How far (0..1) the trays with the suit's parts are up from under the pit's floor: in a swap the old suit goes down and the new one comes up on them. */
	public static float trays(float t, Plan plan, boolean swapOff, boolean swapOn) {
		return swapOn ? smooth((t - LEAD) / 6f) : swapOff ? 1f - smooth((t - plan.out() + 6f) / 6f) : 1f;
	}

	/** The trays in the pit: {out, back (blocks from the lift's middle), half-width, 1 = one a side, the rack slot it holds}. */
	public static final double[][] TRAYS = { { 0.92, -1.12, 0.17, 1, LEGS }, { 0.92, 0.62, 0.2, 1, HEAD }, { 0, -0.98, 0.26, 0, CHEST }, { 0, 0.72, 0.26, 0, CHEST },
			{ -0.62, 1.16, 0.18, 0, HEAD }, { 0.6, 1.12, 0.22, 0, HEAD }, { 1.2, 1.16, 0.15, 1, FEET }, { 0.94, -0.5, 0.17, 1, CHEST } };

	/** Arm masts: 0 sunk in the floor .. 1 fully up. */
	public static float rise(float t, Plan plan) {
		return smooth((edge(t, plan) - RISE_FROM) / (float) (RISE_TO - RISE_FROM));
	}

	/** Arms: 0 folded upright .. 1 at the ready hover. */
	public static float unfold(float t, Plan plan) {
		return smooth((edge(t, plan) - UNFOLD_FROM) / (float) (UNFOLD_TO - UNFOLD_FROM));
	}

	/** The front arm's own mast: taking a suit off it is down again before he steps out over it. */
	public static float riseFront(float t, Plan plan) {
		return !plan.up() && t > plan.out() ? 1f - smooth((t - plan.out() - 2) / (OUT_ARM - 2f)) : rise(t, plan);
	}

	public static float unfoldFront(float t, Plan plan) {
		return !plan.up() && t > plan.out() ? 1f - smooth((t - plan.out()) / 5f) : unfold(t, plan);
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

	/** What the arms carry: a leg shell, a helmet half (one a side), the chest front, the spine, the faceplate, the dome, a boot. */
	public static final int C_LEG = 0, C_HELM = 1, C_FRONT = 2, C_BACK = 3, C_FACE = 4, C_DOME = 5, C_BOOT = 6, CARRIES = 7;

	/** The scale the game draws a player at: a point on the model is this much nearer his feet than its pixels say. */
	public static final float BODY = 0.9375f;
	/** The trays' tops (blocks from the floor's top): the pit is one block deep. */
	public static final float TRAY = -0.86f;

	/** The place of a part in the pit ({@code x}, {@code z}: its middle, blocks from the lift's; {@code bx, by, bz}: the same point and the bottom of it on the body, pixels), as a carry. */
	private static float[] park(double x, double z, double bx, double by, double bz) {
		return new float[] { (float) (x / BODY - bx / 16), (float) ((TRAY + 0.01 - LIFT) / BODY - by / 16), (float) (z / BODY - bz / 16) };
	}

	/** Per part: where it stands in the pit {out to its side, up, back} (blocks from its place on the body, the lift up). */
	private static final float[][] PARK = {
			park(0.92, -1.12, 2, 0, 0), park(0.92, 0.62, 3.5, 24, 0), park(0, -0.98, 0, 12, -2.5), park(0, 0.72, 0, 12, 2.5),
			park(-0.62, 1.16, 0, 24, -4.5), park(0.6, 1.12, 0, 23.5, 0), park(1.2, 1.16, 2, 0, 0) };
	/** The middle of the arm ring standing round its sleeve in the pit: out, up, back. */
	public static final double RING_X = 0.94, RING_Y = -0.3, RING_Z = -0.5;

	/** {tick, out to its side, up, back} (blocks from its place on the body). */
	private static final float[][][] ON = {
			{ pit(LEG_GRIP + 1, C_LEG), { 40, 0.78f, 0.06f, -0.5f }, { 44, 0.4f, 0.05f, -0.12f }, { LEG_FIT, 0f, 0f, 0f } },
			{ pit(HELM_GRIP + 1, C_HELM), { 26, 0.74f, -0.05f, 0.3f }, { 30, 0.34f, 0.01f, 0f }, { HELM_FIT, 0f, 0f, 0f } },
			{ pit(FRONT_GRIP + 1, C_FRONT), { FRONT_UP, 0f, 0f, -0.86f }, { FRONT_UP + 2, 0f, 0f, -0.84f }, { FRONT_FIT, 0f, 0f, 0f } },
			{ pit(BACK_GRIP + 1, C_BACK), { 17, 0f, 0.04f, 0.5f }, { BACK_FIT, 0f, 0f, 0f } },
			{ pit(FACE_GRIP + 1, C_FACE), { 21, -0.64f, -0.7f, 1.02f }, { 28, 0f, 0.42f, -0.02f }, { FACE_SWING, 0f, 0f, 0f } },
			{ pit(DOME_GRIP + 1, C_DOME), { 18, 0.75f, -1.0f, 0.95f }, { 23, 0f, 0.5f, 0f }, { DOME_FIT, 0f, 0f, 0f } },
			{ pit(BOOT_GRIP + 1, C_BOOT), { 14, 0.85f, 0.14f, 0.6f }, { 18, 0.42f, 0.07f, 0.08f }, { BOOT_FIT, 0f, 0f, 0f } } };
	private static final float[][][] OFF = {
			{ { OFF_LEG, 0f, 0f, 0f }, { 18, 0.4f, 0.05f, -0.12f }, { 22, 0.78f, 0.06f, -0.5f }, pit(OFF_LEG_HATCH, C_LEG) },
			{ { OFF_HELM_GRIP + 1, 0f, 0f, 0f }, { 13, 0.34f, 0.01f, 0f }, { 17, 0.74f, -0.05f, 0.3f }, pit(OFF_HELM_HATCH, C_HELM) },
			{ { OFF_FRONT, 0f, 0f, 0f }, { OFF_FRONT_OUT, 0f, 0f, -0.86f }, pit(OFF_FRONT_SUNK, C_FRONT) },
			{ { OFF_BACK - 4, 0f, 0f, 0f }, { OFF_BACK, 0f, 0.04f, 0.5f }, pit(OFF_BACK_PAD, C_BACK) },
			{ { OFF_FACE_GRIP + 1, 0f, 0f, 0f }, { 15, 0f, 0.42f, -0.02f }, { 21, -0.64f, -0.7f, 1.02f }, pit(OFF_FACE_PAD, C_FACE) },
			{ { OFF_DOME_GRIP + 1, 0f, 0f, 0f }, { 9, 0f, 0.5f, 0f }, { 14, 0.75f, -1.0f, 0.95f }, pit(OFF_DOME_PAD, C_DOME) },
			{ { 0, 0f, 0f, 0f } } };

	private static float[] pit(int tick, int c) {
		return new float[] { tick, PARK[c][0], PARK[c][1], PARK[c][2] };
	}

	private static int anchor(int c, Plan plan) {
		return switch (c) {
			case C_LEG, C_BOOT -> plan.low();
			case C_FRONT, C_BACK -> plan.chest();
			case C_DOME -> plan.domeAt();
			default -> plan.head();
		};
	}

	/**
	 * Where part {@code c} is, {out to its side, up, back} in blocks from its place on the body (the wearer up on the lift): in the
	 * pit until an arm takes it, home on the body, or put back.
	 */
	public static float[] carry(int c, float t, Plan plan) {
		return at((plan.up() ? ON : OFF)[c], t - anchor(c, plan));
	}

	/** Is part {@code c} standing on its tray in the pit? */
	public static boolean stowed(int c, float t, Plan plan) {
		float a = t - anchor(c, plan);
		return plan.up() ? a <= ON[c][0][0] : c != C_BOOT && a >= OFF[c][OFF[c].length - 1][0];
	}

	/** Along the keys in one flowing movement: it only comes to rest at the ends and where two keys hold the same place. */
	private static float[] at(float[][] k, float a) {
		int n = k.length;
		if (a <= k[0][0] || n == 1) {
			return new float[] { k[0][1], k[0][2], k[0][3] };
		}
		for (int i = 0; i + 1 < n; i++) {
			if (a < k[i + 1][0]) {
				float h = k[i + 1][0] - k[i][0], u = (a - k[i][0]) / h, u2 = u * u, u3 = u2 * u;
				float[] out = new float[3];
				for (int x = 0; x < 3; x++) {
					out[x] = (2 * u3 - 3 * u2 + 1) * k[i][x + 1] + (u3 - 2 * u2 + u) * h * slope(k, i, x + 1) + (3 * u2 - 2 * u3) * k[i + 1][x + 1]
							+ (u3 - u2) * h * slope(k, i + 1, x + 1);
				}
				return out;
			}
		}
		float[] l = k[n - 1];
		return new float[] { l[1], l[2], l[3] };
	}

	/** The speed through key {@code i}: none at the ends or where it turns back, else between its two sides' (never overshooting). */
	private static float slope(float[][] k, int i, int x) {
		if (i == 0 || i == k.length - 1) {
			return 0f;
		}
		float a = (k[i][x] - k[i - 1][x]) / (k[i][0] - k[i - 1][0]), b = (k[i + 1][x] - k[i][x]) / (k[i + 1][0] - k[i][0]);
		return a * b <= 0f ? 0f : 2f * a * b / (a + b);
	}

	/** The faceplate's swing: 0 = up over the brow, 1 = shut (it hangs shut in the pit and opens on its way up). */
	public static float face(float t, Plan plan) {
		float a = t - plan.head();
		return plan.up() ? Math.max(1f - smooth((a - FACE_GRIP - 5) / 7f), clamp((a - FACE_SWING) / (FACE_SHUT - FACE_SWING)))
				: Math.max(1f - clamp(a / OFF_FACE_UP), smooth((a - 18) / 7f));
	}

	/** How far down the faceplate is over his own eyes: 0 while it is off him, however it hangs. */
	public static float visor(float t, Plan plan) {
		float a = t - plan.head();
		return !plan.has(HEAD) ? 0f : plan.up() ? clamp((a - FACE_SWING) / (FACE_SHUT - FACE_SWING)) : 1f - clamp(a / OFF_FACE_UP);
	}

	/** How far down his arm (pixels from the shoulder joint) the ring runs: from beyond the hand to high on the upper arm. */
	private static final float RING_OUT = 13.5f, RING_TOP = 4.5f;

	/** The arm ring: {how far along its way from the pit to the arm (0..1), pixels down the arm from the shoulder}; null without a chestplate. */
	public static float[] ring(float t, Plan plan) {
		// it stops high on the upper arm: any further and its bars would be in his face and chest
		if (!plan.has(CHEST)) {
			return null;
		}
		float a = t - plan.chest();
		if (plan.up()) {
			if (a <= RING_SHOULDER + 1) {
				return new float[] { smooth((a - RING_GRIP) / (RING_HAND - RING_GRIP)), RING_OUT + (RING_TOP - RING_OUT) * clamp((a - RING_HAND) / (RING_SHOULDER - RING_HAND)) };
			}
			// back off over his hand the way it came, then down
			return new float[] { 1f - smooth((a - RING_CLEAR + 0.5f) / (RING_GONE - RING_CLEAR + 0.5f)),
					RING_TOP + (RING_OUT - RING_TOP) * smooth((a - RING_SHOULDER - 1) / (RING_CLEAR - RING_SHOULDER - 1f)) };
		}
		float way = a < OFF_RING_OFF ? smooth((a - OFF_RING_GRIP) / (OFF_RING_HAND - OFF_RING_GRIP)) : 1f - smooth((a - OFF_RING_OFF) / (OFF_RING_GONE - OFF_RING_OFF));
		float d = a < OFF_RING_SHOULDER ? RING_OUT + (RING_TOP - RING_OUT) * smooth((a - OFF_RING_HAND) / (OFF_RING_SHOULDER - OFF_RING_HAND))
				: RING_TOP + (RING_OUT - RING_TOP) * clamp((a - OFF_RING_SHOULDER - 1) / (OFF_RING_OFF - OFF_RING_SHOULDER - 1));
		return new float[] { way, d };
	}

	/** Is the sleeve in the ring rather than on his arm or standing in the pit? 0 = standing at full length in the pit, 1 = drawn together inside the ring, -1 = on the arm. */
	public static float nested(float t, Plan plan) {
		float a = t - plan.chest();
		if (plan.up()) {
			return a >= RING_SHOULDER ? -1f : smooth((a - RING_GRIP + 1) / 6f);
		}
		return a < OFF_RING_SHOULDER + 1 ? -1f : 1f - smooth((a - OFF_RING_GONE + 5) / 6f);
	}

	/** The tick (from {@link Plan#chest}) the ring passes {@code d} pixels down the arm, doing its work. */
	public static float ringAt(float d, Plan plan) {
		if (d < RING_TOP) { // over the shoulder itself, right as the ring stops below it (or comes to it)
			return plan.up() ? RING_SHOULDER + (RING_TOP - d) * 0.7f : OFF_RING_SHOULDER + 1 - (RING_TOP - d) * 0.35f;
		}
		float k = (RING_OUT - d) / (RING_OUT - RING_TOP);
		return plan.up() ? RING_HAND + k * (RING_SHOULDER - RING_HAND) : OFF_RING_OFF - k * (OFF_RING_OFF - OFF_RING_SHOULDER - 1);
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
		return plan.up() ? smooth((a - RING_HAND + 13) / 10f) * (1f - smooth((a - RING_SHOULDER - 5) / 9f))
				: smooth((a - 2) / 11f) * (1f - smooth((a - OFF_RING_OFF - 4) / 9f));
	}

	/** A point {@code d} model pixels down the middle of the arm held out {@code round} from straight ahead, in the wearer's frame (blocks as drawn; y from the feet). */
	public static double[] armPoint(boolean right, double d, double round) {
		double s = right ? 1 : -1, c = Math.sin(-OUT_X);
		// the arm's middle is a pixel outside its shoulder joint
		double x = 5 + Math.cos(round) + d * c * Math.sin(round), y = 22 - d * Math.cos(OUT_X), z = Math.sin(round) - d * c * Math.cos(round);
		return new double[] { s * x * BODY / 16, y * BODY / 16, z * BODY / 16 };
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
		float down = !lows ? 0f : plan.up() ? smooth((t - plan.low() + 6) / 8f) * (1f - smooth((t - plan.low() - LEG_FIT) / 12f))
				: smooth((t - plan.low()) / 8f) * (1f - smooth((t - plan.out()) / 8f));
		float glance = !plan.has(CHEST) ? 0f : plan.up() ? smooth((t - plan.chest() - RING_HAND) / 6f) * (1f - smooth((t - plan.chest() - RING_HAND - 14) / 7f))
				: smooth((t - plan.chest() - OFF_RING_SHOULDER + 1) / 6f) * (1f - smooth((t - plan.chest() - OFF_RING_OFF + 1) / 7f));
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
