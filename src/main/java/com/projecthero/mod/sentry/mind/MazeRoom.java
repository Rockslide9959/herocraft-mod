package com.projecthero.mod.sentry.mind;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * v0.18.12: the first shame room (user's pick: "a maze hunted by the Void"). Three lights burn somewhere in a dark maze, each under a pillar of gold
 * that shows over the walls; the door opens when he has all three. The Void walks the maze after him: quicker than walking, a little slower than running, and
 * quicker with every light he takes. Caught, he loses a third of his Light and it comes again from far away. A click throws some of his own Light
 * at it and holds it for a moment. His Light also burns down by itself, so waiting is losing.
 */
public final class MazeRoom extends MindLevel {
	public static final int N = 9;
	public static final double CELL = 4.0, WALL = 0.5, TALLNESS = 4.0;
	public static final int LIGHTS = 3;
	public static final float CAUGHT_COST = 34f, FLARE_COST = 10f, BURN = 0.055f;
	public static final int FLARE_HOLD = 60, FLARE_WAIT = 50;
	public static final double FLARE_RANGE = 7.0;

	/** open[cell][0 = +x, 1 = +z]. */
	private final boolean[][] open = new boolean[N * N][2];
	public double voidX, voidZ, pvoidX, pvoidZ;
	/** It stands dazzled until this age; it can't see him before {@code wakes}. */
	public int heldUntil;
	private int wakes = 90;
	public int flareAt = -1000;
	public boolean doorOpen;
	public final double doorX, doorZ;
	private final Box door;
	private final int[] dist = new int[N * N];

	public MazeRoom(long seed, float hard) {
		super(seed, hard);
		carve();
		double size = N * CELL;
		boxes.add(new Box(-WALL, -1, -WALL, size + WALL, 0, size + WALL, 10));
		// the walls, in the longest runs there are
		for (int i = 0; i <= N; i++) {
			wallRun(i, true);
			wallRun(i, false);
		}
		// the door: the middle of the far side
		doorX = (N / 2 + 0.5) * CELL;
		doorZ = size;
		door = new Box(doorX - 1.3, 0, doorZ - WALL * 0.5 - 0.25, doorX + 1.3, 3.2, doorZ - WALL * 0.5, 12);
		boxes.add(door);
		put((N / 2 + 0.5) * CELL, 0, 0.5 * CELL);
		yaw = 0;
		// the lights: far from him and from each other
		flood(cell(x, z));
		int[] from = dist.clone();
		for (int k = 0; k < LIGHTS; k++) {
			int pick = -1;
			double bestD = -1;
			for (int c = 0; c < N * N; c++) {
				double d = Math.min(from[c], 14) + rnd.nextDouble() * 3;
				for (Spark s : sparks) {
					d = Math.min(d, 1.4 * (Math.abs(c % N - (int) (s.x / CELL)) + Math.abs(c / N - (int) (s.z / CELL))) + rnd.nextDouble());
				}
				if (d > bestD) {
					bestD = d;
					pick = c;
				}
			}
			sparks.add(new Spark((pick % N + 0.5) * CELL, 1.1, (pick / N + 0.5) * CELL));
		}
		sendAway();
	}

	private void carve() {
		boolean[] seen = new boolean[N * N];
		ArrayDeque<Integer> stack = new ArrayDeque<>();
		stack.push(0);
		seen[0] = true;
		while (!stack.isEmpty()) {
			int c = stack.peek(), cx = c % N, cz = c / N, n = 0;
			int[] next = new int[4];
			if (cx > 0 && !seen[c - 1]) {
				next[n++] = c - 1;
			}
			if (cx < N - 1 && !seen[c + 1]) {
				next[n++] = c + 1;
			}
			if (cz > 0 && !seen[c - N]) {
				next[n++] = c - N;
			}
			if (cz < N - 1 && !seen[c + N]) {
				next[n++] = c + N;
			}
			if (n == 0) {
				stack.pop();
				continue;
			}
			int to = next[rnd.nextInt(n)];
			link(c, to);
			seen[to] = true;
			stack.push(to);
		}
		// ways round: no dead end stays one, and a few more walls are down
		for (int c = 0; c < N * N; c++) {
			int ways = 0;
			for (int d = 0; d < 4; d++) {
				ways += step(c, d) >= 0 ? 1 : 0;
			}
			if (ways <= 1 || rnd.nextInt(9) == 0) {
				int cx = c % N, cz = c / N;
				for (int tries = 0; tries < 8; tries++) {
					int d = rnd.nextInt(4);
					int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0);
					if (nx >= 0 && nz >= 0 && nx < N && nz < N && step(c, d) < 0) {
						link(c, nz * N + nx);
						break;
					}
				}
			}
		}
	}

	private void link(int a, int b) {
		int lo = Math.min(a, b);
		open[lo][Math.abs(a - b) == 1 ? 0 : 1] = true;
	}

	/** The cell beyond the open side {@code d} (0 +x, 1 -x, 2 +z, 3 -z), or -1. */
	public int step(int c, int d) {
		int cx = c % N, cz = c / N;
		return switch (d) {
			case 0 -> cx < N - 1 && open[c][0] ? c + 1 : -1;
			case 1 -> cx > 0 && open[c - 1][0] ? c - 1 : -1;
			case 2 -> cz < N - 1 && open[c][1] ? c + N : -1;
			default -> cz > 0 && open[c - N][1] ? c - N : -1;
		};
	}

	private void wallRun(int line, boolean alongX) {
		int from = -1;
		for (int i = 0; i <= N; i++) {
			boolean wall = false;
			if (i < N) {
				if (line == 0 || line == N) {
					wall = true;
				} else if (alongX) {
					wall = !open[(line - 1) * N + i][1];
				} else {
					wall = !open[i * N + line - 1][0];
				}
			}
			if (wall && from < 0) {
				from = i;
			} else if (!wall && from >= 0) {
				double a = from * CELL - WALL * 0.5, b = i * CELL + WALL * 0.5, c = line * CELL;
				boxes.add(alongX ? new Box(a, 0, c - WALL * 0.5, b, TALLNESS, c + WALL * 0.5, 11) : new Box(c - WALL * 0.5, 0, a, c + WALL * 0.5, TALLNESS, b, 11));
				from = -1;
			}
		}
	}

	public static int cell(double x, double z) {
		int cx = Math.max(0, Math.min(N - 1, (int) Math.floor(x / CELL))), cz = Math.max(0, Math.min(N - 1, (int) Math.floor(z / CELL)));
		return cz * N + cx;
	}

	/** Steps from every cell to {@code to}, in {@link #dist}. */
	public int[] flood(int to) {
		Arrays.fill(dist, 99);
		ArrayDeque<Integer> q = new ArrayDeque<>();
		dist[to] = 0;
		q.add(to);
		while (!q.isEmpty()) {
			int c = q.poll();
			for (int d = 0; d < 4; d++) {
				int n = step(c, d);
				if (n >= 0 && dist[n] == 99) {
					dist[n] = dist[c] + 1;
					q.add(n);
				}
			}
		}
		return dist;
	}

	/** It comes again from one of the farthest places. */
	private void sendAway() {
		flood(cell(x, z));
		int pick = 0;
		double best = -1;
		for (int c = 0; c < N * N; c++) {
			double d = dist[c] + rnd.nextDouble() * 2.5;
			if (d > best) {
				best = d;
				pick = c;
			}
		}
		voidX = pvoidX = (pick % N + 0.5) * CELL;
		voidZ = pvoidZ = (pick / N + 0.5) * CELL;
	}

	@Override
	public int goal() {
		return LIGHTS;
	}

	public double voidSpeed() {
		return (0.212 + 0.011 * score) * Math.min(1.1, 0.85 + 0.15 * hard);
	}

	@Override
	protected void run(Input in) {
		light -= BURN * hard;
		for (Spark s : sparks) {
			if (!s.taken && flat(s.x, s.z) < 1.2) {
				s.taken = true;
				score++;
				give(12f);
				cues.add(Cue.LIGHT);
				if (score == LIGHTS) {
					doorOpen = true;
					door.solid = false;
					door.gone = 1f;
					cues.add(Cue.DOOR);
				}
			}
		}
		if (doorOpen && flat(doorX, doorZ) < 1.5) {
			state = State.WON;
			return;
		}
		pvoidX = voidX;
		pvoidZ = voidZ;
		double d = flat(voidX, voidZ);
		if (in.act() && age - flareAt > FLARE_WAIT && light > FLARE_COST) {
			flareAt = age;
			light -= FLARE_COST;
			cues.add(Cue.FLARE);
			if (d < FLARE_RANGE && sees()) {
				heldUntil = age + FLARE_HOLD;
			}
		}
		if (age < wakes || age < heldUntil) {
			return;
		}
		hunt();
		if (flat(voidX, voidZ) < 0.95) {
			hurt(CAUGHT_COST, 20);
			cues.add(Cue.CAUGHT);
			sendAway();
			wakes = age + 50;
		}
	}

	/** Nothing between them. */
	public boolean sees() {
		double dx = voidX - x, dz = voidZ - z, d = Math.sqrt(dx * dx + dz * dz);
		for (double t = 0; t < d; t += 0.3) {
			double ax = x + dx * t / d, az = z + dz * t / d;
			for (Box b : boxes) {
				if (b.skin == 11 && ax > b.x0 && ax < b.x1 && az > b.z0 && az < b.z1) {
					return false;
				}
			}
		}
		return true;
	}

	private void hunt() {
		int mine = cell(voidX, voidZ), his = cell(x, z);
		double tx = x, tz = z;
		if (mine != his) {
			flood(his);
			int next = mine;
			for (int d = 0; d < 4; d++) {
				int n = step(mine, d);
				if (n >= 0 && dist[n] < dist[next]) {
					next = n;
				}
			}
			tx = (next % N + 0.5) * CELL;
			tz = (next / N + 0.5) * CELL;
			// through the opening, not through its edge: first onto the line between the two cells
			double cx = (mine % N + 0.5) * CELL, cz = (mine / N + 0.5) * CELL;
			boolean alongX = next / N == mine / N;
			double off = alongX ? voidZ - cz : voidX - cx;
			if (Math.abs(off) > 1.1) {
				tx = alongX ? voidX : cx;
				tz = alongX ? cz : voidZ;
			}
		}
		double dx = tx - voidX, dz = tz - voidZ, d = Math.sqrt(dx * dx + dz * dz), sp = voidSpeed();
		if (d > 1.0e-3) {
			voidX += dx / d * Math.min(d, sp);
			voidZ += dz / d * Math.min(d, sp);
		}
	}

	@Override
	protected void fell() {
		put((N / 2 + 0.5) * CELL, 0, 0.5 * CELL);
	}
}
