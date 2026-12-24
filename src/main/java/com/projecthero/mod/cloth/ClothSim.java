package com.projecthero.mod.cloth;

import java.util.Arrays;

/**
 * v0.18.11: a cape as real cloth. A grid of points ({@code cols} across, {@code rows} down) pinned along its top edge, each point
 * falling, dragged by the air it moves through, held to its neighbours and kept outside the body and the blocks around it.
 *
 * <p><b>The frame.</b> Points live in a space that is turned like the world but moves with the collar and is measured in the
 * wearer's own model blocks. So a teleport, a long journey or a change of size cannot stretch the cloth: movement only reaches it
 * as the wind of the current speed (with a ceiling) and as a push when that speed changes (with a ceiling), while turning reaches
 * it through the pins, which swing round and leave the hem behind.
 *
 * <p><b>A step</b> (about 1/120 s, as many as the frame needs): forces, move, then a few passes that restore the lengths between
 * neighbours, stop any point being further from its pin than the cloth is long, and push points out of the body and blocks; the
 * velocity is what is left of the movement. That scheme (position based dynamics) cannot blow up however long the step.
 *
 * <p>No game classes, so gametests and the offline viewer ({@code scratchpad/capes}) can run it. Not thread safe.
 */
public final class ClothSim {
	private static final float STEP = 1f / 110f;
	private static final int MAX_STEPS = 9;
	/** Nothing in the cloth moves faster than this against the wearer (blocks a second). */
	private static final float MAX_SPEED = 13f;
	/** The wind stops growing toward this speed; the most a single change of speed can throw the cloth. */
	private static final float MAX_WIND = 30f, MAX_KICK = 6.5f;
	/** How fast a turn can be before the cloth is simply carried round with it (radians a second). */
	private static final float MAX_TURN = 9f;

	/** The pleats at the collar: how deep, and how much of the cloth's width they take up. */
	private static final float FOLD = 0.014f, GATHER = 0.94f;

	/** A leg swung further than this (the cosine) is a bar on its own instead of one surface with the other; how far down its sole is. */
	private static final float LEG_BAR = 0.62f, LEG_END = 0.81f;
	private final float[] legCos = new float[2], legSin = new float[2];

	public final int cols, rows, n;
	private ClothFabric fabric;
	private final float[] x, y, z, vx, vy, vz, ox, oy, oz;
	/** This step's surface normals (world), pointing away from the back. */
	private final float[] nx, ny, nz;
	/** The finished cloth in model space, for drawing: positions, and normals pointing away from the back. */
	public final float[] mx, my, mz, mnx, mny, mnz;
	private final float[] pinA, pinB;
	/** How much of the length is let out (unrolling): 0..1. */
	private float shown = 1f;

	private final float[] q = { 0, 0, 0, 1 }, q0 = { 0, 0, 0, 1 }, qt = { 0, 0, 0, 1 }, r = new float[9];
	private final float[] tmp = new float[3], qc = new float[4], ma = new float[9], mb = new float[9];
	private float rootMx, rootMy, rootMz;
	private double wx, wy, wz;
	private float velX, velY, velZ;
	private boolean started;
	private float ripple, clock;
	/** How hard it has been thrown lately (a stop from high speed is one throw, not one every frame). */
	private float thrown;
	private final float seed;

	// surroundings, set by the caller before step()
	/** The air's own movement, blocks a second, in world axes. */
	public float airX, airY, airZ;
	/** The water's surface over the collar, model blocks (+ = under water); below -10: no water. */
	public float water = -100f;
	/** What stands round him (blocks, others): middles relative to the collar, world axes, model blocks. Grow it with {@link #room}. */
	public ClothSolid[] around = new ClothSolid[0];
	public int aroundCount;
	/** How far the cloth stays from anything solid: the points it moves by, and the finer sheet that is drawn. */
	private float PAD = 0.042f, SKIN = 0.034f;
	private final ClothContact touch = new ClothContact();
	/** Every solid at the last frame and at this one, in the cloth's own space. */
	private ClothSolid[] was = new ClothSolid[0], will = new ClothSolid[0];
	private int wasCount;
	/** Where the points were before this step. */
	private final float[] bx, by, bz;
	/** The sheet to draw, twice as fine both ways, in model space: outside everything solid. */
	public final int fineCols, fineRows;
	public final float[] fx, fy, fz, fnx, fny, fnz;
	/** Squares of the drawn sheet (by their last corner) that found no room anywhere this frame, not drawn, so they show through nothing; and how many of those were in him (the rest are out of sight in a wall). */
	public final boolean[] hidden;
	public int hiddenCount;
	private final float[] pinOff, give;
	/** The speed he already has when the cloth starts over, blocks a second. */
	public float startX, startY, startZ;
	/** Hang along the body whatever way up it is, without wind (asleep). */
	public boolean limp;

	public ClothSim(int cols, int rows, ClothFabric fabric, float seed) {
		this.cols = cols;
		this.rows = rows;
		this.n = cols * rows;
		this.fabric = fabric;
		this.seed = seed;
		x = new float[n];
		y = new float[n];
		z = new float[n];
		vx = new float[n];
		vy = new float[n];
		vz = new float[n];
		ox = new float[n];
		oy = new float[n];
		oz = new float[n];
		nx = new float[n];
		ny = new float[n];
		nz = new float[n];
		mx = new float[n];
		my = new float[n];
		mz = new float[n];
		mnx = new float[n];
		mny = new float[n];
		mnz = new float[n];
		bx = new float[n];
		by = new float[n];
		bz = new float[n];
		fineCols = cols * 2 - 1;
		fineRows = rows * 2 - 1;
		int m = fineCols * fineRows;
		fx = new float[m];
		fy = new float[m];
		fz = new float[m];
		fnx = new float[m];
		fny = new float[m];
		fnz = new float[m];
		hidden = new boolean[m];
		moved = new int[m];
		doubt = new boolean[m];
		pinOff = new float[cols * 2];
		give = new float[cols * 2];
		pinA = new float[cols * 3];
		pinB = new float[cols * 3];
	}

	public void fabric(ClothFabric f) {
		fabric = f;
	}

	public ClothFabric fabric() {
		return fabric;
	}

	public boolean started() {
		return started;
	}

	/** The most speed, blocks a second, the collar can get from his pose alone. */
	private static final float MAX_POSE = 4f;
	private boolean onFoot;
	private double footX, footY, footZ, wasX, wasY, wasZ;

	/** Where he himself is this frame (not his collar), so that a change of pose is not taken for travel. */
	public void foot(double a, double b, double c) {
		if (!onFoot) {
			wasX = a;
			wasY = b;
			wasZ = c;
		}
		onFoot = true;
		footX = a;
		footY = b;
		footZ = c;
	}

	/** Start over at the next step: hung straight, then left to settle. */
	public void reset() {
		started = false;
	}

	/** Lets out this much of the length (0..1): unrolling from the collar. */
	public void show(float amount) {
		shown = Math.max(0.03f, Math.min(1f, amount));
	}

	public float restRow() {
		return fabric.length() * shown / (rows - 1);
	}

	public float restCol(int row) {
		return fabric.width() * (1f + fabric.flare() * row / (rows - 1f)) / (cols - 1);
	}

	// ------------------------------------------------------------------------------------------------ one frame

	/**
	 * Moves the cloth on to this frame.
	 *
	 * @param body the posed body
	 * @param rot  model -> world rotation, row major (no scale)
	 * @param px   the collar's place in the world, likewise {@code py}, {@code pz}
	 * @param size the wearer's size (world blocks in a model block): a giant's cape sees his strides as smaller ones
	 * @param dt   seconds of game time since the last frame (0: paused, nothing moves)
	 */
	public void frame(ClothBody body, float[] rot, double px, double py, double pz, float size, float dt) {
		size = Math.max(0.6f, Math.min(2.5f, size));
		collar(body, tmp);
		float cx = tmp[0], cy = tmp[1], cz = tmp[2];
		toQuat(rot, qt);
		pins(body, pinB);
		toMatrix(qt, r);
		rootMx = cx;
		rootMy = cy;
		rootMz = cz;
		gather(body);
		clearPins(body, started ? dt : 1f);
		if (!started || !(dt >= 0f) || dt > 2f || !finite()) {
			start(body, cx, cy, cz, px, py, pz, size);
			return;
		}
		if (dt < 1e-5f) {
			return;
		}
		// the collar's movement: wind, and a push when it changes. A jump no one could travel is a teleport: no movement at all
		double dx = px - wx, dy = py - wy, dz = pz - wz;
		wx = px;
		wy = py;
		wz = pz;
		double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
		float tx = velX, ty = velY, tz = velZ;
		sweep = angleBetween(q, qt) < 0.7f; // a faster turn than that carries the cloth with it: he doesn't mow through it
		boolean went = far < Math.max(3.0, 130.0 * dt);
		before(went, (float) (dx / size), (float) (dy / size), (float) (dz / size));
		if (went) {
			if (onFoot) { // a pose that snaps (crouch, stand up) moves the collar with no real speed: it carries the cloth along instead of throwing it
				double ex = dx - (footX - wasX), ey = dy - (footY - wasY), ez = dz - (footZ - wasZ), e = Math.sqrt(ex * ex + ey * ey + ez * ez), top = MAX_POSE * size * dt;
				if (e > top) {
					double cut = 1 - top / e;
					dx -= ex * cut;
					dy -= ey * cut;
					dz -= ez * cut;
				}
			}
			tx = (float) (dx / dt) / size;
			ty = (float) (dy / dt) / size;
			tz = (float) (dz / dt) / size;
		}
		wasX = footX;
		wasY = footY;
		wasZ = footZ;
		float ease = 1f - (float) Math.exp(-dt / 0.035f);
		float ax = (tx - velX) * ease, ay = (ty - velY) * ease, az = (tz - velZ) * ease;
		velX += ax;
		velY += ay;
		velZ += az;
		thrown *= (float) Math.exp(-dt / 0.3f);
		float kick = len(ax, ay, az), most = Math.max(0f, MAX_KICK - thrown);
		thrown += Math.min(kick, most);
		float ks = -fabric.inertia() * (kick > most ? most / kick : 1f);
		if (ax * velX + ay * velY + az * velZ > 0f) {
			ks *= 0.5f; // speeding up: the wind of it arrives at the same time, and both in full would throw the cape over his head
		}
		ax *= ks;
		ay *= ks;
		az *= ks;
		if (limp) {
			ax = ay = az = 0f;
		}

		// turning: the pins go round, the cloth stays behind -- except for the part of a turn too fast to follow
		copy(q, q0);
		float angle = angleBetween(q0, qt);
		float free = Math.min(angle * 0.8f, MAX_TURN * dt);
		if (angle > 1e-3f && angle - free > 1e-4f) {
			carry(q0, qt, (angle - free) / angle);
		}

		int steps = Math.max(1, Math.min(MAX_STEPS, (int) Math.ceil(dt / (rows <= 7 ? STEP * 1.8f : STEP) - 0.15f)));
		float h = Math.min(dt, 0.1f) / steps;
		float ws = windScale();
		float windX = airX - velX * ws, windY = airY - velY * ws, windZ = airZ - velZ * ws;
		for (int s = 1; s <= steps; s++) {
			float t = (float) s / steps;
			nlerp(q0, qt, t, q);
			toMatrix(q, r);
			rootMx = cx;
			rootMy = cy;
			rootMz = cz;
			clock += h;
			solidsAt(t, s == 1);
			substep(body, h, t, ax / steps, ay / steps, az / steps, windX, windY, windZ, s == steps);
		}
		copy(qt, q);
		toMatrix(q, r);
		System.arraycopy(pinB, 0, pinA, 0, pinA.length);
		finish();
	}

	/** The wind his speed makes, against that speed: it levels off, so no speed tears at the cloth without end. */
	private float windScale() {
		float speed = len(velX, velY, velZ);
		return speed < 1e-3f ? 0f : MAX_WIND * (1f - (float) Math.exp(-speed / MAX_WIND)) / speed;
	}

	private void start(ClothBody body, float cx, float cy, float cz, double px, double py, double pz, float size) {
		copy(qt, q);
		toMatrix(q, r);
		rootMx = cx;
		rootMy = cy;
		rootMz = cz;
		wx = px;
		wy = py;
		wz = pz;
		velX = startX / size;
		velY = startY / size;
		velZ = startZ / size;
		thrown = 0f;
		wasX = footX;
		wasY = footY;
		wasZ = footZ;
		System.arraycopy(pinB, 0, pinA, 0, pinA.length);
		float dn = restRow();
		for (int c = 0; c < cols; c++) {
			float u = c / (cols - 1f) - 0.5f;
			for (int i = 0; i < rows; i++) {
				int k = i * cols + c;
				float f = i / (rows - 1f);
				// hung down the torso, a little off the back, its folds deepening toward the hem
				float lx = pinB[c * 3] * (1f + 0.1f * f), ly = pinB[c * 3 + 1] + dn * i * 0.985f, lz = pinB[c * 3 + 2] + 0.05f * f + fold(u) * 0.04f * f;
				setModel(k, lx, ly, lz);
				vx[k] = vy[k] = vz[k] = 0f;
			}
		}
		started = true;
		before(false, 0f, 0f, 0f);
		solidsAt(1f, true);
		float ws = windScale();
		for (int s = 0; s < 45; s++) {
			clock += STEP;
			solidsAt(1f, false);
			substep(body, STEP, 1f, 0, 0, 0, airX - velX * ws, airY - velY * ws, airZ - velZ * ws, true);
		}
		finish();
	}

	/** The soft pleats across the collar, -1..1 ({@code u} -0.5..0.5). */
	private static float fold(float u) {
		return (float) Math.cos(u * Math.PI * 2 * 2.5);
	}

	/** The middle of the collar in model space: the origin everything is measured from. */
	public static void collar(ClothBody b, float[] out) {
		torso(b, 0f, b.pinY, b.pinZ, out);
	}

	private static void torso(ClothBody b, float px, float py, float pz, float[] out) {
		out[0] = b.x + b.rot[0] * px + b.rot[1] * py + b.rot[2] * pz;
		out[1] = b.y + b.rot[3] * px + b.rot[4] * py + b.rot[5] * pz;
		out[2] = b.z + b.rot[6] * px + b.rot[7] * py + b.rot[8] * pz;
	}

	/** The pinned top edge in model space: a shallow arc round the shoulders with a few pleats. */
	private void pins(ClothBody b, float[] out) {
		for (int c = 0; c < cols; c++) {
			float u = c / (cols - 1f) - 0.5f;
			float a = Math.abs(u) * 2f;
			torso(b, u * fabric.width() * GATHER, b.pinY + 0.012f * a * a, b.pinZ - b.pinCurl * a * a + fold(u) * FOLD, tmp);
			out[c * 3] = tmp[0];
			out[c * 3 + 1] = tmp[1];
			out[c * 3 + 2] = tmp[2];
		}
	}

	private void setModel(int k, float a, float b, float c) {
		a -= rootMx;
		b -= rootMy;
		c -= rootMz;
		x[k] = r[0] * a + r[1] * b + r[2] * c;
		y[k] = r[3] * a + r[4] * b + r[5] * c;
		z[k] = r[6] * a + r[7] * b + r[8] * c;
	}

	// ------------------------------------------------------------------------------------------------ one step

	private void substep(ClothBody body, float h, float t, float ax, float ay, float az, float windX, float windY, float windZ, boolean last) {
		normals();
		forces(body, h, ax, ay, az, windX, windY, windZ);
		System.arraycopy(x, 0, ox, 0, n);
		System.arraycopy(y, 0, oy, 0, n);
		System.arraycopy(z, 0, oz, 0, n);
		System.arraycopy(x, 0, bx, 0, n);
		System.arraycopy(y, 0, by, 0, n);
		System.arraycopy(z, 0, bz, 0, n);
		for (int k = cols; k < n; k++) {
			x[k] += vx[k] * h;
			y[k] += vy[k] * h;
			z[k] += vz[k] * h;
		}
		for (int c = 0; c < cols; c++) {
			int i = c * 3;
			setModel(c, lerp(t, pinA[i], pinB[i]), lerp(t, pinA[i + 1], pinB[i + 1]), lerp(t, pinA[i + 2], pinB[i + 2]));
		}
		soft(h);
		for (int pass = 0; pass < 3; pass++) {
			lengths((pass & 1) == 0);
			tether();
			if (pass > 0) {
				solid(body, pass == 2);
				if (pass == 1) {
					cull(0.12f);
				} else {
					hard();
				}
			}
		}
		if (last) {
			apart();
			between();
			hard();
			mend();
		}
		float inv = 1f / h, keep = (float) Math.exp(-fabric.damping() * h), max2 = MAX_SPEED * MAX_SPEED;
		for (int k = cols; k < n; k++) {
			float a = (x[k] - ox[k]) * inv * keep, b = (y[k] - oy[k]) * inv * keep, c = (z[k] - oz[k]) * inv * keep;
			float s2 = a * a + b * b + c * c;
			if (s2 > max2) {
				float s = MAX_SPEED / (float) Math.sqrt(s2);
				a *= s;
				b *= s;
				c *= s;
			}
			vx[k] = a;
			vy[k] = b;
			vz[k] = c;
		}
		smooth(h);
	}

	private void normals() {
		for (int i = 0; i < rows; i++) {
			int up = i > 0 ? cols : 0, dn = i < rows - 1 ? cols : 0;
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c;
				int l = c > 0 ? k - 1 : k, rr = c < cols - 1 ? k + 1 : k, u = k - up, d = k + dn;
				float ax = x[rr] - x[l], ay = y[rr] - y[l], az = z[rr] - z[l], bx = x[d] - x[u], by = y[d] - y[u], bz = z[d] - z[u];
				// x to his left, y down: left cross down points behind him
				float a = ay * bz - az * by, b = az * bx - ax * bz, e = ax * by - ay * bx;
				float s = len(a, b, e);
				s = s < 1e-9f ? 0f : 1f / s;
				nx[k] = a * s;
				ny[k] = b * s;
				nz[k] = e * s;
			}
		}
	}

	private void forces(ClothBody b, float h, float ax, float ay, float az, float windX, float windY, float windZ) {
		ClothFabric f = fabric;
		// the torso's "behind" and "up" in the world
		float bx = torsoWorld(b, 2, 0), by = torsoWorld(b, 2, 1), bz = torsoWorld(b, 2, 2);
		float dnx = torsoWorld(b, 1, 0), dny = torsoWorld(b, 1, 1), dnz = torsoWorld(b, 1, 2);
		float speed = len(windX, windY, windZ);
		if (limp) {
			windX = windY = windZ = speed = 0f;
		}
		// air that meets the body from the front or from below is thrown clear behind it
		float fromBelow = Math.max(0f, -(windX * dnx + windY * dny + windZ * dnz));
		float along = Math.max(0f, windX * dnx + windY * dny + windZ * dnz);
		float out = fromBelow * 0.95f, less = fromBelow * 0.22f;
		windX += bx * out + dnx * less;
		windY += by * out + dny * less;
		windZ += bz * out + dnz * less;
		float gx = 0f, gy = -f.gravity(), gz = 0f;
		if (limp) {
			gx = dnx * 9f;
			gy = dny * 9f;
			gz = dnz * 9f;
		}
		float brisk = Math.min(1f, speed / 9f);
		ripple += h * (0.55f + 3.1f * (float) Math.sqrt(Math.min(speed, 22f)) * 0.62f);
		if (ripple > 4096f) {
			ripple -= 4096f;
		}
		float gust = 0.72f + 0.55f * noise(clock * 0.9f + seed, 7.3f);
		float flut = f.flutter() * 13f * (1f - (float) Math.exp(-speed / 11f)) * gust;
		float idle = limp ? 0f : f.breeze();
		// the faster the air, the tauter it is drawn out: ripples run down it, the hem no longer flops
		float taut = 1f + speed / 14f;
		// at speed the air under it carries its weight and floats it off the back, a little less the faster it is pulled out straight
		float held = Math.min(1f, along / 8f);
		float lift = held * held * Math.max(0f, f.gravity() * by) + f.lift() * f.drag() * along * along / (1f + along * along / 300f);
		for (int i = 1; i < rows; i++) {
			float s = i / (rows - 1f), grow = 0.25f + 0.75f * s;
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c;
				float u = c / (cols - 1f);
				boolean wet = y[k] < water;
				float wx = windX, wy = windY, wz = windZ;
				float breath = 0f;
				if (idle > 0f) {
					// a breath of air wandering over the cloth: never the same twice
					float e = noise(u * 1.3f + clock * 0.31f + seed, s * 1.6f - clock * 0.47f) * idle * (1f - 0.5f * brisk) * grow;
					breath = e * 2.2f;
					wx += bx * e;
					wy += by * e * 0.3f;
					wz += bz * e;
				}
				float rx = wx - vx[k], ry = wy - vy[k], rz = wz - vz[k];
				float vn = rx * nx[k] + ry * ny[k] + rz * nz[k];
				float kd = f.drag(), ks = f.skin() * taut, still = 0.9f, g = 1f;
				if (wet) {
					kd *= 5f;
					ks *= 4f;
					still = 5.5f;
					g = 0.22f;
				}
				float push = Math.min(kd * Math.abs(vn) * h, 0.6f) * vn;
				float slide = Math.min((ks * len(rx, ry, rz)) * h, 0.5f), slow = Math.min(still * h, 0.5f);
				float tx = rx - vn * nx[k], ty = ry - vn * ny[k], tz = rz - vn * nz[k];
				float wave = 0f;
				if (flut > 0.05f) {
					wave = noise(u * 2.1f + seed * 1.7f + clock * 0.4f, s * 2.6f - ripple) + 0.45f * noise(u * 3.7f - clock * 0.8f, s * 5.2f - ripple * 1.9f + seed);
					wave *= flut * grow * h * (wet ? 0.25f : 1f);
				}
				push += wave + breath * h;
				float lf = lift * h * (1f - 0.35f * s);
				vx[k] += gx * h * g + ax + push * nx[k] + slide * tx + slow * rx * 0.35f + bx * lf;
				vy[k] += gy * h * g + ay + push * ny[k] + slide * ty + slow * ry * 0.35f + by * lf;
				vz[k] += gz * h * g + az + push * nz[k] + slide * tz + slow * rz * 0.35f + bz * lf;
			}
		}
	}

	/** World component {@code axis} of the torso's own axis {@code col}. */
	private float torsoWorld(ClothBody b, int col, int axis) {
		int a = axis * 3;
		return r[a] * b.rot[col] + r[a + 1] * b.rot[3 + col] + r[a + 2] * b.rot[6 + col];
	}

	/** Diagonals (a soft hold against shearing) and every other point (stiffness against folding). */
	private void soft(float h) {
		float shear = 1f - (float) Math.exp(-38f * h), bend = 1f - (float) Math.exp(-fabric.bend() * h);
		float dn = restRow();
		for (int i = 0; i < rows - 1; i++) {
			float w = (restCol(i) + restCol(i + 1)) * 0.5f, d = (float) Math.sqrt(w * w + dn * dn);
			for (int c = 0; c < cols - 1; c++) {
				int k = i * cols + c;
				link(k, k + cols + 1, d, shear, i == 0);
				link(k + 1, k + cols, d, shear, i == 0);
			}
		}
		for (int i = 1; i < rows; i++) {
			float w = restCol(i) * 2f;
			for (int c = 0; c < cols - 2; c++) {
				link(i * cols + c, i * cols + c + 2, w, bend * 0.8f, false);
			}
		}
		// a corner folded right over opens out again
		float open = 1f - (float) Math.exp(-7f * h);
		int span = cols / 2;
		for (int i = 2; i < rows; i++) {
			float w = restCol(i) * span * 0.93f;
			for (int c = 0; c < cols - span; c++) {
				int a = i * cols + c, b = a + span;
				float dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
				if (dx * dx + dy * dy + dz * dz < w * w) {
					link(a, b, w, open, false);
				}
			}
		}
		for (int i = 0; i < rows - 2; i++) {
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c;
				link(k, k + 2 * cols, dn * 2f, bend, i == 0);
			}
		}
	}

	private void lengths(boolean leftFirst) {
		float dn = restRow();
		for (int i = 0; i < rows; i++) {
			if (i > 0) {
				for (int c = 0; c < cols; c++) {
					int k = i * cols + c;
					link(k - cols, k, dn, 1f, i == 1);
				}
				float w = restCol(i);
				if (leftFirst) {
					for (int c = 0; c < cols - 1; c++) {
						link(i * cols + c, i * cols + c + 1, w, 1f, false);
					}
				} else {
					for (int c = cols - 2; c >= 0; c--) {
						link(i * cols + c, i * cols + c + 1, w, 1f, false);
					}
				}
			}
		}
	}

	/** Pulls two points toward being {@code want} apart ({@code how} of the way); a pinned first point does not move. */
	private void link(int a, int b, float want, float how, boolean pinned) {
		float dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
		float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (l < 1e-6f) {
			return;
		}
		float s = (l - want) / l * how;
		if (pinned) {
			x[b] -= dx * s;
			y[b] -= dy * s;
			z[b] -= dz * s;
			return;
		}
		s *= 0.5f;
		dx *= s;
		dy *= s;
		dz *= s;
		x[a] += dx;
		y[a] += dy;
		z[a] += dz;
		x[b] -= dx;
		y[b] -= dy;
		z[b] -= dz;
	}

	/** No point further from its own pin than the cloth between them is long: it never stretches like rubber. */
	private void tether() {
		float dn = restRow() * 1.005f;
		for (int i = 1; i < rows; i++) {
			float most = dn * i, m2 = most * most;
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c;
				float dx = x[k] - x[c], dy = y[k] - y[c], dz = z[k] - z[c], d2 = dx * dx + dy * dy + dz * dz;
				if (d2 > m2) {
					float s = most / (float) Math.sqrt(d2);
					x[k] = x[c] + dx * s;
					y[k] = y[c] + dy * s;
					z[k] = z[c] + dz * s;
				}
			}
		}
	}

	/** Wrinkle damping: each point's speed drifts toward its neighbours'. */
	private void smooth(float h) {
		float s = Math.min(0.3f, fabric.viscosity() * h);
		for (int i = 1; i < rows; i++) {
			int dn = i < rows - 1 ? cols : 0;
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c, l = c > 0 ? k - 1 : k + 1, rr = c < cols - 1 ? k + 1 : k - 1, u = i > 1 ? k - cols : k, d = k + dn;
				vx[k] += ((vx[l] + vx[rr] + vx[u] + vx[d]) * 0.25f - vx[k]) * s;
				vy[k] += ((vy[l] + vy[rr] + vy[u] + vy[d]) * 0.25f - vy[k]) * s;
				vz[k] += ((vz[l] + vz[rr] + vz[u] + vz[d]) * 0.25f - vz[k]) * s;
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ what it slides over

	/** Pushes every point out of the torso, the head, the legs and the arms. */
	private void solid(ClothBody b, boolean rub) {
		float[] t = b.rot;
		for (int i = 0; i < 2; i++) {
			legCos[i] = (float) Math.cos(b.legRot[i]);
			legSin[i] = (float) Math.sin(b.legRot[i]);
		}
		for (int k = cols; k < n; k++) {
			float a = x[k], c = y[k], e = z[k];
			float px = r[0] * a + r[3] * c + r[6] * e + rootMx, py = r[1] * a + r[4] * c + r[7] * e + rootMy, pz = r[2] * a + r[5] * c + r[8] * e + rootMz;
			float sx = px, sy = py, sz = pz;

			// the torso and head, in the torso's own space
			float dx = px - b.x, dy = py - b.y, dz = pz - b.z;
			float qx = t[0] * dx + t[3] * dy + t[6] * dz, qy = t[1] * dx + t[4] * dy + t[7] * dz, qz = t[2] * dx + t[5] * dy + t[8] * dz;
			float ax = Math.abs(qx);
			if (qy > -0.62f && qy < 0.78f && ax < 0.5f) {
				float back, half, front;
				if (qy < -0.02f) {
					float up = Math.min(1f, (-0.02f - qy) / 0.1f);
					back = b.back + (Math.max(0.3f, b.back) - b.back) * up;
					half = 0.3f + 0.12f * (1f - up);
					front = 0.3f;
				} else {
					back = b.back;
					half = b.half;
					front = b.front;
				}
				// round the corners off, so cloth slides round the side instead of catching on an edge
				float corner = Math.max(0f, ax - (half - 0.09f)) / 0.09f;
				float zb = back - 0.07f * Math.min(1f, corner * corner);
				if (ax < half && qz < zb && qz > -front) {
					float toBack = zb - qz, toSide = (half - ax) * 1.15f, toFront = (qz + front) * 3.5f;
					if (toBack <= toSide && toBack <= toFront || qy < -0.02f) {
						qz = zb;
					} else if (toSide <= toFront) {
						qx = qx < 0f ? -half : half;
					} else {
						qz = -front;
					}
					px = b.x + t[0] * qx + t[1] * qy + t[2] * qz;
					py = b.y + t[3] * qx + t[4] * qy + t[5] * qz;
					pz = b.z + t[6] * qx + t[7] * qy + t[8] * qz;
				}
			}

			// the legs, as one surface from hip to hip so cloth bridges them instead of falling between
			float ay0 = py;
			if (ay0 > b.legY[0] - 0.12f && ay0 < b.legY[0] + 0.86f && Math.abs(px) < 0.6f) {
				float z0 = legZ(b, 0, ay0), z1 = legZ(b, 1, ay0);
				if (z0 > -9f || z1 > -9f) {
					float mix = (px - b.legX[0]) / Math.max(0.05f, b.legX[1] - b.legX[0]);
					mix = mix < 0f ? 0f : mix > 1f ? 1f : mix;
					mix = mix * mix * (3f - 2f * mix);
					float mid = z0 <= -9f ? z1 : z1 <= -9f ? z0 : lerp(mix, z0, z1);
					float lo = Math.min(b.legX[0], b.legX[1]) - 0.175f, hi = Math.max(b.legX[0], b.legX[1]) + 0.175f;
					float hd0 = b.legDepth / Math.max(0.55f, legCos[mix < 0.5f ? 0 : 1]);
					float edge = Math.min(px - lo, hi - px);
					float zb = mid + hd0 - 0.02f * Math.max(0f, 1f - Math.max(0f, edge) / 0.04f), zf = mid - hd0 - (b.legZ[0] > 0.15f ? 0.27f : 0f); // a crouch shifts the legs back into the cape: they take it with them
					if (edge > 0f && pz < zb && pz > zf) {
						float toBack = zb - pz, toSide = edge * 1.1f, toFront = (pz - zf) * 2.5f;
						if (toBack <= toSide && toBack <= toFront) {
							pz = zb;
						} else if (toSide <= toFront) {
							px = px - lo < hi - px ? lo : hi;
						} else {
							pz = zf;
						}
					}
				}
			}

			// a leg kicked far out (a sprint, a flying kick) is a bar of its own: over it or off its end, whichever is nearer
			for (int i = 0; i < 2; i++) {
				if (legCos[i] >= LEG_BAR || Math.abs(px - b.legX[i]) > 0.18f) {
					continue;
				}
				float hy = py - b.legY[i], hz = pz - b.legZ[i], l = hy * legCos[i] + hz * legSin[i], p = hz * legCos[i] - hy * legSin[i];
				if (l > 0.1f && l < LEG_END && p > -b.legDepth && p < b.legDepth) {
					if (b.legDepth - p <= LEG_END - l || legSin[i] < 0f) {
						p = b.legDepth;
					} else {
						l = LEG_END;
					}
					py = b.legY[i] + l * legCos[i] - p * legSin[i];
					pz = b.legZ[i] + l * legSin[i] + p * legCos[i];
				}
			}

			float mvx = px - sx, mvy = py - sy, mvz = pz - sz;
			if (mvx != 0f || mvy != 0f || mvz != 0f) {
				float ml = len(mvx, mvy, mvz);
				if (ml > 0.12f) { // a limb that swept right through: come out over a few steps, not in one leap
					float s = 0.12f / ml;
					mvx *= s;
					mvy *= s;
					mvz *= s;
				}
				float wxx = r[0] * mvx + r[1] * mvy + r[2] * mvz, wyy = r[3] * mvx + r[4] * mvy + r[5] * mvz, wzz = r[6] * mvx + r[7] * mvy + r[8] * mvz;
				x[k] += wxx;
				y[k] += wyy;
				z[k] += wzz;
				if (rub) {
					// it rubs on what it lies on, and a push out is not a throw
					ox[k] += wxx * 0.7f + (x[k] - ox[k] - wxx) * 0.12f;
					oy[k] += wyy * 0.7f + (y[k] - oy[k] - wyy) * 0.12f;
					oz[k] += wzz * 0.7f + (z[k] - oz[k] - wzz) * 0.12f;
				}
			}
		}
	}

	/** The middle of leg {@code i} at height {@code h} (model z), or -10 where that leg isn't at that height. */
	private float legZ(ClothBody b, int i, float h) {
		float ca = legCos[i];
		if (ca < LEG_BAR) {
			return -10f;
		}
		float l = (h - b.legY[i]) / ca;
		if (l > 0.79f) {
			return -10f;
		}
		return b.legZ[i] + Math.max(0f, l) * legSin[i];
	}

	// ------------------------------------------------------------------------------------------------ what it may never be inside of

	/** {@link #around} with room for so many. */
	public ClothSolid[] room(int count) {
		if (around.length < count) {
			around = grow(around, count);
		}
		return around;
	}

	private static ClothSolid[] grow(ClothSolid[] a, int count) {
		ClothSolid[] more = java.util.Arrays.copyOf(a, count + 8);
		for (int i = a.length; i < more.length; i++) {
			more[i] = new ClothSolid();
		}
		return more;
	}

	/** The wearer's parts and what is round him, where they are at the end of this frame, in the cloth's space. */
	private void gather(ClothBody b) {
		// as far off as half a square of the drawn sheet is wide: then no edge or corner reaches through between its points
		SKIN = Math.max(0.034f, Math.min(0.05f, len(restCol(rows - 1), restRow(), 0f) * 0.27f));
		PAD = SKIN + 0.008f;
		int count = b.partCount + aroundCount;
		ClothSolid[] swap = was;
		was = will;
		will = swap;
		wasCount = touch.count;
		if (will.length < count) {
			will = grow(will, count);
		}
		touch.size(count);
		float far = fabric.length() * 1.08f + 0.1f, side = fabric.width() * (1f + fabric.flare()) * 0.5f;
		far = (float) Math.sqrt(far * far + side * side);
		for (int i = 0; i < count; i++) {
			ClothSolid w = will[i];
			if (i < b.partCount) {
				ClothSolid p = b.parts[i];
				w.set(p);
				float a = p.c[0] - rootMx, c = p.c[1] - rootMy, e = p.c[2] - rootMz;
				w.c[0] = r[0] * a + r[1] * c + r[2] * e;
				w.c[1] = r[3] * a + r[4] * c + r[5] * e;
				w.c[2] = r[6] * a + r[7] * c + r[8] * e;
				for (int row = 0; row < 3; row++) {
					for (int col = 0; col < 3; col++) {
						w.m[row * 3 + col] = r[row * 3] * p.m[col] + r[row * 3 + 1] * p.m[3 + col] + r[row * 3 + 2] * p.m[6 + col];
					}
				}
				for (int col = 0; col < 3; col++) {
					w.behind[col] = p.m[col] * b.rot[2] + p.m[3 + col] * b.rot[5] + p.m[6 + col] * b.rot[8];
					if (i == ClothBody.HEAD) { // from under the head it is down as well as back
						w.behind[col] = (w.behind[col] + p.m[col] * b.rot[1] + p.m[3 + col] * b.rot[4] + p.m[6 + col] * b.rot[7]) * 0.71f;
					}
				}
			} else {
				w.set(around[i - b.partCount]);
			}
			ClothSolid t = touch.solids[i];
			t.set(w);
			System.arraycopy(w.behind, 0, t.behind, 0, 3);
			// a big box counts by its nearest point, not its middle
			float gx = 0f;
			for (int col = 0; col < 3; col++) {
				float l = -(w.m[col] * w.c[0] + w.m[3 + col] * w.c[1] + w.m[6 + col] * w.c[2]), o = Math.max(0f, Math.abs(l) - w.h[col]);
				gx += o * o;
			}
			t.near = gx < (far + 0.4f) * (far + 0.4f);
		}
	}

	/** Works out where each solid was a frame ago, seen from the collar: his own parts, blocks he moved past, others who moved themselves. */
	private boolean sweep;

	private void before(boolean known, float dx, float dy, float dz) {
		if (was.length < touch.count) {
			was = grow(was, touch.count);
		}
		for (int i = 0; i < touch.count; i++) {
			ClothSolid w = will[i], from = touch.solids[i];
			ClothSolid old = null;
			if (known && sweep && w.body && i < wasCount && was[i].body && was[i].id == w.id) {
				old = was[i];
			} else if (known && !w.body && w.id != 0) {
				for (int j = 0; j < wasCount; j++) {
					if (was[j].id == w.id && !was[j].body) {
						old = was[j];
						break;
					}
				}
			}
			if (old != null) {
				System.arraycopy(old.c, 0, from.c0, 0, 3);
				System.arraycopy(old.m, 0, from.m0, 0, 9);
			} else {
				System.arraycopy(w.c, 0, from.c0, 0, 3);
				System.arraycopy(w.m, 0, from.m0, 0, 9);
				if (known && !w.body) {
					from.c0[0] += dx;
					from.c0[1] += dy;
					from.c0[2] += dz;
				}
			}
		}
		// keep the start of the frame: solidsAt goes from here to "will"
		for (int i = 0; i < touch.count; i++) {
			ClothSolid from = touch.solids[i], keep = was[i];
			keep.set(will[i]);
			System.arraycopy(from.c0, 0, keep.c, 0, 3);
			System.arraycopy(from.m0, 0, keep.m, 0, 9);
		}
	}

	/** Every solid moves on to {@code t} of the way through the frame. */
	private void solidsAt(float t, boolean first) {
		for (int i = 0; i < touch.count; i++) {
			ClothSolid s = touch.solids[i], a = was[i], b = will[i];
			System.arraycopy(first ? a.c : s.c, 0, s.c0, 0, 3);
			System.arraycopy(first ? a.m : s.m, 0, s.m0, 0, 9);
			if (t >= 1f) {
				System.arraycopy(b.c, 0, s.c, 0, 3);
				System.arraycopy(b.m, 0, s.m, 0, 9);
				continue;
			}
			for (int j = 0; j < 3; j++) {
				s.c[j] = lerp(t, a.c[j], b.c[j]);
			}
			for (int j = 0; j < 3; j++) {
				float p = lerp(t, a.m[j], b.m[j]), q = lerp(t, a.m[3 + j], b.m[3 + j]), e = lerp(t, a.m[6 + j], b.m[6 + j]), l = len(p, q, e);
				l = l < 1e-3f ? 1f : 1f / l;
				s.m[j] = p * l;
				s.m[3 + j] = q * l;
				s.m[6 + j] = e * l;
			}
		}
	}

	/** The collar itself gives way to a raised shoulder (back) and to a head thrown back (down the spine), smoothly. */
	private void clearPins(ClothBody b, float dt) {
		float ease = 1f - (float) Math.exp(-dt / 0.02f);
		for (int c = 0; c < cols; c++) {
			int i = c * 3;
			float back = 0f, down = 0f;
			while (back < 0.2f && blocked(b, i, back, 0.6f, 2)) {
				back += 0.01f;
			}
			while (down < 0.55f && blocked(b, i, back, down, 1)) {
				down += 0.01f;
			}
			give[c * 2] = back;
			give[c * 2 + 1] = down;
		}
		// the cloth beside it comes along, so the collar bends instead of tearing
		float slope = restCol(0) * 0.6f;
		for (int c = 1; c < cols; c++) {
			give[c * 2] = Math.max(give[c * 2], give[c * 2 - 2] - slope);
			give[c * 2 + 1] = Math.max(give[c * 2 + 1], give[c * 2 - 1] - slope);
		}
		for (int c = cols - 2; c >= 0; c--) {
			give[c * 2] = Math.max(give[c * 2], give[c * 2 + 2] - slope);
			give[c * 2 + 1] = Math.max(give[c * 2 + 1], give[c * 2 + 3] - slope);
		}
		for (int c = 0; c < cols; c++) {
			int i = c * 3;
			pinOff[c * 2] += (give[c * 2] - pinOff[c * 2]) * ease;
			pinOff[c * 2 + 1] += (give[c * 2 + 1] - pinOff[c * 2 + 1]) * ease;
			float back = pinOff[c * 2], down = pinOff[c * 2 + 1];
			for (int j = 0; j < 3; j++) {
				pinB[i + j] += b.rot[j * 3 + 2] * back + b.rot[j * 3 + 1] * down;
			}
		}
	}

	/** Whether the pin would be inside his head ({@code what} 1) or an arm or the torso (2) there; {@code down} counts for the head only. */
	private boolean blocked(ClothBody b, float px, float py, float pz, int what) {
		for (int k = 0; k < Math.min(b.partCount, 4); k++) {
			if ((k == ClothBody.HEAD) == (what == 1) && b.parts[k].depth(px, py, pz) > -SKIN) {
				return true;
			}
		}
		return false;
	}

	private boolean blocked(ClothBody b, int i, float back, float down, int what) {
		float d = what == 1 ? down : 0f;
		return blocked(b, pinB[i] + b.rot[2] * back + b.rot[1] * d, pinB[i + 1] + b.rot[5] * back + b.rot[4] * d, pinB[i + 2] + b.rot[8] * back + b.rot[7] * d, what);
	}

	/** Finds the solids near the cloth as it is now and as it was a step ago. */
	private void cull(float more) {
		float x0 = 1e9f, y0 = 1e9f, z0 = 1e9f, x1 = -1e9f, y1 = -1e9f, z1 = -1e9f;
		for (int k = 0; k < n; k++) {
			x0 = Math.min(x0, Math.min(x[k], bx[k]));
			y0 = Math.min(y0, Math.min(y[k], by[k]));
			z0 = Math.min(z0, Math.min(z[k], bz[k]));
			x1 = Math.max(x1, Math.max(x[k], bx[k]));
			y1 = Math.max(y1, Math.max(y[k], by[k]));
			z1 = Math.max(z1, Math.max(z[k], bz[k]));
		}
		touch.cull(x0 - more, y0 - more, z0 - more, x1 + more, y1 + more, z1 + more, 0.08f);
	}

	/** Every point out of everything solid; it slides along what it touches. */
	private void hard() {
		float dn = restRow();
		for (int k = cols; k < n; k++) {
			int c = k % cols;
			float px = x[k], py = y[k], pz = z[k];
			if (!touch.resolve(px, py, pz, bx[k], by[k], bz[k], true, PAD, x[c], y[c], z[c], dn * (k / cols))) {
				continue;
			}
			float dx = touch.x - px, dy = touch.y - py, dz = touch.z - pz, l = len(dx, dy, dz);
			x[k] = touch.x;
			y[k] = touch.y;
			z[k] = touch.z;
			if (l < 1e-7f) {
				continue;
			}
			dx /= l;
			dy /= l;
			dz /= l;
			// what is left of its movement: along the surface, a little rubbed off, never a throw
			float rx = px - ox[k] - touch.mx, ry = py - oy[k] - touch.my, rz = pz - oz[k] - touch.mz, vn = Math.min(0f, rx * dx + ry * dy + rz * dz);
			ox[k] = x[k] - ((rx - dx * vn) * 0.88f + touch.mx);
			oy[k] = y[k] - ((ry - dy * vn) * 0.88f + touch.my);
			oz[k] = z[k] - ((rz - dz * vn) * 0.88f + touch.mz);
		}
	}

	/**
	 * Cloth that ended up on two sides of something (an arm swung through it, his head) is drawn far out between two neighbours. From
	 * the collar down and from the middle out, such a point comes back to the side its neighbour is on.
	 */
	private void mend() {
		float dn = restRow();
		int mid = cols / 2;
		for (int i = 1; i < rows; i++) {
			float w = restCol(i);
			for (int j = 0; j < cols; j++) {
				int c = (j & 1) == 0 ? mid + j / 2 : mid - 1 - j / 2;
				if (c < 0 || c >= cols) {
					continue;
				}
				int k = i * cols + c, side = c == mid ? k : c > mid ? k - 1 : k + 1;
				boolean moved = toward(k, k - cols, dn);
				if (side != k) {
					moved |= toward(k, side, w);
				}
				if (moved && touch.resolve(x[k], y[k], z[k], 0f, 0f, 0f, false, PAD, x[c], y[c], z[c], 0f)) {
					boolean far = len(touch.x - x[k], touch.y - y[k], touch.z - z[k]) > 0.14f; // no room beside its neighbour: squashed against it
					x[k] = far ? x[k - cols] : touch.x;
					y[k] = far ? y[k - cols] : touch.y;
					z[k] = far ? z[k - cols] : touch.z;
				}
				if (moved) { // it was moved, not thrown
					ox[k] = x[k];
					oy[k] = y[k];
					oz[k] = z[k];
				}
			}
		}
	}

	private boolean toward(int k, int to, float rest) {
		float dx = x[k] - x[to], dy = y[k] - y[to], dz = z[k] - z[to], d = len(dx, dy, dz);
		if (d < rest * TORN) {
			return false;
		}
		float s = rest * 1.15f / d;
		x[k] = x[to] + dx * s;
		y[k] = y[to] + dy * s;
		z[k] = z[to] + dz * s;
		return true;
	}

	private static final float TORN = 1.5f;

	/** The middles of the squares and of their sides: nothing pokes through between the points. */
	private void between() {
		for (int i = 1; i < rows; i++) {
			for (int c = 0; c < cols; c++) {
				int k = i * cols + c;
				middle(k, k - cols, k, k - cols);
				if (c > 0) {
					middle(k, k - 1, k, k - 1);
					middle(k, k - 1, k - cols, k - cols - 1);
				}
			}
		}
	}

	private void middle(int a, int b, int c, int d) {
		float px = (x[a] + x[b] + x[c] + x[d]) * 0.25f, py = (y[a] + y[b] + y[c] + y[d]) * 0.25f, pz = (z[a] + z[b] + z[c] + z[d]) * 0.25f;
		if (!touch.resolve(px, py, pz, px, py, pz, false, PAD, x[a % cols], y[a % cols], z[a % cols], 0f)) {
			return;
		}
		float dx = touch.x - px, dy = touch.y - py, dz = touch.z - pz;
		nudge(a, dx, dy, dz);
		nudge(b, dx, dy, dz);
		if (c != a) {
			nudge(c, dx, dy, dz);
		}
		if (d != b) {
			nudge(d, dx, dy, dz);
		}
	}

	private void nudge(int k, float dx, float dy, float dz) {
		if (k < cols) {
			return;
		}
		x[k] += dx;
		y[k] += dy;
		z[k] += dz;
		ox[k] += dx * 0.9f;
		oy[k] += dy * 0.9f;
		oz[k] += dz * 0.9f;
	}

	/** Its own folds keep apart: points that are not neighbours stay a little way from each other. */
	private void apart() {
		float want = Math.min(0.055f, Math.min(restRow(), restCol(0)) * 0.8f), w2 = want * want;
		for (int a = cols; a < n; a++) {
			int ra = a / cols, ca = a % cols;
			float px = x[a], py = y[a], pz = z[a];
			for (int b = a + 3; b < n; b++) {
				float dx = x[b] - px;
				if (dx > want || dx < -want) {
					continue;
				}
				float dy = y[b] - py, dz = z[b] - pz, d2 = dx * dx + dy * dy + dz * dz;
				if (d2 >= w2 || d2 < 1e-10f || b / cols - ra < 3 && Math.abs(b % cols - ca) < 3) {
					continue;
				}
				float d = (float) Math.sqrt(d2), s = (want - d) / d * 0.25f;
				dx *= s;
				dy *= s;
				dz *= s;
				nudge(a, -dx, -dy, -dz);
				nudge(b, dx, dy, dz);
				px = x[a];
				py = y[a];
				pz = z[a];
			}
		}
	}

	/** The sheet that is drawn: the cloth's curve through twice as many points, each of them outside everything solid as it is drawn now. */
	private void skin() {
		int w = fineCols, tall = fineRows;
		for (int i = 0; i < rows; i++) {
			int from = i * cols, to = i * 2 * w;
			for (int c = 0; c < cols; c++) {
				fx[to + c * 2] = x[from + c];
				fy[to + c * 2] = y[from + c];
				fz[to + c * 2] = z[from + c];
			}
			for (int c = 1; c < w; c += 2) {
				halfway(to + c, 1, c > 1, c < w - 2);
			}
		}
		for (int i = 1; i < tall; i += 2) {
			for (int c = 0; c < w; c++) {
				halfway(i * w + c, w, i > 1, i < tall - 2);
			}
		}
		System.arraycopy(x, 0, bx, 0, n);
		System.arraycopy(y, 0, by, 0, n);
		System.arraycopy(z, 0, bz, 0, n);
		cull(0.6f); // it may be pushed that far yet
		push(w * tall);
	}

	private void halfway(int k, int by, boolean before, boolean after) {
		int a = k - by, b = k + by, p = before ? a - 2 * by : a, q = after ? b + 2 * by : b;
		fx[k] = (fx[a] + fx[b]) * 0.5625f - (fx[p] + fx[q]) * 0.0625f;
		fy[k] = (fy[a] + fy[b]) * 0.5625f - (fy[p] + fy[q]) * 0.0625f;
		fz[k] = (fz[a] + fz[b]) * 0.5625f - (fz[p] + fz[q]) * 0.0625f;
	}

	/** Has the last word on the drawn sheet (in the cloth's space): points, then the squares between them. */
	private void push(int m) {
		java.util.Arrays.fill(hidden, false);
		hiddenCount = 0;
		int w = fineCols;
		float wide = restCol(rows - 1) * 0.5f * 1.2f, tall = restRow() * 0.5f * 1.2f;
		wide *= wide;
		tall *= tall;
		java.util.Arrays.fill(moved, 0, m, 0);
		java.util.Arrays.fill(doubt, 0, m, false);
		boolean flat = false;
		for (int round = 0; round < ROUNDS; round++) {
			// only what moved since it was last looked at can have got into anything
			int since = round * 2 - 2;
			for (int k = 0; k < m; k++) {
				if (moved[k] < since) {
					continue;
				}
				touch.pressed = false;
				if (touch.resolve(fx[k], fy[k], fz[k], 0f, 0f, 0f, false, SKIN, x[k % w / 2], y[k % w / 2], z[k % w / 2], 0f)) {
					if (len(touch.x - fx[k], touch.y - fy[k], touch.z - fz[k]) > 0.14f && beside(k, w, m)) {
						moved[k] = round * 2;
						doubt[k] = flat = true;
						continue;
					}
					fx[k] = touch.x;
					fy[k] = touch.y;
					fz[k] = touch.z;
					moved[k] = round * 2;
				}
				doubt[k] = touch.pressed;
				flat |= touch.pressed;
			}
			boolean again = false, wild = false;
			for (int i = 1; i < fineRows; i++) {
				for (int c = 1; c < w; c++) {
					int d = i * w + c, b = d - w;
					// a square of its proper size is clear when its corners are; one drawn out over something needs a closer look
					boolean drawn = apart2(d, d - 1) > wide || apart2(b, b - 1) > wide || apart2(d, b) > tall || apart2(d - 1, b - 1) > tall;
					wild |= drawn && (apart2(d, b - 1) > (wide + tall) * 1.4f || apart2(d - 1, b) > (wide + tall) * 1.4f);
					if (moved[d] <= since && moved[d - 1] <= since && moved[b] <= since && moved[b - 1] <= since && round > 0) {
						continue;
					}
					int cuts = drawn ? 4 : 2;
					boolean hit = false;
					for (int p = drawn ? 0 : 1; p <= (drawn ? cuts : 1); p++) {
						for (int q = drawn ? 0 : 1; q <= (drawn ? cuts : 1); q++) {
							hit |= square(b - 1, b, d - 1, d, (float) p / cuts, (float) q / cuts, c / 2);
						}
					}
					if (hit) {
						again = true;
						moved[d] = moved[d - 1] = moved[b] = moved[b - 1] = round * 2 + 1;
						if (round == ROUNDS - 1) {
							doubt[d] = doubt[d - 1] = doubt[b] = doubt[b - 1] = true;
						}
					}
				}
			}
			if (!again) {
				if (wild || flat) {
					hide(flat);
				}
				return;
			}
		}
		hide(true);
	}

	/** Caught in a pocket (between head, shoulder and back, say) with every way out a long one: it is squashed against the nearest neighbour that has room. */
	private boolean beside(int k, int w, int m) {
		int c = k % w, best = -1;
		float least = 0.2f * 0.2f;
		for (int j = 0; j < 8; j++) {
			int dc = j < 3 ? -1 : j < 5 ? 0 : 1, di = j < 3 ? j - 1 : j < 5 ? j * 2 - 7 : j - 6, o = k + di * w + dc;
			if (c + dc < 0 || c + dc >= w || o < 0 || o >= m) {
				continue;
			}
			float d = apart2(k, o);
			if (d < least && !touch.any(fx[o], fy[o], fz[o], SKIN * 0.5f)) {
				least = d;
				best = o;
			}
		}
		if (best < 0) {
			return false;
		}
		fx[k] = fx[best];
		fy[k] = fy[best];
		fz[k] = fz[best];
		return true;
	}

	private static final int ROUNDS = 7;
	/** Per point of the drawn sheet: the pass that last moved it, and whether it may still be inside something. */
	private final int[] moved;
	private final boolean[] doubt;

	/** The rounds ran out: whatever is still inside something is hidden for this frame. */
	private void hide(boolean all) {
		int w = fineCols;
		float most = (restCol(rows - 1) * restCol(rows - 1) + restRow() * restRow()) * 0.25f * 1.44f * 1.4f;
		for (int i = 1; i < fineRows; i++) {
			for (int c = 1; c < w; c++) {
				int d = i * w + c, b = d - w;
				boolean wild = apart2(d, b - 1) > most || apart2(d - 1, b) > most;
				if (!wild && !(all && (doubt[d] || doubt[d - 1] || doubt[b] || doubt[b - 1]))) {
					continue;
				}
				int cuts = wild ? 12 : 3;
				hidden[d] = apart2(d, b - 1) > most * 5f || apart2(d - 1, b) > most * 5f; // torn between two places
				if (hidden[d]) {
					hiddenCount++;
				}
				for (int j = 0; j < (cuts + 1) * (cuts + 1) && !hidden[d]; j++) {
					float s = (float) (j % (cuts + 1)) / cuts, t = (float) (j / (cuts + 1)) / cuts, wa = (1f - s) * (1f - t), wb = s * (1f - t), wc = (1f - s) * t, wd = s * t;
					float px = fx[b - 1] * wa + fx[b] * wb + fx[d - 1] * wc + fx[d] * wd, py = fy[b - 1] * wa + fy[b] * wb + fy[d - 1] * wc + fy[d] * wd,
							pz = fz[b - 1] * wa + fz[b] * wb + fz[d - 1] * wc + fz[d] * wd;
					hidden[d] = touch.any(px, py, pz, -0.006f);
					if (hidden[d] && touch.him(px, py, pz, -0.006f)) {
						hiddenCount++;
					}
				}
			}
		}
	}

	private float apart2(int a, int b) {
		float dx = fx[a] - fx[b], dy = fy[a] - fy[b], dz = fz[a] - fz[b];
		return dx * dx + dy * dy + dz * dz;
	}

	/** One spot on a square of the drawn sheet: if it is inside something the corners move, the nearest most, until the spot is out. */
	private boolean square(int a, int b, int c, int d, float s, float t, int pin) {
		float wa = (1f - s) * (1f - t), wb = s * (1f - t), wc = (1f - s) * t, wd = s * t;
		float px = fx[a] * wa + fx[b] * wb + fx[c] * wc + fx[d] * wd, py = fy[a] * wa + fy[b] * wb + fy[c] * wc + fy[d] * wd, pz = fz[a] * wa + fz[b] * wb + fz[c] * wc + fz[d] * wd;
		if (!touch.resolve(px, py, pz, 0f, 0f, 0f, false, 0.012f, x[pin], y[pin], z[pin], 0f)) {
			return false;
		}
		float k = 1.05f / (wa * wa + wb * wb + wc * wc + wd * wd), dx = (touch.x - px) * k, dy = (touch.y - py) * k, dz = (touch.z - pz) * k, far = len(dx, dy, dz);
		if (far > 0.1f) { // a little at a time: nothing is thrown about
			dx *= 0.1f / far;
			dy *= 0.1f / far;
			dz *= 0.1f / far;
		}
		fx[a] += dx * wa;
		fy[a] += dy * wa;
		fz[a] += dz * wa;
		fx[b] += dx * wb;
		fy[b] += dy * wb;
		fz[b] += dz * wb;
		fx[c] += dx * wc;
		fy[c] += dy * wc;
		fz[c] += dz * wc;
		fx[d] += dx * wd;
		fy[d] += dy * wd;
		fz[d] += dz * wd;
		return true;
	}

	/** The drawn sheet's normals, then all of it into model space. */
	private void toModel() {
		int w = fineCols, m = w * fineRows;
		for (int k = 0; k < m; k++) {
			int c = k % w, l = c > 0 ? k - 1 : k, rr = c < w - 1 ? k + 1 : k, u = k >= w ? k - w : k, d = k + w < m ? k + w : k;
			float ax = fx[rr] - fx[l], ay = fy[rr] - fy[l], az = fz[rr] - fz[l], ex = fx[d] - fx[u], ey = fy[d] - fy[u], ez = fz[d] - fz[u];
			float a = ay * ez - az * ey, b = az * ex - ax * ez, e = ax * ey - ay * ex, s = len(a, b, e);
			s = s < 1e-9f ? 0f : 1f / s;
			a *= s;
			b *= s;
			e *= s;
			fnx[k] = r[0] * a + r[3] * b + r[6] * e;
			fny[k] = r[1] * a + r[4] * b + r[7] * e;
			fnz[k] = r[2] * a + r[5] * b + r[8] * e;
		}
		for (int k = 0; k < m; k++) {
			float a = fx[k], b = fy[k], c = fz[k];
			fx[k] = r[0] * a + r[3] * b + r[6] * c + rootMx;
			fy[k] = r[1] * a + r[4] * b + r[7] * c + rootMy;
			fz[k] = r[2] * a + r[5] * b + r[8] * c + rootMz;
		}
	}

	/** Another shape he holds it in (model space, one point per cloth point): made fine and kept out of everything the same way. */
	public void moulded(float[] sx, float[] sy, float[] sz) {
		System.arraycopy(x, 0, ox, 0, n); // (what it was a step ago is set afresh at the next step)
		System.arraycopy(y, 0, oy, 0, n);
		System.arraycopy(z, 0, oz, 0, n);
		for (int k = 0; k < n; k++) {
			setModel(k, sx[k], sy[k], sz[k]);
		}
		skin();
		toModel();
		System.arraycopy(ox, 0, x, 0, n);
		System.arraycopy(oy, 0, y, 0, n);
		System.arraycopy(oz, 0, z, 0, n);
	}

	/** The deepest any part of the drawn sheet is inside a solid (its true size), for tests: [him, everything else], then which solid each was, then the row and column of each. */
	public float[] deepest(int cuts) {
		float[] out = new float[8];
		int w = fineCols;
		for (int i = 1; i < fineRows; i++) {
			for (int c = 1; c < w; c++) {
				int d = i * w + c, b = d - w;
				if (hidden[d]) {
					continue;
				}
				for (int p = 0; p <= cuts; p++) {
					for (int q = 0; q <= cuts; q++) {
						float s = (float) p / cuts, t = (float) q / cuts;
						float mxx = lerp(t, lerp(s, fx[b - 1], fx[b]), lerp(s, fx[d - 1], fx[d])), myy = lerp(t, lerp(s, fy[b - 1], fy[b]), lerp(s, fy[d - 1], fy[d])),
								mzz = lerp(t, lerp(s, fz[b - 1], fz[b]), lerp(s, fz[d - 1], fz[d]));
						float a = mxx - rootMx, e = myy - rootMy, g = mzz - rootMz;
						float wxx = r[0] * a + r[1] * e + r[2] * g, wyy = r[3] * a + r[4] * e + r[5] * g, wzz = r[6] * a + r[7] * e + r[8] * g;
						boolean flat = touch.him(wxx, wyy, wzz, 0.07f); // lying on a part of him that is in the wall itself: no room at all
						for (int k = 0; k < touch.count; k++) {
							float[] lo = touch.solids[k].lo, hi = touch.solids[k].hi;
							if (touch.solids[k].near && wxx > lo[0] && wxx < hi[0] && wyy > lo[1] && wyy < hi[1] && wzz > lo[2] && wzz < hi[2] && (touch.solids[k].body || !flat)) {
								int o = touch.solids[k].body ? 0 : 1;
								float deep = touch.solids[k].depth(wxx, wyy, wzz);
								if (deep > out[o]) {
									out[o] = deep;
									out[2 + o] = k;
									out[4 + o * 2] = i;
									out[5 + o * 2] = c;
								}
							}
						}
					}
				}
			}
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the result

	/** The finished points and normals in model space. */
	private void finish() {
		normals();
		for (int k = 0; k < n; k++) {
			float a = x[k], b = y[k], c = z[k];
			mx[k] = r[0] * a + r[3] * b + r[6] * c + rootMx;
			my[k] = r[1] * a + r[4] * b + r[7] * c + rootMy;
			mz[k] = r[2] * a + r[5] * b + r[8] * c + rootMz;
			a = nx[k];
			b = ny[k];
			c = nz[k];
			mnx[k] = r[0] * a + r[3] * b + r[6] * c;
			mny[k] = r[1] * a + r[4] * b + r[7] * c;
			mnz[k] = r[2] * a + r[5] * b + r[8] * c;
		}
		skin();
		toModel();
	}

	/** A shove in world axes (blocks a second), strongest at the hem: a hit, a swing. */
	public void kick(float a, float b, float c) {
		for (int i = 1; i < rows; i++) {
			float s = i / (rows - 1f);
			for (int k = i * cols; k < (i + 1) * cols; k++) {
				vx[k] += a * s;
				vy[k] += b * s;
				vz[k] += c * s;
			}
		}
	}

	/** Takes over another cloth's shape and movement (a change of detail with distance). */
	public void take(ClothSim o) {
		if (!o.started) {
			return;
		}
		for (int i = 0; i < rows; i++) {
			for (int c = 0; c < cols; c++) {
				float fr = i * (o.rows - 1f) / (rows - 1f), fc = c * (o.cols - 1f) / (cols - 1f);
				int r0 = Math.min(o.rows - 2, (int) fr), c0 = Math.min(o.cols - 2, (int) fc);
				fr -= r0;
				fc -= c0;
				int a = r0 * o.cols + c0, k = i * cols + c;
				x[k] = mix(o.x, a, o.cols, fr, fc);
				y[k] = mix(o.y, a, o.cols, fr, fc);
				z[k] = mix(o.z, a, o.cols, fr, fc);
				vx[k] = mix(o.vx, a, o.cols, fr, fc);
				vy[k] = mix(o.vy, a, o.cols, fr, fc);
				vz[k] = mix(o.vz, a, o.cols, fr, fc);
			}
		}
		for (int c = 0; c < cols; c++) {
			float fc = c * (o.cols - 1f) / (cols - 1f);
			int c0 = Math.min(o.cols - 2, (int) fc);
			for (int j = 0; j < 3; j++) {
				pinA[c * 3 + j] = lerp(fc - c0, o.pinA[c0 * 3 + j], o.pinA[c0 * 3 + 3 + j]);
			}
		}
		copy(o.q, q);
		toMatrix(q, r);
		rootMx = o.rootMx;
		rootMy = o.rootMy;
		rootMz = o.rootMz;
		wx = o.wx;
		wy = o.wy;
		wz = o.wz;
		velX = o.velX;
		velY = o.velY;
		velZ = o.velZ;
		ripple = o.ripple;
		clock = o.clock;
		shown = o.shown;
		started = true;
		finish();
	}

	private static float mix(float[] v, int a, int w, float fr, float fc) {
		return lerp(fr, lerp(fc, v[a], v[a + 1]), lerp(fc, v[a + w], v[a + w + 1]));
	}

	/** Every point is a real number within reach of the collar. */
	public boolean finite() {
		float s = 0f;
		for (int k = 0; k < n; k++) {
			s += Math.abs(x[k]) + Math.abs(y[k]) + Math.abs(z[k]) + Math.abs(vx[k]) + Math.abs(vy[k]) + Math.abs(vz[k]);
		}
		return s < n * 200f; // false for NaN too
	}

	/** The longest any column is against its rest length (1 = exactly), for tests. */
	public float stretch() {
		float worst = 0f;
		for (int c = 0; c < cols; c++) {
			float l = 0f;
			for (int i = 1; i < rows; i++) {
				int k = i * cols + c;
				l += len(x[k] - x[k - cols], y[k] - y[k - cols], z[k] - z[k - cols]);
			}
			worst = Math.max(worst, l / (restRow() * (rows - 1)));
		}
		return worst;
	}

	/** The fastest point against the wearer, blocks a second, for tests. */
	public float speed() {
		float worst = 0f;
		for (int k = cols; k < n; k++) {
			worst = Math.max(worst, len(vx[k], vy[k], vz[k]));
		}
		return worst;
	}

	// ------------------------------------------------------------------------------------------------ sums

	private static float len(float a, float b, float c) {
		return (float) Math.sqrt(a * a + b * b + c * c);
	}

	private static float lerp(float t, float a, float b) {
		return a + (b - a) * t;
	}

	/** Smooth wandering noise, about -1..1. */
	private static float noise(float a, float b) {
		int i = floor(a), j = floor(b);
		float u = a - i, v = b - j;
		u = u * u * (3f - 2f * u);
		v = v * v * (3f - 2f * v);
		return lerp(v, lerp(u, hash(i, j), hash(i + 1, j)), lerp(u, hash(i, j + 1), hash(i + 1, j + 1)));
	}

	private static int floor(float f) {
		int i = (int) f;
		return f < i ? i - 1 : i;
	}

	private static float hash(int i, int j) {
		int h = i * 374761393 + j * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 32767.5f - 1f;
	}

	private static void copy(float[] from, float[] to) {
		System.arraycopy(from, 0, to, 0, 4);
	}

	private static float angleBetween(float[] a, float[] b) {
		float d = Math.abs(a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]);
		return d >= 1f ? 0f : 2f * (float) Math.acos(d);
	}

	private static void nlerp(float[] a, float[] b, float t, float[] out) {
		float d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3], s = d < 0f ? -1f : 1f, l = 0f;
		for (int i = 0; i < 4; i++) {
			out[i] = a[i] * s * (1f - t) + b[i] * t;
			l += out[i] * out[i];
		}
		l = l < 1e-9f ? 0f : 1f / (float) Math.sqrt(l);
		for (int i = 0; i < 4; i++) {
			out[i] *= l;
		}
	}

	/** Turns the whole cloth {@code part} of the way from {@code a} to {@code b}, and {@code a} with it. */
	private void carry(float[] a, float[] b, float part) {
		float[] to = qc, m0 = ma, m1 = mb;
		nlerp(a, b, part, to);
		toMatrix(a, m0);
		toMatrix(to, m1);
		for (int k = 0; k < n; k++) {
			turn(m0, m1, x, y, z, k);
			turn(m0, m1, vx, vy, vz, k);
		}
		copy(to, a);
	}

	private static void turn(float[] m0, float[] m1, float[] px, float[] py, float[] pz, int k) {
		float a = px[k], b = py[k], c = pz[k];
		float lx = m0[0] * a + m0[3] * b + m0[6] * c, ly = m0[1] * a + m0[4] * b + m0[7] * c, lz = m0[2] * a + m0[5] * b + m0[8] * c;
		px[k] = m1[0] * lx + m1[1] * ly + m1[2] * lz;
		py[k] = m1[3] * lx + m1[4] * ly + m1[5] * lz;
		pz[k] = m1[6] * lx + m1[7] * ly + m1[8] * lz;
	}

	private static void toMatrix(float[] q, float[] m) {
		float a = q[0], b = q[1], c = q[2], w = q[3];
		m[0] = 1 - 2 * (b * b + c * c);
		m[1] = 2 * (a * b - c * w);
		m[2] = 2 * (a * c + b * w);
		m[3] = 2 * (a * b + c * w);
		m[4] = 1 - 2 * (a * a + c * c);
		m[5] = 2 * (b * c - a * w);
		m[6] = 2 * (a * c - b * w);
		m[7] = 2 * (b * c + a * w);
		m[8] = 1 - 2 * (a * a + b * b);
	}

	/** Row major rotation matrix to quaternion (x, y, z, w). */
	private static void toQuat(float[] m, float[] q) {
		float tr = m[0] + m[4] + m[8];
		if (tr > 0f) {
			float s = (float) Math.sqrt(tr + 1f) * 2f;
			q[3] = s / 4f;
			q[0] = (m[7] - m[5]) / s;
			q[1] = (m[2] - m[6]) / s;
			q[2] = (m[3] - m[1]) / s;
		} else if (m[0] > m[4] && m[0] > m[8]) {
			float s = (float) Math.sqrt(1f + m[0] - m[4] - m[8]) * 2f;
			q[3] = (m[7] - m[5]) / s;
			q[0] = s / 4f;
			q[1] = (m[1] + m[3]) / s;
			q[2] = (m[2] + m[6]) / s;
		} else if (m[4] > m[8]) {
			float s = (float) Math.sqrt(1f + m[4] - m[0] - m[8]) * 2f;
			q[3] = (m[2] - m[6]) / s;
			q[0] = (m[1] + m[3]) / s;
			q[1] = s / 4f;
			q[2] = (m[5] + m[7]) / s;
		} else {
			float s = (float) Math.sqrt(1f + m[8] - m[0] - m[4]) * 2f;
			q[3] = (m[3] - m[1]) / s;
			q[0] = (m[2] + m[6]) / s;
			q[1] = (m[5] + m[7]) / s;
			q[2] = s / 4f;
		}
		float l = (float) Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]);
		if (!(l > 1e-6f)) {
			Arrays.fill(q, 0f);
			q[3] = 1f;
			return;
		}
		for (int i = 0; i < 4; i++) {
			q[i] /= l;
		}
	}
}
