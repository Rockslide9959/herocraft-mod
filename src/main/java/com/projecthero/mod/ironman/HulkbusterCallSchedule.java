package com.projecthero.mod.ironman;

import java.util.List;

/**
 * v0.17.7: how the Hulkbuster I comes apart into 12 pieces, and the timetable of a pod replacing one part of a worn suit with them (a part
 * is a set of faces -- N front, S back, E / W sides, U / D caps -- of bones of {@code geo/ironman/hulkbuster_body.geo.json}; every face of
 * every cube belongs to exactly one). Pure data (shared, so the gametests can check it); the client draws it
 * ({@code client/ironman/HulkbusterBuildClient}) from the pod's age. v0.18.11: the whole suit-up is no longer built from these, see
 * {@code ironman/hulkbuster1/WorkshopTime}.
 */
public final class HulkbusterCallSchedule {
	private HulkbusterCallSchedule() {
	}

	/** Flies in compacted, then unfolds; the faceplate swings down on its top edge as it unfolds. */
	public static final int PLAIN = 0, VISOR = 1;
	/** How small a part is while it flies (it unfolds to full size on the body). */
	public static final float COMPACT = 0.35f;
	/** v0.17.7 (user: "make the hulkbuster suitup ... the same to how the micro repeater suitup works"): the Micro-Repeaters pace --
	 * flight 14, 5 ticks between arrivals, 3 ticks of latch jolt, then 15 of unfolding (the {@code unfold} field holds latch + unfold). */
	public static final int FLIGHT = 14, GAP = 5, LATCH = 3, UNFOLD = 15, BUILD = LATCH + UNFOLD;
	/** The first piece's place in the order (only the order counts, see {@link #partLaunch}); the faceplate waits for the helmet shell + {@link #FACEPLATE_AFTER}. */
	public static final int FIRST_LAUNCH = 34, FACEPLATE_AFTER = 2;

	/** One face set of one bone. */
	public record Faces(String bone, String faces) {
	}

	/**
	 * @param name   lang / debug name
	 * @param part   the {@link HulkbusterParts} part (first person hiding, fx fallback)
	 * @param launch pod age (ticks) it leaves the pod
	 * @param flight ticks in the air
	 * @param unfold ticks it takes to unfold on the body
	 */
	public record Part(String name, int part, int launch, int flight, int unfold, int kind, List<Faces> faces) {
		/** The tick it is fully on. */
		public int lock() {
			return launch + flight + unfold;
		}

		/** When it reaches the body. */
		public int land() {
			return launch + flight;
		}
	}

	private static final int H = HulkbusterParts.HEAD, T = HulkbusterParts.TORSO, LA = HulkbusterParts.LARM, RA = HulkbusterParts.RARM,
			LL = HulkbusterParts.LLEG, RL = HulkbusterParts.RLEG;

	/**
	 * Chest outwards, the faceplate last -- 12 compact pieces out of the pod at the Micro-Repeaters pace (v0.17.7 user: "the same to how
	 * the micro repeater suitup works ... just make the parts fly out from the hulkbuster pod"): one leaves every {@link #GAP} ticks,
	 * flies {@link #FLIGHT}, latches ({@link #LATCH}) and unfolds ({@link #UNFOLD}); the faceplate leaves so it lands just after the
	 * helmet shell is done.
	 */
	public static final List<Part> PARTS = List.of(
			new Part("chest", T, FIRST_LAUNCH + 0 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("chest", "NEWU"), new Faces("chest_front", "NSEWUD"), new Faces("waist", "NEWU"),
					new Faces("waist_front", "NSEWUD"))),
			new Part("back", T, FIRST_LAUNCH + 1 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("chest", "SD"), new Faces("backpack", "NSEWUD"), new Faces("waist", "SD"),
					new Faces("hips", "NSEWUD"))),
			new Part("right_shoulder", RA, FIRST_LAUNCH + 2 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("pod_r", "NSEWUD"), new Faces("arm_r", "NSEWUD"))),
			new Part("left_shoulder", LA, FIRST_LAUNCH + 3 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("pod_l", "NSEWUD"), new Faces("arm_l", "NSEWUD"))),
			new Part("right_gauntlet", RA, FIRST_LAUNCH + 4 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("forearm_r", "NSEWUD"), new Faces("hand_r", "NSEWUD"))),
			new Part("left_gauntlet", LA, FIRST_LAUNCH + 5 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("forearm_l", "NSEWUD"), new Faces("hand_l", "NSEWUD"))),
			new Part("right_hip", RL, FIRST_LAUNCH + 6 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("thigh_r", "NSEWUD"))),
			new Part("left_hip", LL, FIRST_LAUNCH + 7 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("thigh_l", "NSEWUD"))),
			new Part("right_boot", RL, FIRST_LAUNCH + 8 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("shin_r", "NSEWUD"), new Faces("foot_r", "NSEWUD"))),
			new Part("left_boot", LL, FIRST_LAUNCH + 9 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("shin_l", "NSEWUD"), new Faces("foot_l", "NSEWUD"))),
			new Part("helmet", H, FIRST_LAUNCH + 10 * GAP, FLIGHT, BUILD, PLAIN, List.of(new Faces("head", "SEWUD"))),
			new Part("faceplate", H, FIRST_LAUNCH + 10 * GAP + BUILD + FACEPLATE_AFTER, FLIGHT, BUILD, VISOR, List.of(new Faces("head", "N"))));

	/** The part whose lock is the big clamp (a camera nudge for the pilot, a heavier clank). */
	public static final int BIG_CLAMP = 0;
	/**
	 * v0.17.7 (user): a Veronica pod replaces ONE piece = one body part (head, torso, an arm, a leg). Its call pieces leave the pod
	 * from {@code PART_LAUNCH} (5 s after the call), {@link #GAP} apart in call order, the faceplate once the helmet has built.
	 * {@code k} = a call piece ({@link #PARTS}), {@code piece} = the body part; -1 = not part of this replacement.
	 */
	public static int partLaunch(int k, int piece) {
		if (k < 0 || k >= PARTS.size() || PARTS.get(k).part() != piece) {
			return -1;
		}
		int n = 0; // call pieces of this part before k
		for (int i = 0; i < k; i++) {
			if (PARTS.get(i).part() == piece) {
				n++;
			}
		}
		int off = PARTS.get(k).kind() == VISOR ? Math.max(0, n - 1) * GAP + BUILD + FACEPLATE_AFTER : n * GAP; // the faceplate once the helmet is on
		return HulkbusterPlateSchedule.PART_LAUNCH + off;
	}

	/** Pod age a replacement of body part {@code piece} has docked (every call piece of it unfolded and settled). */
	public static int partDone(int piece) {
		if (com.projecthero.mod.ironman.hulkbuster1.RepairTime.repairs(piece)) {
			return com.projecthero.mod.ironman.hulkbuster1.RepairTime.done(); // v0.18.11: repaired where it is
		}
		int last = HulkbusterPlateSchedule.PART_LAUNCH;
		for (int k = 0; k < PARTS.size(); k++) {
			last = Math.max(last, partLaunch(k, piece));
		}
		return last + FLIGHT + BUILD + 6;
	}

	// ---------------- v0.18.11: a replacement arm / leg docks in one piece (approved from the film sheet, 6:56-7:12) ----------------

	/** Ticks after it left the pod: in the air, twisting up to the socket, home with a clank. The dock still ends at {@link #partDone}. */
	public static final int LIMB_FLIGHT = 16, LIMB_TWIST = 24, LIMB_LOCK = 28;
	/** The fist: raised and clenched, open again, back down. A leg: lifted, and stamped down. */
	public static final int FIST_SHUT = 33, FIST_OPEN = 37, FIST_END = 43, STAMP_LIFT = 34, STAMP = 38;
	/** How far off the socket it stops to line up (blocks) and how far round it still has to turn (degrees). */
	public static final float LIMB_AWAY = 0.85f, LIMB_TURN = 130f;

	public static boolean limb(int piece) {
		return piece == LA || piece == RA || piece == LL || piece == RL;
	}

	public static boolean arm(int piece) {
		return piece == LA || piece == RA;
	}

	private static float ease(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	/** Blocks out from its socket once lined up: closes in while it twists, then rams home. */
	public static float limbAway(float t) {
		if (t >= LIMB_LOCK) {
			return 0f;
		}
		if (t < LIMB_TWIST) {
			return LIMB_AWAY - 0.45f * ease((t - LIMB_FLIGHT) / (LIMB_TWIST - LIMB_FLIGHT));
		}
		float k = (t - LIMB_TWIST) / (LIMB_LOCK - LIMB_TWIST);
		return (LIMB_AWAY - 0.45f) * (1f - k * k);
	}

	/** Degrees left to twist about its own length. */
	public static float limbTurn(float t) {
		return LIMB_TURN * (1f - ease((t - LIMB_FLIGHT + 2) / (LIMB_TWIST - LIMB_FLIGHT + 2)));
	}

	/** 0 open .. 1 clenched. */
	public static float fist(float t) {
		return ease((t - LIMB_LOCK - 2) / (FIST_SHUT - LIMB_LOCK - 2)) * (1f - ease((t - FIST_OPEN) / 4f));
	}

	/** 0 hanging .. 1 forearm up in front of him. */
	public static float forearmUp(float t) {
		return ease((t - LIMB_LOCK) / 5f) * (1f - ease((t - FIST_OPEN - 1) / (FIST_END - FIST_OPEN - 1f)));
	}

	/** 0 planted .. 1 lifted, coming down fast. */
	public static float legUp(float t) {
		float k = Math.max(0f, Math.min(1f, (t - STAMP_LIFT) / (STAMP - STAMP_LIFT)));
		return ease((t - LIMB_LOCK) / (STAMP_LIFT - LIMB_LOCK)) * (1f - k * k);
	}

	/** When piece {@code k}'s old self is ejected in a replacement (2.5 s after the call). */
	public static final int EJECT_AT = 50;

	/** The part of {@code bone}'s face {@code face} (N S E W U D), or -1. */
	public static int partOf(String bone, char face) {
		for (int i = 0; i < PARTS.size(); i++) {
			for (Faces f : PARTS.get(i).faces()) {
				if (f.bone().equals(bone) && f.faces().indexOf(face) >= 0) {
					return i;
				}
			}
		}
		return -1;
	}

}
