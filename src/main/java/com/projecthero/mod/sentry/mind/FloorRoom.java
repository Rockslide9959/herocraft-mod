package com.projecthero.mod.sentry.mind;

/**
 * v0.18.12: the second shame room (user's pick: "a room where the floor is eaten away"). His old room, and the Void under it. Lights come up
 * one after the other and go out again if he is slow; the boards go black, tremble and fall, one under his feet every so often and whole rows, rings
 * and crosses in between. They grow back. Ten lights clear the room; a light missed or a fall costs him.
 */
public final class FloorRoom extends MindLevel {
	public static final int N = 11;
	public static final double TILE = 2.0;
	public static final int LIGHTS = 10;
	public static final float FALL_COST = 34f, MISS_COST = 18f, CATCH = 3f;
	public static final int BACK = 110;

	public final Box[] tiles = new Box[N * N];
	/** Per board: 0 whole, else ticks since it was marked. */
	private final int[] marked = new int[N * N];
	private final int[] delay = new int[N * N];
	private int nextUnder = 70, nextWave = 130;
	private int lastPattern = -1;

	public FloorRoom(long seed, float hard) {
		super(seed, hard);
		for (int i = 0; i < N * N; i++) {
			double tx = (i % N) * TILE, tz = (i / N) * TILE;
			tiles[i] = new Box(tx, -0.5, tz, tx + TILE, 0, tz + TILE, 20 + (i % N + i / N) % 2);
			boxes.add(tiles[i]);
			delay[i] = -1;
		}
		put(N * TILE * 0.5, 0, N * TILE * 0.5);
		nextLight();
	}

	/** A board has this long between turning black and falling. */
	public int warn() {
		return Math.max(15, Math.round((28 - 0.8f * score) / hard));
	}

	private int lightLife() {
		return Math.round((112 - 4 * score) / Math.min(1.15f, hard));
	}

	private void nextLight() {
		sparks.clear();
		for (int tries = 0; tries < 60; tries++) {
			int c = rnd.nextInt(N * N);
			Box b = tiles[c];
			double d = flat(b.cx(), b.cz());
			if (d > 7 && d < 15) {
				Spark s = new Spark(b.cx(), 1.0, b.cz());
				s.left = lightLife();
				sparks.add(s);
				return;
			}
		}
		Spark s = new Spark(x < N ? N * TILE - 3 : 3, 1.0, N * TILE * 0.5);
		s.left = lightLife();
		sparks.add(s);
	}

	@Override
	public int goal() {
		return LIGHTS;
	}

	/** 0 whole .. 1 falling. */
	public float danger(int i) {
		return marked[i] == 0 ? 0f : Math.min(1f, marked[i] / (float) warn());
	}

	private void mark(int i, int after) {
		if (i >= 0 && i < N * N && marked[i] == 0 && delay[i] < 0) {
			delay[i] = after;
		}
	}

	private void wave() {
		int p;
		do {
			p = rnd.nextInt(5);
		} while (p == lastPattern);
		lastPattern = p;
		int mx = (int) (x / TILE), mz = (int) (z / TILE), off = rnd.nextInt(3);
		for (int i = 0; i < N * N; i++) {
			int tx = i % N, tz = i / N, ring = Math.max(Math.abs(tx - N / 2), Math.abs(tz - N / 2));
			switch (p) {
				case 0 -> { // every third row, sweeping across
					if (tz % 3 == off) {
						mark(i, tx * 2);
					}
				}
				case 1 -> {
					if (tx % 3 == off) {
						mark(i, tz * 2);
					}
				}
				case 2 -> { // every other ring, from the outside in
					if (ring % 2 == off % 2) {
						mark(i, (N / 2 - ring) * 4);
					}
				}
				case 3 -> { // a cross through where he is
					if (Math.abs(tx - mx) <= 0 || Math.abs(tz - mz) <= 0) {
						mark(i, (Math.abs(tx - mx) + Math.abs(tz - mz)) * 2);
					}
				}
				default -> { // patches
					if ((tx / 2 + tz / 2 + off) % 3 == 0) {
						mark(i, rnd.nextInt(14));
					}
				}
			}
		}
		cues.add(Cue.WARN);
	}

	@Override
	protected void run(Input in) {
		int warn = warn();
		for (int i = 0; i < N * N; i++) {
			if (delay[i] >= 0 && delay[i]-- == 0) {
				marked[i] = 1;
			}
			if (marked[i] == 0) {
				continue;
			}
			Box b = tiles[i];
			int t = ++marked[i];
			b.crack = Math.min(1f, t / (float) warn);
			if (t == warn) {
				b.solid = false;
				cues.add(Cue.CRACK);
			}
			if (t > warn) {
				int f = t - warn;
				b.oy = -Math.min(14, f * f * 0.02);
				b.gone = Math.min(1f, f / 18f);
				if (f > BACK) {
					b.solid = true;
					b.oy = b.poy = 0;
					b.crack = b.gone = 0f;
					marked[i] = 0;
				}
			}
		}
		if (age >= nextUnder) {
			nextUnder = age + Math.max(16, Math.round((40 - 1.5f * score) / hard));
			int c = (int) (z / TILE) * N + (int) (x / TILE);
			if (x >= 0 && z >= 0 && x < N * TILE && z < N * TILE) {
				mark(c, 0);
			}
		}
		if (age >= nextWave) {
			nextWave = age + Math.round((118 - 4 * score) / hard);
			wave();
		}
		Spark s = sparks.get(0);
		if (flat(s.x, s.z) < 1.3 && y > -0.6) {
			score++;
			give(CATCH);
			cues.add(Cue.LIGHT);
			if (score >= LIGHTS) {
				state = State.WON;
				return;
			}
			nextLight();
		} else if (--s.left <= 0) {
			light -= MISS_COST;
			sinceHurt = 0;
			cues.add(Cue.HURT);
			nextLight();
		}
	}

	@Override
	protected double floorY() {
		return -9.0;
	}

	@Override
	protected void fell() {
		hurt(FALL_COST, 0);
		cues.add(Cue.FALL);
		// back on the whole board nearest the middle
		int best = -1;
		double bestD = 1e9;
		for (int i = 0; i < N * N; i++) {
			if (marked[i] != 0 || delay[i] >= 0) {
				continue;
			}
			double d = Math.hypot(tiles[i].cx() - N * TILE * 0.5, tiles[i].cz() - N * TILE * 0.5);
			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}
		if (best < 0) {
			best = N * N / 2;
			marked[best] = 0;
			tiles[best].solid = true;
			tiles[best].oy = 0;
			tiles[best].gone = tiles[best].crack = 0f;
		}
		put(tiles[best].cx(), 0.1, tiles[best].cz());
		nextUnder = age + 50;
	}
}
