package com.projecthero.mod.gametest;

import java.util.Random;

import com.projecthero.mod.sentry.mind.FaceRoom;
import com.projecthero.mod.sentry.mind.FloorRoom;
import com.projecthero.mod.sentry.mind.MazeRoom;
import com.projecthero.mod.sentry.mind.MindLevel;
import com.projecthero.mod.sentry.mind.MindLevel.Input;
import com.projecthero.mod.sentry.mind.SunClimb;

/**
 * v0.18.12: plays the Sentry's mindscapes like a person would: sees a danger {@code lag} ticks late, aims and times with an error, hesitates, and
 * doesn't know the maze. Pure Java: {@code java MindBots.java}-style runs from a plain JVM print how often each kind of player wins and how long it
 * takes (the numbers in docs/SENTRY_VOID_REFERENCE.md); the gametest checks that a good player can win each one and a careless one mostly can't.
 */
public final class MindBots {
	/** lag in ticks, aim error in degrees, timing error in ticks, longest hesitation in ticks. */
	public record Skill(String name, int lag, double aim, double timing, int dither) {
	}

	public static final Skill CARELESS = new Skill("careless", 9, 13, 2.6, 16), ORDINARY = new Skill("ordinary", 6, 7, 1.5, 9),
			GOOD = new Skill("good", 4, 3.5, 0.8, 4);

	private final MindLevel l;
	private final Skill s;
	private final Random r;
	private double err;
	private int wait, jumpIn = -1;
	private Object jumpFor;
	private final int[] visits = new int[MazeRoom.N * MazeRoom.N];
	private int goal = -1, lastCell = -1;
	private MindLevel.Box from;

	public MindBots(MindLevel l, Skill s, long seed) {
		this.l = l;
		this.s = s;
		this.r = new Random(seed * 31 + 7);
	}

	public Input next() {
		if (l.age % 12 == 0) {
			err = r.nextGaussian() * s.aim;
		}
		if (l instanceof SunClimb c) {
			return climb(c);
		}
		if (l instanceof MazeRoom m) {
			return maze(m);
		}
		if (l instanceof FloorRoom f) {
			return floor(f);
		}
		return face((FaceRoom) l);
	}

	private float yawTo(double tx, double tz) {
		return (float) (Math.toDegrees(Math.atan2(-(tx - l.x), tz - l.z)) + err);
	}

	private Input go(double tx, double tz, boolean jump, boolean act) {
		return new Input(1, 0, jump, true, act, yawTo(tx, tz), 0);
	}

	private Input climb(SunClimb c) {
		if (c.cues.contains(MindLevel.Cue.FALL)) { // put back: look round, take a run-up again
			from = null;
			jumpFor = null;
		}
		int at = c.standing == null ? -1 : c.path.indexOf(c.standing);
		if (at < 0) { // in the air: steer at where he is going
			MindLevel.Box to = from == null ? c.path.get(0) : c.path.get(Math.min(SunClimb.PIECES - 1, c.path.indexOf(from) + 1));
			double d = c.flat(to.cx(), to.cz());
			return new Input(d < 0.5 ? 0 : 1, 0, false, true, false, yawTo(to.cx(), to.cz()), 0);
		}
		MindLevel.Box here = c.path.get(at), to = c.path.get(Math.min(SunClimb.PIECES - 1, at + 1));
		if (from != here) {
			from = here;
			wait = r.nextInt(s.dither() + 1);
			jumpFor = null;
		}
		if (wait > 0) {
			wait--;
			return new Input(0, 0, false, false, false, yawTo(to.cx(), to.cz()), 0);
		}
		double dx = to.cx() - c.x, dz = to.cz() - c.z, d = Math.sqrt(dx * dx + dz * dz), look = 0.32 + Math.sqrt(c.vx * c.vx + c.vz * c.vz);
		double ax = c.x + dx / d * look, az = c.z + dz / d * look;
		boolean edge = ax - 0.28 > here.x1 + here.ox || ax + 0.28 < here.x0 + here.ox || az - 0.28 > here.z1 + here.oz || az + 0.28 < here.z0 + here.oz;
		if (edge && jumpFor != here) {
			jumpFor = here;
			jumpIn = (int) Math.round(Math.max(0, r.nextGaussian() * s.timing() - 1.0));
		}
		boolean jump = jumpFor == here && jumpIn-- <= 0;
		return go(to.cx(), to.cz(), jump, false);
	}

	private Input maze(MazeRoom m) {
		int c = MazeRoom.cell(m.x, m.z);
		double gx = m.doorX, gz = m.doorZ, best = 1e9;
		for (MindLevel.Spark sp : m.sparks) {
			if (!sp.taken && m.flat(sp.x, sp.z) < best) {
				best = m.flat(sp.x, sp.z);
				gx = sp.x;
				gz = sp.z;
			}
		}
		boolean near = m.flat(m.voidX, m.voidZ) < 6.0 && m.sees() && m.age >= m.heldUntil;
		boolean act = near && m.light > 25 && m.age - m.flareAt > 55 + s.lag() * 3;
		if (c == MazeRoom.cell(gx, gz)) {
			return go(gx, gz, false, act);
		}
		if (c != lastCell || goal < 0 || near && m.age % 10 == 0) {
			if (c != lastCell) {
				visits[c]++;
			}
			lastCell = c;
			double bestV = 1e9;
			for (int d = 0; d < 4; d++) {
				int n = m.step(c, d);
				if (n < 0) {
					continue;
				}
				double nx = (n % MazeRoom.N + 0.5) * MazeRoom.CELL, nz = (n / MazeRoom.N + 0.5) * MazeRoom.CELL;
				double v = visits[n] * 9 + Math.abs(nx - gx) + Math.abs(nz - gz) + r.nextDouble() * 2;
				if (near || m.flat(m.voidX, m.voidZ) < 9 && m.sees()) { // not into its arms
					v -= 4 * Math.hypot(nx - m.voidX, nz - m.voidZ);
				}
				if (v < bestV) {
					bestV = v;
					goal = n;
				}
			}
			wait = r.nextInt(4) == 0 ? r.nextInt(s.dither() + 1) : 0;
		}
		if (wait > 0 && !near) {
			wait--;
			return new Input(0, 0, false, false, act, m.yaw, 0);
		}
		return go((goal % MazeRoom.N + 0.5) * MazeRoom.CELL, (goal / MazeRoom.N + 0.5) * MazeRoom.CELL, false, act);
	}

	private Input floor(FloorRoom f) {
		MindLevel.Spark sp = f.sparks.get(0);
		double tx = sp.x, tz = sp.z;
		double base = Math.atan2(tz - f.z, tx - f.x), bestV = 1e9, bx = tx, bz = tz;
		boolean gap = false;
		for (int k = 0; k < 16; k++) {
			double a = base + k * Math.PI / 8;
			double v = (1 - Math.cos(a - base)) * 3.5;
			boolean g = false;
			for (double q = 0.7; q <= 3.5; q += 0.7) {
				double px = f.x + Math.cos(a) * q, pz = f.z + Math.sin(a) * q;
				double bad = bad(f, px, pz);
				v += bad * (q < 2 ? 2.4 : 1.2);
				g |= bad >= 1 && q < 1.5;
			}
			if (v < bestV) {
				bestV = v;
				bx = f.x + Math.cos(a) * 3;
				bz = f.z + Math.sin(a) * 3;
				gap = g;
			}
		}
		double d = f.flat(tx, tz);
		if (d < 1.5) {
			bx = tx;
			bz = tz;
		}
		// over a hole he runs up and jumps
		return go(bx, bz, gap && r.nextDouble() > 0.25 * s.timing() / 2, false);
	}

	private double bad(FloorRoom f, double px, double pz) {
		int cx = (int) Math.floor(px / FloorRoom.TILE), cz = (int) Math.floor(pz / FloorRoom.TILE);
		if (cx < 0 || cz < 0 || cx >= FloorRoom.N || cz >= FloorRoom.N) {
			return 3;
		}
		int i = cz * FloorRoom.N + cx;
		float dg = f.danger(i);
		return !f.tiles[i].solid ? 1.6 : dg * f.warn() > s.lag() ? 0.5 + dg : 0;
	}

	private Input face(FaceRoom f) {
		boolean act = false, jump = false;
		for (FaceRoom.Wave w : f.waves) { // jump when it is this close
			double away = f.flat(f.voidX, f.voidZ) - w.r;
			if (jumpFor != w && away > 0 && away < w.speed * 6.5 + 0.5) {
				jumpFor = w;
				jumpIn = (int) Math.round(Math.max(0, 1 + r.nextGaussian() * s.timing() * 1.4));
			}
			if (jumpFor == w && jumpIn-- == 0) {
				jump = true;
			}
		}
		if (f.open() && f.age - f.openFrom > s.lag()) {
			double d = f.flat(f.voidX, f.voidZ);
			act = d < FaceRoom.REACH - 0.3 && f.age % 9 == 0;
			return new Input(d > 2.0 ? 1 : 0, 0, jump, true, act, yawTo(f.voidX, f.voidZ), 0);
		}
		for (FaceRoom.Wall w : f.walls) {
			double along = f.x * w.dx + f.z * w.dz;
			if (w.at + FaceRoom.R + 2 > w.speed * s.lag() && along > w.at - 0.6) { // to the gap, and against it
				double k = along - w.at < 2.5 ? w.at - 3 : along;
				return go(k * w.dx - w.gap * w.dz, k * w.dz + w.gap * w.dx, jump, false);
			}
		}
		double fx = 0, fz = 0;
		for (FaceRoom.Burst b : f.bursts) {
			double d = f.flat(b.x, b.z);
			if (b.age > s.lag() && b.age < b.warn + 6 && d < 2.8) {
				fx += (f.x - b.x) / (d * d + 0.05);
				fz += (f.z - b.z) / (d * d + 0.05);
			}
		}
		double vd = f.flat(f.voidX, f.voidZ), rim = Math.hypot(f.x, f.z);
		if (vd < 4) {
			fx += (f.x - f.voidX) * 0.4;
			fz += (f.z - f.voidZ) * 0.4;
		}
		if (rim > 9) {
			fx -= f.x / rim * 0.9;
			fz -= f.z / rim * 0.9;
		}
		if (Math.hypot(fx, fz) < 0.12) { // nothing near: round and round
			fx = -f.z;
			fz = f.x;
		}
		double n = Math.hypot(fx, fz);
		return go(f.x + fx / n * 3, f.z + fz / n * 3, jump, false);
	}

	public static MindLevel level(int which, long seed, float hard) {
		return switch (which) {
			case 0 -> new SunClimb(seed, hard);
			case 1 -> new MazeRoom(seed, hard);
			case 2 -> new FloorRoom(seed, hard);
			default -> new FaceRoom(seed, hard);
		};
	}

	/** Ticks it took, negative if it was lost (or not over in five minutes). */
	public static int play(MindLevel l, Skill s, long seed) {
		MindBots b = new MindBots(l, s, seed);
		while (l.state == MindLevel.State.RUNNING && l.age < 6000) {
			l.tick(b.next());
		}
		return l.state == MindLevel.State.WON ? l.age : -l.age;
	}

	public static void main(String[] args) {
		int runs = args.length > 0 ? Integer.parseInt(args[0]) : 300;
		String[] names = { "climb", "maze", "floor", "face" };
		for (int w = 0; w < 4; w++) {
			final int which = w;
			for (Skill s : new Skill[] { CARELESS, ORDINARY, GOOD }) {
				StringBuilder out = new StringBuilder(String.format("%-6s %-9s", names[w], s.name()));
				for (float hard : new float[] { 0.8f, 1f, 1.25f }) {
					int[] t = java.util.stream.IntStream.range(0, runs).parallel().map(i -> play(level(which, i * 977L + 5, hard), s, i)).toArray();
					var won = java.util.Arrays.stream(t).filter(k -> k > 0).summaryStatistics();
					var lost = java.util.Arrays.stream(t).filter(k -> k <= 0).map(k -> -k).summaryStatistics();
					out.append(String.format("  x%.2f: %3d%% won in %2.0fs (least %2ds), lost after %2.0fs |", hard, won.getCount() * 100 / runs, won.getAverage() / 20,
							won.getCount() == 0 ? 0 : won.getMin() / 20, lost.getAverage() / 20));
				}
				System.out.println(out);
			}
		}
	}
}
