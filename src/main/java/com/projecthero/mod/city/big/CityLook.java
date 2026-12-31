package com.projecthero.mod.city.big;

import java.util.function.Supplier;

/**
 * Which version of the big City is being drawn. A City that stands already was drawn the old way; {@link CityRenewal} draws each of
 * its chunks both ways and changes only what differs. So anything about the drawing that changes later must ask {@link #since}
 * and keep the old way as it was.
 */
public final class CityLook {
	/** v0.18.11, 31 December 2026: nothing stands in front of or behind the doors any more. */
	public static final int DOORS = 1;
	/** v0.18.11, the same day: trains run in the metro, so nothing stands on the tracks and the platforms have gates, boards and ticket machines. */
	public static final int TRAINS = 2;
	/** v0.18.11 as well: no more cars made of blocks; real ones are parked there ({@link com.projecthero.mod.city.cars}). */
	public static final int CARS = 3;
	/** What new Cities look like. */
	public static final int NOW = CARS;

	private static final ThreadLocal<Integer> DRAWING = new ThreadLocal<>();

	private CityLook() {
	}

	/** The version being drawn on this thread. */
	public static int current() {
		Integer v = DRAWING.get();
		return v == null ? NOW : v;
	}

	public static boolean since(int version) {
		return current() >= version;
	}

	/** Draws something the way it was at {@code version}. */
	public static <T> T as(int version, Supplier<T> draw) {
		Integer before = DRAWING.get();
		DRAWING.set(version);
		try {
			return draw.get();
		} finally {
			if (before == null) {
				DRAWING.remove();
			} else {
				DRAWING.set(before);
			}
		}
	}
}
