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
	public static final boolean POD_CALL_ALWAYS = false;
	/** v0.17.7 (user): on the ground the pod lands and opens on the standing suit instead ({@code HulkbusterPodEntity#MODE_DELIVER}). */
	public static final boolean GROUND_POD_DELIVERY = true;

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

	/**
	 * Chest outwards, the faceplate last. v0.17.7 (user: "the hulkbuster suit building around the player should take longer, make the
	 * animation look better aswell more similar to how it looked in avengers age of ultron"): ~1.75x the first version (the pod lets
	 * go at 196 instead of 112). The torso is the cradle: the chest front swings shut on the pilot (the big clamp -- a camera nudge),
	 * the back unit locks behind; then the shoulders and gauntlets left / right, the hips and boots, a held beat with the body
	 * standing open-faced, the helmet, and the faceplate swinging down last; the eyes and reactor power on after it.
	 */
	public static final List<Part> PARTS = List.of(
			new Part("chest", T, 34, 16, 18, PLAIN, List.of(new Faces("chest", "NEWU"))),
			new Part("back", T, 44, 16, 14, PLAIN, List.of(new Faces("chest", "SD"), new Faces("backpack", "NSEWUD"))),
			new Part("right_shoulder", RA, 58, 14, 12, PLAIN, List.of(new Faces("arm_r", "NSEWUD"))),
			new Part("left_shoulder", LA, 64, 14, 12, PLAIN, List.of(new Faces("arm_l", "NSEWUD"))),
			new Part("right_gauntlet", RA, 74, 14, 12, PLAIN, List.of(new Faces("forearm_r", "NSEWUD"), new Faces("hand_r", "NSEWUD"))),
			new Part("left_gauntlet", LA, 80, 14, 12, PLAIN, List.of(new Faces("forearm_l", "NSEWUD"), new Faces("hand_l", "NSEWUD"))),
			new Part("right_hip", RL, 92, 14, 12, PLAIN, List.of(new Faces("thigh_r", "NSEWUD"))),
			new Part("left_hip", LL, 98, 14, 12, PLAIN, List.of(new Faces("thigh_l", "NSEWUD"))),
			new Part("right_boot", RL, 108, 14, 12, PLAIN, List.of(new Faces("shin_r", "NSEWUD"), new Faces("foot_r", "NSEWUD"))),
			new Part("left_boot", LL, 114, 14, 12, PLAIN, List.of(new Faces("shin_l", "NSEWUD"), new Faces("foot_l", "NSEWUD"))),
			new Part("helmet", H, 132, 16, 14, PLAIN, List.of(new Faces("head", "SEWUD"))),
			new Part("faceplate", H, 156, 12, 14, VISOR, List.of(new Faces("head", "N"))));

	/** The part whose lock is the big clamp (a camera nudge for the pilot, a heavier clank). */
	public static final int BIG_CLAMP = 0;
	/** The eyes and reactor flicker on here (just after the faceplate locks), steady {@link #POWER_FLICKER} ticks later. */
	public static final int POWER_ON = 184, POWER_FLICKER = 5;

	/** Are the lights on at pod age {@code age}: dark until {@link #POWER_ON}, a short flicker, then steady. */
	public static boolean lightsOn(float age) {
		if (age < POWER_ON) {
			return false;
		}
		int t = (int) (age - POWER_ON);
		return t >= POWER_FLICKER || t == 0 || t == 2 || t == 3;
	}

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
