package com.projecthero.mod.incursion.hold;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * v0.18.11: the notes of one hold. The same seed gives the same notes on the server and on the player's computer, so only the seed travels.
 * Every two minutes it gets harder (user): faster, then double notes, held notes, cracks over the lanes, and from there faster and thicker without end.
 */
public final class HoldChart {
	public static final int LANES = 4;
	/** One step of difficulty, and how long nothing comes at first, in milliseconds. */
	public static final int STEP = 120_000, LEAD = 3000;
	public static final int FASTER = 1, DOUBLES = 2, LONG = 3, CRACKS = 4;

	/** {@code length} 0: a tap. */
	public record Note(int index, int lane, int at, int length, int level) {
		public int end() {
			return at + length;
		}
	}

	private final Random random;
	private final List<Note> notes = new ArrayList<>();
	private final List<Integer> beats = new ArrayList<>();
	private final double[] free = new double[LANES];
	private double next = LEAD;
	/** Until when somebody has a key held down. */
	private double held;

	public HoldChart(long seed) {
		random = new Random(seed);
	}

	public static int level(int ms) {
		return Math.max(0, ms - LEAD) / STEP;
	}

	public static double beatsPerMinute(int level) {
		return Math.min(80 + 12 * level, 200);
	}

	/** All notes up to {@code ms}, in order; the list grows. */
	public List<Note> upTo(int ms) {
		while (next <= ms) {
			beat();
		}
		return notes;
	}

	/** When the heart beats. */
	public List<Integer> beats() {
		return beats;
	}

	private void beat() {
		int level = level((int) next);
		double len = 60_000 / beatsPerMinute(level);
		beats.add((int) next);
		double r = random.nextDouble(), kind = random.nextDouble(), half = random.nextDouble();
		if (level > 0 || r > 0.12 || beats.size() < 5) {
			boolean busy = next < held;
			if (level >= LONG && !busy && kind < Math.min(0.32, 0.16 + 0.03 * (level - LONG))) {
				add(next, level, (int) (len * (level > LONG ? 3 : 2)));
			} else {
				add(next, level, 0);
				if (level >= DOUBLES && (!busy || level > CRACKS) && kind > 1 - Math.min(0.5, 0.2 + 0.05 * (level - DOUBLES))) {
					add(next, level, 0);
				}
			}
		}
		double often = level == 0 ? 0 : Math.min(0.85, 0.12 + 0.09 * level);
		if (half < often) {
			add(next + len / 2, level, 0);
		}
		next += len;
	}

	private void add(double at, int level, int length) {
		int from = random.nextInt(LANES);
		for (int i = 0; i < LANES; i++) {
			int lane = (from + i) % LANES;
			if (at >= free[lane]) {
				free[lane] = at + length + (length > 0 ? 320 : 190);
				if (length > 0) {
					held = at + length;
				}
				notes.add(new Note(notes.size(), lane, (int) at, length, level));
				return;
			}
		}
	}
}
