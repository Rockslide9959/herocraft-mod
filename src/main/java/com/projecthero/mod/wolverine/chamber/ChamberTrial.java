package com.projecthero.mod.wolverine.chamber;

import java.util.Random;

/**
 * v0.18.2: the Adamantium Chamber's minigame, as plain arithmetic. Heartbeats cross a line; press the key shown on each as it does. The
 * Healing Factor drains the whole time: slowly while the last beat was hit, fast otherwise, and every miss takes a chunk. Three stages of
 * ten seconds (hands, body, skull), each faster than the last; whatever is left at the end, he lives.
 *
 * <p>The player's screen and the server run the same class with the same seed and the same presses, in whole milliseconds and thousandths of
 * a Healing Factor point, so both always reach the same result however the steps fall; the server's copy is the one that counts.
 */
public final class ChamberTrial {
	public static final int LANES = 4;
	public static final int STAGES = 3;
	public static final int STAGE_MS = 10_000;
	public static final int END_MS = STAGES * STAGE_MS;
	/** Before the start (and before picking a run up again): the lid shuts, the needles go in, nothing drains. */
	public static final int LEAD_MS = 3_000;
	/** Time between beats, and how far off a press may be, per stage. */
	private static final int[] GAP = {1_200, 900, 650};
	private static final int[] WINDOW = {230, 200, 175};
	/** Thousandths of a point a millisecond = points a second. */
	private static final int DRAIN = 10;
	private static final int DRAIN_STEADY = 3;
	private static final int MISS_COST = 12_000;
	/** The least Healing Factor a perfect run needs. */
	public static final int PERFECT_COST = END_MS * DRAIN_STEADY / 1000;

	public enum Result {
		NONE, HIT, MISS
	}

	public final int[] beatMs;
	public final int[] beatLane;
	/** How each beat went (NONE = still to come). */
	public final Result[] results;
	private int index;
	private int clock;
	private final int from;
	private long pool;
	private boolean steady = true;
	private int hits;
	private int misses;
	private int lastResultMs = Integer.MIN_VALUE / 2;

	/** {@code fromMs} = 0 for a new run, else where a run left off. The clock starts {@link #LEAD_MS} before it. */
	public ChamberTrial(long seed, float pool, int fromMs) {
		Random random = new Random(seed);
		int n = 0;
		int[] at = new int[64];
		int[] lane = new int[64];
		for (int t = 1_000; t + WINDOW[stage(t)] < END_MS; t += GAP[stage(t)]) {
			at[n] = t;
			lane[n] = random.nextInt(LANES);
			if (n > 1 && lane[n] == lane[n - 1] && lane[n] == lane[n - 2]) {
				lane[n] = (lane[n] + 1 + random.nextInt(LANES - 1)) % LANES;
			}
			n++;
		}
		beatMs = java.util.Arrays.copyOf(at, n);
		beatLane = java.util.Arrays.copyOf(lane, n);
		results = new Result[n];
		java.util.Arrays.fill(results, Result.NONE);
		from = fromMs;
		clock = fromMs - LEAD_MS;
		this.pool = Math.round(pool * 1000.0);
		while (index < n && beatMs[index] + WINDOW[stage(beatMs[index])] < fromMs) {
			results[index++] = Result.HIT;
		}
	}

	public static int stage(int ms) {
		return Math.max(0, Math.min(STAGES - 1, ms / STAGE_MS));
	}

	public int clock() {
		return clock;
	}

	/** Beats already decided. */
	public int index() {
		return index;
	}

	public float pool() {
		return pool / 1000.0f;
	}

	public boolean dead() {
		return pool <= 0;
	}

	public boolean won() {
		return !dead() && clock >= END_MS;
	}

	public boolean over() {
		return dead() || won();
	}

	public boolean steady() {
		return steady;
	}

	public int hits() {
		return hits;
	}

	public int misses() {
		return misses;
	}

	/** When the last beat was decided (for the screen's flash). */
	public int lastResultMs() {
		return lastResultMs;
	}

	public Result lastResult() {
		return index == 0 ? Result.NONE : results[index - 1];
	}

	/** Run on to {@code ms}. Going back does nothing. */
	public void advance(int ms) {
		while (clock < ms && !over()) {
			int expiry = index < beatMs.length ? beatMs[index] + WINDOW[stage(beatMs[index])] + 1 : Integer.MAX_VALUE;
			int to = Math.min(Math.min(ms, END_MS), Math.max(clock, expiry));
			pool -= (long) Math.max(0, to - Math.max(clock, from)) * (steady ? DRAIN_STEADY : DRAIN);
			clock = to;
			if (!dead() && clock >= expiry) {
				decide(false);
			}
		}
	}

	/** A key went down at {@code ms}. Outside every beat's window it counts for nothing; the wrong key inside one is a miss. */
	public Result press(int ms, int lane) {
		advance(ms);
		if (over() || index >= beatMs.length || Math.abs(beatMs[index] - clock) > WINDOW[stage(beatMs[index])]) {
			return Result.NONE;
		}
		boolean hit = lane == beatLane[index];
		decide(hit);
		return hit ? Result.HIT : Result.MISS;
	}

	private void decide(boolean hit) {
		results[index++] = hit ? Result.HIT : Result.MISS;
		lastResultMs = clock;
		steady = hit;
		if (hit) {
			hits++;
		} else {
			misses++;
			pool -= MISS_COST;
		}
	}
}
