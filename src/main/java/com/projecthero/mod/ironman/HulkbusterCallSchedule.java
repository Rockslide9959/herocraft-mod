package com.projecthero.mod.ironman;

/**
 * When a part of a worn Hulkbuster I comes off and when its replacement works. v0.18.12: the repair drone does all six: it mends the
 * chest and helmet where they are and fits a new arm or leg on piece by piece ({@code ironman/hulkbuster1/RepairTime}).
 */
public final class HulkbusterCallSchedule {
	private HulkbusterCallSchedule() {
	}

	/** When a wrecked arm or leg drops in a replacement (2.5 s after the call). */
	public static final int EJECT_AT = 50;

	public static boolean arm(int piece) {
		return piece == HulkbusterParts.LARM || piece == HulkbusterParts.RARM;
	}

	public static boolean limb(int piece) {
		return arm(piece) || piece == HulkbusterParts.LLEG || piece == HulkbusterParts.RLEG;
	}

	/** Pod age a replacement of body part {@code piece} works. */
	public static int partDone(int piece) {
		return com.projecthero.mod.ironman.hulkbuster1.RepairTime.done(piece);
	}
}
