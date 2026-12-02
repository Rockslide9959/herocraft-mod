package com.projecthero.mod.ironman;

import java.util.List;

import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;

/**
 * v0.17.7 (user: "make each face of the armour come and build itself onto the armour 1 by one similar to how it looks in the
 * avengers age of ultron movie"; "I dont want the black underarmour thing ... make it look good with the player"): the
 * timetable of the Veronica mid-air build, plate by plate. Pure data (shared, so the gametests can check it); the client
 * draws it ({@code client/ironman/HulkbusterBuildClient}) from the pod's age, so every viewer sees the same frames.
 *
 * <p>A plate is one face (north = front, south = back, east / west = the sides, up / down = the caps) of one bone of
 * {@code geo/ironman/hulkbuster_body.geo.json}, both its base cube and its raised plate cube flying together as one thick
 * plate. A {@link Group} is a set of faces of one bone that leave the pod on the same tick (a front / back clamshell, a
 * pair of side panels). Order, from the film: the torso shell round the pilot (back, sides, the front clamshell closing),
 * the back unit, the legs top to bottom, the arms shoulder to gauntlet (left / right alternating), then -- once the body
 * stands -- the helmet (back, sides, crown, the faceplate swinging down last), and the eyes / reactor powering on.
 *
 * <p>Server timing is untouched: the plates fit between {@link HulkbusterPodEntity#BUILD_ARRIVE} and
 * {@link HulkbusterPodEntity#BUILD_DONE}.
 */
public final class HulkbusterPlateSchedule {
	private HulkbusterPlateSchedule() {
	}

	/** Flies straight in; a clamshell half swinging shut on its side edge; the faceplate swinging down on its top edge. */
	public static final int PLAIN = 0, CLAMSHELL = 1, VISOR = 2;

	/**
	 * @param bone   the geo bone
	 * @param faces  its faces in this group: N S E W U D
	 * @param part   the {@link HulkbusterParts} part (fx fallback position, first-person hiding)
	 * @param launch pod age (ticks) it leaves the pod
	 * @param flight ticks in the air
	 * @param kind   {@link #PLAIN} / {@link #CLAMSHELL} / {@link #VISOR}
	 */
	public record Group(String bone, String faces, int part, int launch, int flight, int kind) {
		/** The tick it clamps on. */
		public int lock() {
			return launch + flight;
		}
	}

	private static final int H = HulkbusterParts.HEAD, T = HulkbusterParts.TORSO, LA = HulkbusterParts.LARM, RA = HulkbusterParts.RARM,
			LL = HulkbusterParts.LLEG, RL = HulkbusterParts.RLEG;

	public static final List<Group> GROUPS = List.of(
			// the torso shell closes round the pilot first
			new Group("chest", "SD", T, 30, 10, PLAIN),
			new Group("chest", "W", T, 33, 10, PLAIN),
			new Group("chest", "E", T, 34, 10, PLAIN),
			new Group("chest", "NU", T, 37, 12, CLAMSHELL),
			new Group("backpack", "NS", T, 44, 10, PLAIN),
			// the legs, top to bottom, left / right alternating
			new Group("thigh_l", "NS", LL, 40, 10, CLAMSHELL),
			new Group("thigh_r", "NS", RL, 42, 10, CLAMSHELL),
			new Group("thigh_l", "EWUD", LL, 44, 10, PLAIN),
			new Group("thigh_r", "EWUD", RL, 46, 10, PLAIN),
			new Group("shin_l", "NSUD", LL, 47, 10, CLAMSHELL),
			new Group("shin_r", "NSUD", RL, 49, 10, CLAMSHELL),
			new Group("shin_l", "EW", LL, 50, 10, PLAIN),
			new Group("shin_r", "EW", RL, 52, 10, PLAIN),
			new Group("foot_l", "NSUD", LL, 53, 10, CLAMSHELL),
			new Group("foot_r", "NSUD", RL, 55, 10, CLAMSHELL),
			new Group("foot_l", "EW", LL, 56, 10, PLAIN),
			new Group("foot_r", "EW", RL, 58, 10, PLAIN),
			// the arms, shoulder shell to gauntlet
			new Group("arm_l", "NSUD", LA, 57, 10, CLAMSHELL),
			new Group("arm_r", "NSUD", RA, 59, 10, CLAMSHELL),
			new Group("arm_l", "EW", LA, 61, 10, PLAIN),
			new Group("arm_r", "EW", RA, 63, 10, PLAIN),
			new Group("forearm_l", "NSUD", LA, 64, 10, CLAMSHELL),
			new Group("forearm_r", "NSUD", RA, 66, 10, CLAMSHELL),
			new Group("forearm_l", "EW", LA, 67, 10, PLAIN),
			new Group("forearm_r", "EW", RA, 69, 10, PLAIN),
			new Group("hand_l", "NSUD", LA, 71, 10, CLAMSHELL),
			new Group("hand_r", "NSUD", RA, 73, 10, CLAMSHELL),
			new Group("hand_l", "EW", LA, 74, 10, PLAIN),
			new Group("hand_r", "EW", RA, 76, 10, PLAIN),
			// the body stands; the helmet comes last, the faceplate swinging down onto it
			new Group("head", "SD", H, 82, 10, PLAIN),
			new Group("head", "EW", H, 85, 10, PLAIN),
			new Group("head", "U", H, 88, 10, PLAIN),
			new Group("head", "N", H, 91, 12, VISOR));

	/** The eyes and reactor flicker on here, steady {@link #POWER_FLICKER} ticks later. */
	public static final int POWER_ON = 104, POWER_FLICKER = 5;

	/** The group of {@code bone}'s face {@code face} (N S E W U D), or -1. */
	public static int groupOf(String bone, char face) {
		for (int g = 0; g < GROUPS.size(); g++) {
			Group gr = GROUPS.get(g);
			if (gr.bone().equals(bone) && gr.faces().indexOf(face) >= 0) {
				return g;
			}
		}
		return -1;
	}

	/** The last lock of the cascade. */
	public static int lastLock() {
		int m = 0;
		for (Group g : GROUPS) {
			m = Math.max(m, g.lock());
		}
		return m;
	}

	/** Are the lights on at pod age {@code age}: dark until {@link #POWER_ON}, a short flicker, then steady. */
	public static boolean lightsOn(float age) {
		if (age < POWER_ON) {
			return false;
		}
		int t = (int) (age - POWER_ON);
		return t >= POWER_FLICKER || t == 0 || t == 2 || t == 3;
	}

	/**
	 * v0.17.7 round 9 (user: never grow the player model): the pilot is drawn at their own size inside the suit -- placed by
	 * {@link #PILOT_LIFT} alone. (Was 1.3; kept as a constant so the build, the climb and the camera share it.)
	 */
	public static final float PILOT_SCALE = 1.0f;
	/** Top of the Hulkbuster's torso (blocks above its feet): the chest bone's outer shell tops out at 36.6 model px. */
	public static final float SUIT_CHEST_TOP = 36.6f / 16f;
	/** The player's neck (top of the body box) above their feet at scale 1 (blocks): 1.501 model units x the player renderer's 0.9375. */
	public static final float PILOT_NECK = 1.501f * 0.9375f;
	/**
	 * v0.17.7 round 9 (user: "match up the top of the torso with the top of the hulkbuster torso so that the players head is coming out
	 * of the top of the torso"): how high (blocks) the pilot is held up inside the suit during the build -- so the scaled pilot's neck
	 * sits on the top of the suit's torso ({@link #SUIT_CHEST_TOP}, a hair above so the head's underside never fights the chest's cap).
	 * 0.885: feet 0.89, hips 1.59 (the suit's chest 1.09-2.29), neck 2.293, head top 2.76 (inside the 2.22-3.03 helmet), eyes 2.51.
	 */
	public static final float PILOT_LIFT = SUIT_CHEST_TOP + 0.005f - PILOT_NECK * PILOT_SCALE;
	/** When the pod lifts the pilot into place (ticks): from {@link #LIFT_START}, over {@link #LIFT_TICKS}. */
	public static final float LIFT_START = 8f, LIFT_TICKS = 18f;

	// ======================================================================== v0.17.7 (user-approved moveset): one part replaced

	/**
	 * A replacement part ({@code HulkbusterPodEntity#MODE_PART}) builds on with the same plates as the full build, only that
	 * part's groups, shifted so its first plate leaves the pod at {@link #PART_LAUNCH} (pod age).
	 */
	/** v0.17.7 (user: "make the veronica pod stay there for 5 seconds before sending out the replacement part"): the wait after it lands. */
	public static final int PART_WAIT_TICKS = 60; // v0.17.7 (user): the new piece leaves 5 s after the call (the pod lands at 2 s)
	/** Pod age the part's first plate leaves: its arrival (40), the 5 s wait, a beat. */
	public static final int PART_LAUNCH = 40 + PART_WAIT_TICKS;

	/** The first launch of {@code part}'s groups in the full build. */
	public static int firstLaunch(int part) {
		int m = Integer.MAX_VALUE;
		for (Group g : GROUPS) {
			if (g.part() == part) {
				m = Math.min(m, g.launch());
			}
		}
		return m == Integer.MAX_VALUE ? 0 : m;
	}

	/** The last lock of {@code part}'s groups in the full build. */
	public static int lastLock(int part) {
		int m = 0;
		for (Group g : GROUPS) {
			if (g.part() == part) {
				m = Math.max(m, g.lock());
			}
		}
		return m;
	}

	/** What to add to a full-build group time to get its time in a part replacement of {@code part}. */
	public static int partOffset(int part) {
		return PART_LAUNCH - firstLaunch(part);
	}

	/** Pod age at which a replacement of {@code part} has docked (its last plate locked and settled). */
	public static int partDone(int part) {
		return HulkbusterCallSchedule.partDone(part); // v0.17.7 (user): replacement parts build on Micro-Repeaters style too
	}
}
