package com.projecthero.mod.ironman.suit.flight;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 suit flight: how big the thing that flies is, and where in a cell it fits ({@code anchors}: its centre, from the cell's
 * corner, tried in order). {@code tall}: it needs the cell above as well.
 */
record FlightSize(double hw, double hh, double[][] anchors, boolean tall) {
	/** One of the twelve parts, as big as the biggest (the chest plate). */
	static final FlightSize PART = new FlightSize(WorldSnapshot.HALF_W, WorldSnapshot.HALF_H, new double[][] { { 0.5, 0.5, 0.5 }, { 0.5, 0.75, 0.5 },
			{ 0.5, 0.25, 0.5 }, { 0.27, 0.5, 0.5 }, { 0.73, 0.5, 0.5 }, { 0.5, 0.5, 0.27 }, { 0.5, 0.5, 0.73 }, { 0.27, 0.5, 0.27 }, { 0.73, 0.5, 0.27 },
			{ 0.27, 0.5, 0.73 }, { 0.73, 0.5, 0.73 }, { 0.27, 0.75, 0.5 }, { 0.73, 0.75, 0.5 }, { 0.5, 0.75, 0.27 }, { 0.5, 0.75, 0.73 } }, false);
	/** Half the height searched for a whole suit (a hair under the sentry's own 1.9), and how far over the cell's floor its feet are: over a carpet. */
	private static final double TALL = 0.93, FEET = 0.0675;
	/** A whole suit, upright: two cells high, beside an open door if need be. */
	static final FlightSize SUIT = new FlightSize(0.301, TALL, new double[][] { { 0.5, TALL + FEET, 0.5 }, { 0.31, TALL + FEET, 0.5 },
			{ 0.69, TALL + FEET, 0.5 }, { 0.5, TALL + FEET, 0.31 }, { 0.5, TALL + FEET, 0.69 } }, true);

	/** The centre of a body whose feet are at {@code feet}, and back. */
	Vec3 centre(Vec3 feet) {
		return feet.add(0, hh + (tall ? FEET : 0.02), 0);
	}

	Vec3 feet(Vec3 centre) {
		return centre.subtract(0, hh + (tall ? FEET : 0.02), 0);
	}
}
