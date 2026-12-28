package com.projecthero.mod.incursion.hold;

import java.util.BitSet;
import java.util.List;

import com.projecthero.mod.incursion.hold.HoldChart.Note;

/**
 * v0.18.11: one player holding up the other Earth, as the server counts it. The timing is judged on the player's own computer
 * ({@code client.incursion.HoldClient}), so a slow connection costs nothing; here every note counts once, not before it can have come and not
 * for ever after it.
 */
public final class Hold {
	public static final int MISS = 0, GOOD = 1, PERFECT = 2, KEPT = 3, DROPPED = 4, STRAY = 5;
	public static final float FULL = 100;
	/** How much sooner than we think a note may be answered, and how long we wait for an answer, in milliseconds. */
	static final int AHEAD = 1500, WAIT = 8000;
	/** One hit by somebody or something. */
	static final float HURT = 8;

	public final long seed;
	private final HoldChart chart;
	private final BitSet answered = new BitSet(), carried = new BitSet(), ended = new BitSet();
	private int oldest;
	private float strength = FULL;
	private int hits, misses;

	public Hold(long seed) {
		this.seed = seed;
		chart = new HoldChart(seed);
	}

	public float strength() {
		return strength;
	}

	public int hits() {
		return hits;
	}

	public int misses() {
		return misses;
	}

	public static float gain(int level) {
		return 2.2f / (1 + 0.35f * level);
	}

	/** What the weight alone costs in a second. In the end it is more than anybody can win back. */
	public static float weight(int level) {
		return 0.25f * (float) Math.pow(level, 1.6);
	}

	/** One answer of the player's computer after {@code now} milliseconds. False: it can't be right and doesn't count. */
	public boolean answer(int index, int result, int now) {
		if (result == STRAY) {
			change(-1.5f);
			return true;
		}
		List<Note> all = chart.upTo(now + AHEAD);
		if (index < 0 || index >= all.size() || result < MISS || result > STRAY) {
			return false;
		}
		Note n = all.get(index);
		if (n.at() > now + AHEAD) {
			return false;
		}
		if (result == KEPT || result == DROPPED) {
			if (n.length() == 0 || !carried.get(index) || ended.get(index) || result == KEPT && n.end() > now + AHEAD) {
				return false;
			}
			ended.set(index);
			if (result == KEPT) {
				hit(gain(n.level()) * 1.5f);
			} else {
				miss(n.level());
			}
			return true;
		}
		if (answered.get(index)) {
			return false;
		}
		answered.set(index);
		if (result == MISS) {
			miss(n.level());
		} else {
			carried.set(index, n.length() > 0);
			hit(gain(n.level()) * (result == PERFECT ? 1 : 0.7f));
		}
		return true;
	}

	/** One tick. {@code now}: the milliseconds we are sure have passed for the player too. */
	public void tick(int now) {
		change(-weight(HoldChart.level(now)) / 20);
		List<Note> all = chart.upTo(now);
		while (oldest < all.size()) { // no answer at all: missed
			Note n = all.get(oldest);
			if (n.end() + WAIT > now) {
				break;
			}
			if (!answered.get(oldest)) {
				answered.set(oldest);
				miss(n.level());
			} else if (carried.get(oldest) && !ended.get(oldest)) {
				ended.set(oldest);
				miss(n.level());
			}
			oldest++;
		}
	}

	/** Somebody hit them: it costs something, but never the hold itself. */
	public void hurt() {
		strength = Math.max(Math.min(strength, 5), strength - HURT);
	}

	private void hit(float much) {
		hits++;
		change(much);
	}

	private void miss(int level) {
		misses++;
		change(-7 - level * 0.5f);
	}

	private void change(float by) {
		strength = Math.max(0, Math.min(FULL, strength + by));
	}
}
