package com.projecthero.mod.sentry.mind;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.12: the last shame room (user's pick: "a last face-to-face with the Void"). A round floor in the dark and the Void over it. It attacks: tendrils
 * out of the floor wherever he goes (dark circles warn), rings of darkness to jump over, walls of it with one gap to run through. After each round it
 * hangs open for a moment, a crack of gold in its chest: get there and strike it. Six blows, never more than two in one opening, and every two blows it
 * gets quicker and adds a move.
 */
public final class FaceRoom extends MindLevel {
	public static final double R = 13.0;
	public static final int BLOWS = 6;
	public static final float BURST_COST = 26f, WAVE_COST = 24f, WALL_COST = 30f, TOUCH_COST = 15f, BLOW_GIVES = 6f;
	public static final double REACH = 3.4;
	public static final double BURST_R = 1.5;

	public static final class Burst {
		public double x, z;
		public int age, warn;
	}

	public static final class Wave {
		public double r;
		public double speed;
	}

	/** A wall of darkness crossing the floor along (dx, dz), with a gap {@code gap} off its middle. */
	public static final class Wall {
		public double at, dx, dz, gap, speed;
	}

	public static final double GAP = 1.7;
	public final List<Burst> bursts = new ArrayList<>();
	public final List<Wave> waves = new ArrayList<>();
	public final List<Wall> walls = new ArrayList<>();
	public double voidX, voidZ, pvoidX, pvoidZ, toX, toZ;
	/** It hangs open until this age. */
	public int openUntil;
	public int openFrom;
	public int struckAt = -1000;
	private int blowsThisTime;
	private int swing = -100;
	public int phaseLeft = 50;
	/** 0 waiting, 1 tendrils, 2 rings, 3 walls, 4 open. */
	public int phase;
	private int done;

	public FaceRoom(long seed, float hard) {
		super(seed, hard);
		int n = 13;
		// a round floor out of square slabs
		for (int i = -n; i < n; i += 2) {
			double a = Math.abs(i + 1), half = Math.floor(Math.sqrt(Math.max(1, R * R - a * a)));
			boxes.add(new Box(-half, -1, i, half, 0, i + 2, 30));
		}
		put(0, 0, -8);
		yaw = 0;
		voidX = pvoidX = toX = 0;
		voidZ = pvoidZ = toZ = 6;
	}

	@Override
	public int goal() {
		return BLOWS;
	}

	public int stage() {
		return Math.min(2, score / 2);
	}

	public boolean open() {
		return phase == 4;
	}

	private float pace() {
		return (1f + 0.16f * stage()) * Math.min(1.25f, hard);
	}

	@Override
	protected void run(Input in) {
		pvoidX = voidX;
		pvoidZ = voidZ;
		voidX += (toX - voidX) * 0.06;
		voidZ += (toZ - voidZ) * 0.06;
		hazards();
		if (phase != 4 && flat(voidX, voidZ) < 1.3 && hurt(TOUCH_COST, 25)) {
			push(x - voidX, z - voidZ, 0.7);
		}
		if (in.act() && age - swing > 7) {
			swing = age;
			if (phase == 4 && flat(voidX, voidZ) < REACH && facing()) {
				score++;
				struckAt = age;
				blowsThisTime++;
				give(BLOW_GIVES);
				cues.add(Cue.STRIKE);
				if (score >= BLOWS) {
					state = State.WON;
					return;
				}
				push(x - voidX, z - voidZ, 0.35);
				if (blowsThisTime >= 2) {
					phaseLeft = Math.min(phaseLeft, 6);
				}
			} else {
				cues.add(Cue.FLARE);
			}
		}
		if (--phaseLeft > 0) {
			during();
			return;
		}
		next();
	}

	private boolean facing() {
		double rad = Math.toRadians(yaw), dx = voidX - x, dz = voidZ - z, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
		return (-Math.sin(rad) * dx + Math.cos(rad) * dz) / d > 0.55;
	}

	private void push(double dx, double dz, double k) {
		double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
		vx += dx / d * k;
		vz += dz / d * k;
	}

	private void next() {
		if (phase == 4) {
			done = 0;
			blowsThisTime = 0;
		}
		int rounds = 2 + (stage() > 0 ? 1 : 0);
		if (phase != 0 && phase != 4) {
			done++;
		}
		if (phase != 4 && done >= rounds) { // open
			phase = 4;
			openFrom = age;
			phaseLeft = Math.round(66 / pace());
			openUntil = age + phaseLeft;
			cues.add(Cue.OPEN);
			return;
		}
		int was = phase;
		do {
			phase = 1 + rnd.nextInt(stage() == 0 ? 2 : 3);
		} while (phase == was);
		phaseLeft = Math.round((phase == 1 ? 84 : phase == 2 ? 78 : 86) / Math.min(1.2f, pace()));
		double a = rnd.nextDouble() * Math.PI * 2, r = 3 + rnd.nextDouble() * 5;
		toX = Math.cos(a) * r;
		toZ = Math.sin(a) * r;
		if (phase == 3) {
			toX = toZ = 0;
			wall();
		}
		cues.add(Cue.WARN);
	}

	private void wall() {
		Wall w = new Wall();
		double a = rnd.nextInt(4) * Math.PI / 2;
		w.dx = Math.cos(a);
		w.dz = Math.sin(a);
		w.at = -R - 2;
		w.gap = (rnd.nextDouble() * 2 - 1) * 7.0;
		w.speed = 0.23 * pace();
		walls.add(w);
		cues.add(Cue.WAVE);
	}

	private void during() {
		float p = pace();
		if (phase == 1 && phaseLeft > 22 && phaseLeft % Math.max(7, Math.round(13 / p)) == 0) {
			burst(x + vx * 5, z + vz * 5);
			for (int i = 0; i < 1 + stage(); i++) {
				double a = rnd.nextDouble() * 6.28, r = 2.5 + rnd.nextDouble() * 3;
				burst(x + Math.cos(a) * r, z + Math.sin(a) * r);
			}
			cues.add(Cue.CRACK);
		} else if (phase == 2 && phaseLeft > 26 && phaseLeft % Math.round(30 / Math.min(1.3f, p)) == 0) {
			Wave w = new Wave();
			w.r = 0.6;
			w.speed = 0.24 * Math.min(1.35, p);
			waves.add(w);
			cues.add(Cue.WAVE);
		} else if (phase == 3 && stage() == 2 && phaseLeft == 40) {
			wall();
		}
	}

	private void burst(double bx, double bz) {
		if (bx * bx + bz * bz > R * R) {
			return;
		}
		Burst b = new Burst();
		b.x = bx;
		b.z = bz;
		b.warn = Math.max(13, Math.round(20 / pace()));
		bursts.add(b);
	}

	private void hazards() {
		for (int i = bursts.size() - 1; i >= 0; i--) {
			Burst b = bursts.get(i);
			b.age++;
			if (b.age == b.warn) {
				cues.add(Cue.BURST);
			}
			if (b.age >= b.warn && b.age < b.warn + 6 && y < 1.6 && flat(b.x, b.z) < BURST_R && hurt(BURST_COST, 22)) {
				vy = Math.max(vy, 0.45);
			}
			if (b.age > b.warn + 16) {
				bursts.remove(i);
			}
		}
		for (int i = waves.size() - 1; i >= 0; i--) {
			Wave w = waves.get(i);
			w.r += w.speed;
			if (Math.abs(flat(voidX, voidZ) - w.r) < 0.38 && y < 0.5) {
				hurt(WAVE_COST, 22);
			}
			if (w.r > R * 2) {
				waves.remove(i);
			}
		}
		for (int i = walls.size() - 1; i >= 0; i--) {
			Wall w = walls.get(i);
			w.at += w.speed;
			double along = x * w.dx + z * w.dz, across = -x * w.dz + z * w.dx;
			if (Math.abs(along - w.at) < 0.45 && Math.abs(across - w.gap) > GAP - 0.15 && hurt(WALL_COST, 25)) {
				push(w.dx, w.dz, 0.5);
			}
			if (w.at > R + 2) {
				walls.remove(i);
			}
		}
	}

	@Override
	protected double floorY() {
		return -8.0;
	}

	@Override
	protected void fell() {
		hurt(20f, 0);
		cues.add(Cue.FALL);
		double a = Math.atan2(-voidZ, -voidX);
		put(Math.cos(a) * 6, 0.1, Math.sin(a) * 6);
	}
}
