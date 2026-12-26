package com.projecthero.mod.city.big;

/**
 * One straight street, in plan coordinates (blocks from the City's centre). It runs along x or z from {@code a0} to
 * {@code a1} (inclusive) with its middle at {@code c}.
 */
public record Road(Kind kind, boolean alongX, int c, int a0, int a1) {
	/** The order is saved in worlds: only add at the end. */
	public enum Kind {
		/** 7 lanes of asphalt, kerbs and 3-wide pavements. */
		AVENUE(7, 3),
		/** 5 of road and 2-wide pavements. */
		STREET(4, 2),
		/** A 3-wide passage between back yards. */
		ALLEY(1, 1),
		/** The 5-wide footpath around every district. */
		WALK(2, 2),
		/** An avenue that has left the city: a dirt road between the fields. */
		COUNTRY(3, 1);

		/** Blocks on either side of the middle. */
		public final int half;
		/** Width of the pavement on each side. */
		public final int pavement;

		Kind(int half, int pavement) {
			this.half = half;
			this.pavement = pavement;
		}
	}

	public boolean contains(int u, int v) {
		int along = alongX ? u : v;
		int across = Math.abs((alongX ? v : u) - c);
		return along >= a0 && along <= a1 && across <= kind.half;
	}

	public int minU() {
		return alongX ? a0 : c - kind.half;
	}

	public int maxU() {
		return alongX ? a1 : c + kind.half;
	}

	public int minV() {
		return alongX ? c - kind.half : a0;
	}

	public int maxV() {
		return alongX ? c + kind.half : a1;
	}
}
