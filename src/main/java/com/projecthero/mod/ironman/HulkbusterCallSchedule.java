package com.projecthero.mod.ironman;

/**
 * When a part of a worn Hulkbuster I comes off and when its replacement works. v0.18.12: arms, legs, chest and helmet are all swapped by the
 * workshop pod's claws on one clock ({@code ironman/hulkbuster1/RepairTime}); the limbs that flew over in one piece are gone.
 */
public final class HulkbusterCallSchedule {
	private HulkbusterCallSchedule() {
	}

	/** When the wrecked part comes off in a replacement (2.5 s after the call). */
	public static final int EJECT_AT = 50;

	public static boolean arm(int piece) {
		return piece == HulkbusterParts.LARM || piece == HulkbusterParts.RARM;
	}

	public static boolean limb(int piece) {
		return arm(piece) || piece == HulkbusterParts.LLEG || piece == HulkbusterParts.RLEG;
	}

	/** Pod age a replacement of body part {@code piece} works. */
	public static int partDone(int piece) {
		return com.projecthero.mod.ironman.hulkbuster1.RepairTime.done();
	}
}
