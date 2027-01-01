package com.projecthero.mod.ironman;

/**
 * The Hulkbuster I's shared numbers: how the pilot sits inside it, and when a replacement part leaves its pod. (v0.18.11: the suit-up itself
 * is the workshop pod's, {@code ironman/hulkbuster1/WorkshopTime}; the old plate-by-plate cascade that lived here is gone.)
 */
public final class HulkbusterPlateSchedule {
	private HulkbusterPlateSchedule() {
	}

	/**
	 * v0.17.7 round 9 (user: never grow the player model): the pilot is drawn at their own size inside the suit -- placed by
	 * {@link #PILOT_LIFT} alone. (Was 1.3; kept as a constant so the build, the climb and the camera share it.)
	 */
	public static final float PILOT_SCALE = 1.0f;
	/** Where the pilot's neck stands in the Hulkbuster's collar (blocks above its feet): 38.8 model px, as its suit-up seats them. */
	public static final float SUIT_CHEST_TOP = 38.8f / 16f;
	/** The player's neck (top of the body box) above their feet at scale 1 (blocks): 1.501 model units x the player renderer's 0.9375. */
	public static final float PILOT_NECK = 1.501f * 0.9375f;
	/**
	 * v0.17.7 round 9 (user: "match up the top of the torso with the top of the hulkbuster torso so that the players head is coming out
	 * of the top of the torso"): how high (blocks) the pilot is held up inside the suit during the build -- so the scaled pilot's neck
	 * sits on the top of the suit's torso ({@link #SUIT_CHEST_TOP}, a hair above so the head's underside never fights the chest's cap).
	 * v0.18.12, the classic body: feet 1.02, hips 1.73, neck 2.43, eyes 2.65, head top 2.90 (inside the dome, 2.28-3.09).
	 */
	public static final float PILOT_LIFT = SUIT_CHEST_TOP + 0.005f - PILOT_NECK * PILOT_SCALE;
	// ======================================================================== v0.17.7 (user-approved moveset): one part replaced

	/** v0.17.7 (user: "make the veronica pod stay there for 5 seconds before sending out the replacement part"): the wait after it lands. */
	public static final int PART_WAIT_TICKS = 60; // v0.17.7 (user): the new piece leaves 5 s after the call (the pod lands at 2 s)
	/** Pod age the part's first plate leaves: its arrival (40), the 5 s wait, a beat. */
	public static final int PART_LAUNCH = 40 + PART_WAIT_TICKS;

	/** Pod age at which a replacement of {@code part} has docked (its last plate locked and settled). */
	public static int partDone(int part) {
		return HulkbusterCallSchedule.partDone(part); // v0.17.7 (user): replacement parts build on Micro-Repeaters style too
	}
}
