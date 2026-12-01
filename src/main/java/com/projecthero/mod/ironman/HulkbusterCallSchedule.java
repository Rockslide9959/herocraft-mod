package com.projecthero.mod.ironman;

import java.util.List;

/**
 * v0.17.7 (user: "make the hulkbusters suit calling work similar to the micro-repeater calling animation, the suit splits into 12
 * parts, the suit parts get called from the chest outwards and end with the faceplate"): the timetable of the Veronica call. The pod
 * ({@code HulkbusterPodEntity} MODE_BUILD, the same server timing: it arrives at {@code BUILD_ARRIVE}, the suit goes on at
 * {@code BUILD_DONE}) opens and the Hulkbuster comes out of it as 12 compacted parts, each flying to its place on the pilot and
 * unfolding there -- chest, back, the shoulders, the gauntlets, the hips, the boots, the helmet and last the faceplate swinging
 * shut. Pure data (shared, so the gametests can check it); the client draws it ({@code client/ironman/HulkbusterBuildClient})
 * from the pod's age, so every viewer sees the same frames.
 *
 * <p>A part is a set of faces (N front, S back, E / W sides, U / D caps) of bones of {@code geo/ironman/hulkbuster_body.geo.json};
 * every face of every cube belongs to exactly one part. The Veronica plate-by-plate build ({@link HulkbusterPlateSchedule}) is
 * still what a single replacement part uses.
 */
public final class HulkbusterCallSchedule {
	private HulkbusterCallSchedule() {
	}

	/** v0.17.7 (user): the Uplink's call is always the pod (on the ground too); the drop crate is no longer the call. */
	public static final boolean POD_CALL_ALWAYS = true;

	/** Flies in compacted, then unfolds; the faceplate swings down on its top edge as it unfolds. */
	public static final int PLAIN = 0, VISOR = 1;
	/** How small a part is while it flies (it unfolds to full size on the body). */
	public static final float COMPACT = 0.35f;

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

	/** Chest outwards, the faceplate last. */
	public static final List<Part> PARTS = List.of(
			new Part("chest", T, 30, 12, 10, PLAIN, List.of(new Faces("chest", "NEWU"))),
			new Part("back", T, 36, 12, 10, PLAIN, List.of(new Faces("chest", "SD"), new Faces("backpack", "NSEWUD"))),
			new Part("right_shoulder", RA, 42, 12, 9, PLAIN, List.of(new Faces("arm_r", "NSEWUD"))),
			new Part("left_shoulder", LA, 45, 12, 9, PLAIN, List.of(new Faces("arm_l", "NSEWUD"))),
			new Part("right_gauntlet", RA, 50, 12, 9, PLAIN, List.of(new Faces("forearm_r", "NSEWUD"), new Faces("hand_r", "NSEWUD"))),
			new Part("left_gauntlet", LA, 53, 12, 9, PLAIN, List.of(new Faces("forearm_l", "NSEWUD"), new Faces("hand_l", "NSEWUD"))),
			new Part("right_hip", RL, 58, 12, 9, PLAIN, List.of(new Faces("thigh_r", "NSEWUD"))),
			new Part("left_hip", LL, 61, 12, 9, PLAIN, List.of(new Faces("thigh_l", "NSEWUD"))),
			new Part("right_boot", RL, 66, 12, 9, PLAIN, List.of(new Faces("shin_r", "NSEWUD"), new Faces("foot_r", "NSEWUD"))),
			new Part("left_boot", LL, 69, 12, 9, PLAIN, List.of(new Faces("shin_l", "NSEWUD"), new Faces("foot_l", "NSEWUD"))),
			new Part("helmet", H, 77, 12, 10, PLAIN, List.of(new Faces("head", "SEWUD"))),
			new Part("faceplate", H, 88, 9, 7, VISOR, List.of(new Faces("head", "N"))));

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

	/** The last lock of the call (the faceplate). */
	public static int lastLock() {
		int m = 0;
		for (Part p : PARTS) {
			m = Math.max(m, p.lock());
		}
		return m;
	}
}
