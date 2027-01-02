package com.projecthero.mod.sentry.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * v0.18.12 (user): "Make it a mindscape thing thats still difficult to beat please". One place in the Sentry's mind, played in first person: solid
 * boxes, somebody walking and jumping on them with the game's own movement, and one bar, his Light (100 to 0). Everything that decides who wins is in
 * here and in the four levels ({@link SunClimb}, {@link MazeRoom}, {@link FloorRoom}, {@link FaceRoom}), 20 ticks a second, with no Minecraft
 * class anywhere: the client draws it ({@code client.sentry.mind.MindScene}), and a bot can play it a few hundred times in a second
 * ({@code MindBots}, with the gametests) to tell how hard it is.
 */
public abstract class MindLevel {
	/** What he does this tick. {@code act}: a click that just went down. Angles in degrees, as the game counts them (yaw 0 = +Z, pitch down +). */
	public record Input(float forward, float strafe, boolean jump, boolean sprint, boolean act, float yaw, float pitch) {
		public static final Input NONE = new Input(0, 0, false, false, false, 0, 0);
	}

	public enum State {
		RUNNING, WON, LOST
	}

	/** Something to hear (and for some, to see) this tick. */
	public enum Cue {
		STEP, LAND, HURT, FALL, LIGHT, FLARE, GRAB, WARN, CRACK, BURST, WAVE, OPEN, STRIKE, DOOR, CAUGHT
	}

	/** A solid (or gone) box with a look. */
	public static final class Box {
		public final double x0, y0, z0, x1, y1, z1;
		public final int skin;
		/** Where it is now, off its place (moving platforms, sinking tiles). */
		public double ox, oy, oz, pox, poy, poz;
		public boolean solid = true;
		/** 0 whole .. 1 about to go: cracks and trembling. */
		public float crack;
		/** 0 there .. 1 gone. */
		public float gone;

		public Box(double x0, double y0, double z0, double x1, double y1, double z1, int skin) {
			this.x0 = x0;
			this.y0 = y0;
			this.z0 = z0;
			this.x1 = x1;
			this.y1 = y1;
			this.z1 = z1;
			this.skin = skin;
		}

		public double cx() {
			return (x0 + x1) * 0.5 + ox;
		}

		public double cz() {
			return (z0 + z1) * 0.5 + oz;
		}

		public double top() {
			return y1 + oy;
		}
	}

	/** A light to catch. */
	public static final class Spark {
		public double x, y, z;
		public boolean taken;
		/** Ticks left before it goes out (-1: it stays). */
		public int left = -1;

		public Spark(double x, double y, double z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	public static final double HALF = 0.3, TALL = 1.8, EYE = 1.62;
	private static final double STEP = 0.6;

	public final Random rnd;
	/** How hard: 1 is normal; a long takeover raises it, friends holding on lower it. */
	public final float hard;
	public final List<Box> boxes = new ArrayList<>();
	public final List<Spark> sparks = new ArrayList<>();
	public final List<Cue> cues = new ArrayList<>();

	// the walker
	public double x, y, z, px, py, pz, vx, vy, vz;
	public boolean onGround;
	public Box standing;
	public float yaw, pitch;
	private double stepped;
	private int coyote;

	public float light = 100f;
	public State state = State.RUNNING;
	public int age;
	/** Ticks since he was last hurt (the red-black flash), and while he can't be hurt again. */
	public int sinceHurt = 1000;
	private int safe;
	/** Lights caught, blows landed: what the server counts. */
	public int score;

	protected MindLevel(long seed, float hard) {
		this.rnd = new Random(seed);
		this.hard = hard;
	}

	/** What the danger does this tick. */
	protected abstract void run(Input in);

	/** He fell out of the bottom (below {@link #floorY}). */
	protected abstract void fell();

	protected double floorY() {
		return -14.0;
	}

	/** How many there are to get, for the line on screen. */
	public abstract int goal();

	public final void tick(Input in) {
		cues.clear();
		if (state != State.RUNNING) {
			px = x;
			py = y;
			pz = z;
			return;
		}
		age++;
		sinceHurt++;
		if (safe > 0) {
			safe--;
		}
		yaw = in.yaw();
		pitch = in.pitch();
		for (Box b : boxes) {
			b.pox = b.ox;
			b.poy = b.oy;
			b.poz = b.oz;
		}
		run(in);
		if (state != State.RUNNING) {
			return;
		}
		move(in);
		if (y < floorY()) {
			fell();
		}
		if (light <= 0f && state == State.RUNNING) {
			light = 0f;
			state = State.LOST;
		}
	}

	/** True if it counted (not right after the last one). */
	protected boolean hurt(float amount, int safeTicks) {
		if (safe > 0 || state != State.RUNNING) {
			return false;
		}
		light -= amount;
		safe = safeTicks;
		sinceHurt = 0;
		cues.add(Cue.HURT);
		return true;
	}

	protected void give(float amount) {
		light = Math.min(100f, light + amount);
	}

	public void put(double nx, double ny, double nz) {
		x = px = nx;
		y = py = ny;
		z = pz = nz;
		vx = vy = vz = 0;
	}

	public double flat(double ax, double az) {
		return Math.sqrt((ax - x) * (ax - x) + (az - z) * (az - z));
	}

	// ---------------------------------------------------------------- walking, as the game does it

	private void move(Input in) {
		px = x;
		py = y;
		pz = z;
		if (standing != null && onGround) { // carried along
			double dx = standing.ox - standing.pox, dy = standing.oy - standing.poy, dz = standing.oz - standing.poz;
			if (dx != 0 || dz != 0) {
				slide(dx, dz);
			}
			y += dy;
		}
		double f = in.forward(), s = in.strafe();
		double len = Math.sqrt(f * f + s * s);
		if (len > 1) {
			f /= len;
			s /= len;
		}
		f *= 0.98;
		s *= 0.98;
		boolean sprint = in.sprint() && f > 0;
		double rad = Math.toRadians(yaw), sin = Math.sin(rad), cos = Math.cos(rad);
		boolean grounded = onGround;
		coyote = grounded ? 2 : Math.max(0, coyote - 1); // (a hair kinder than the game: an edge is hard to see in the dark)
		if (in.jump() && coyote > 0 && vy <= 0.0) {
			vy = 0.42;
			coyote = 0;
			if (sprint) {
				vx -= sin * 0.2;
				vz += cos * 0.2;
			}
			onGround = false;
		}
		double drag = grounded ? 0.6 * 0.91 : 0.91;
		double accel = grounded ? (sprint ? 0.13 : 0.1) : (sprint ? 0.026 : 0.02);
		vx += (s * cos - f * sin) * accel;
		vz += (f * cos + s * sin) * accel;
		slide(vx, vz);
		double fallen = vy;
		drop(vy);
		if (onGround && !grounded && fallen < -0.35) {
			cues.add(Cue.LAND);
		}
		vy = onGround ? 0 : (vy - 0.08) * 0.98;
		vx *= drag;
		vz *= drag;
		if (onGround) {
			stepped += Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz));
			if (stepped > 1.6) {
				stepped = 0;
				cues.add(Cue.STEP);
			}
		}
	}

	public boolean free(double nx, double ny, double nz) {
		return blocker(nx, ny, nz) == null;
	}

	private Box blocker(double nx, double ny, double nz) {
		for (Box b : boxes) {
			if (b.solid && nx + HALF > b.x0 + b.ox && nx - HALF < b.x1 + b.ox && nz + HALF > b.z0 + b.oz && nz - HALF < b.z1 + b.oz
					&& ny + TALL > b.y0 + b.oy && ny < b.y1 + b.oy - 1.0e-6) {
				return b;
			}
		}
		return null;
	}

	private void slide(double dx, double dz) {
		if (!tryTo(x + dx, z)) {
			vx = 0;
		}
		if (!tryTo(x, z + dz)) {
			vz = 0;
		}
	}

	private boolean tryTo(double nx, double nz) {
		Box b = blocker(nx, y, nz);
		if (b == null) {
			x = nx;
			z = nz;
			return true;
		}
		double up = b.top();
		if (onGround && up - y <= STEP && up > y && free(nx, up, nz)) {
			x = nx;
			y = up;
			z = nz;
			return true;
		}
		return false;
	}

	private void drop(double dy) {
		onGround = false;
		standing = null;
		double ny = y + dy;
		for (Box b : boxes) {
			if (!b.solid || x + HALF <= b.x0 + b.ox || x - HALF >= b.x1 + b.ox || z + HALF <= b.z0 + b.oz || z - HALF >= b.z1 + b.oz) {
				continue;
			}
			double top = b.top(), bottom = b.y0 + b.oy;
			if (dy <= 0 && y >= top - 0.05 && ny <= top + 1.0e-4) {
				ny = Math.max(ny, top);
				onGround = true;
				standing = b;
			} else if (dy > 0 && y + TALL <= bottom + 1.0e-4 && ny + TALL > bottom) {
				ny = Math.min(ny, bottom - TALL);
				vy = 0;
			}
		}
		y = ny;
	}
}
