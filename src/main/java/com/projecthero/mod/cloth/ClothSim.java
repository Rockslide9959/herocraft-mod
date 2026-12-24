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
	/** Blocks to stay out of: min and max corners relative to the collar, model blocks, six numbers each, and which faces are open. */
	public float[] boxes = new float[0];
	public byte[] boxFaces = new byte[0];
	public int boxCount;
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
		if (!started || !(dt >= 0f) || dt > 2f || !finite()) {
			start(body, cx, cy, cz, px, py, pz, size);
			return;
		}
		if (dt < 1e-5f) {
			rootMx = cx;
			rootMy = cy;
			rootMz = cz;
			return;
		}
		// the collar's movement: wind, and a push when it changes. A jump no one could travel is a teleport: no movement at all
		double dx = px - wx, dy = py - wy, dz = pz - wz;
		wx = px;
		wy = py;
		wz = pz;
		double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
		float tx = velX, ty = velY, tz = velZ;
		if (far < Math.max(3.0, 130.0 * dt)) {
			tx = (float) (dx / dt) / size;
			ty = (float) (dy / dt) / size;
			tz = (float) (dz / dt) / size;
		}
		float ease = 1f - (float) Math.exp(-dt / 0.035f);
		float ax = (tx - velX) * ease, ay = (ty - velY) * ease, az = (tz - velZ) * ease;
		velX += ax;
		velY += ay;
		velZ += az;
		thrown *= (float) Math.exp(-dt / 0.3f);
		float kick = len(ax, ay, az), most = Math.max(0f, MAX_KICK - thrown);
		thrown += Math.min(kick, most);
		float ks = -fabric.inertia() * (kick > most ? most / kick : 1f);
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

		int steps = Math.max(1, Math.min(MAX_STEPS, (int) Math.ceil(dt / STEP - 0.15f)));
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
			substep(body, h, t, ax / steps, ay / steps, az / steps, windX, windY, windZ);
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
		float ws = windScale();
		for (int s = 0; s < 45; s++) {
			clock += STEP;
			substep(body, STEP, 1f, 0, 0, 0, airX - velX * ws, airY - velY * ws, airZ - velZ * ws);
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

	private void substep(ClothBody body, float h, float t, float ax, float ay, float az, float windX, float windY, float windZ) {
		normals();
		forces(body, h, ax, ay, az, windX, windY, windZ);
		System.arraycopy(x, 0, ox, 0, n);
		System.arraycopy(y, 0, oy, 0, n);
		System.arraycopy(z, 0, oz, 0, n);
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
			if (pass == 1) {
				blocks();
			}
			if (pass > 0) {
				solid(body, pass == 2);
			}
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
		float out = fromBelow * 0.62f;
		windX += bx * out;
		windY += by * out;
		windZ += bz * out;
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
		float flut = f.flutter() * Math.min(speed, 24f) * gust;
		float idle = limp ? 0f : f.breeze();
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
				float kd = f.drag(), ks = f.skin(), still = 0.9f, g = 1f;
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
					float lo = Math.min(b.legX[0], b.legX[1]) - 0.15f, hi = Math.max(b.legX[0], b.legX[1]) + 0.15f;
					float hd0 = b.legDepth / Math.max(0.55f, (float) Math.cos(mix < 0.5f ? b.legRot[0] : b.legRot[1]));
					float edge = Math.min(px - lo, hi - px);
					float zb = mid + hd0 - 0.05f * Math.max(0f, 1f - Math.max(0f, edge) / 0.07f), zf = mid - hd0;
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

			if (b.arms) {
				for (int i = 0; i < 2; i++) {
					float x0 = b.armA[i * 3], y0 = b.armA[i * 3 + 1], z0 = b.armA[i * 3 + 2];
					float ex = b.armB[i * 3] - x0, ey = b.armB[i * 3 + 1] - y0, ez = b.armB[i * 3 + 2] - z0;
					float gx = px - x0, gy = py - y0, gz = pz - z0;
					float along = (gx * ex + gy * ey + gz * ez) / Math.max(1e-6f, ex * ex + ey * ey + ez * ez);
					along = along < 0f ? 0f : along > 1f ? 1f : along;
					gx -= ex * along;
					gy -= ey * along;
					gz -= ez * along;
					float d2 = gx * gx + gy * gy + gz * gz, rad = b.armRadius;
					if (d2 < rad * rad && d2 > 1e-8f) {
						float d = (float) Math.sqrt(d2), s = Math.min(rad - d, 0.035f) / d;
						px += gx * s;
						py += gy * s;
						pz += gz * s;
					}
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
	private static float legZ(ClothBody b, int i, float h) {
		float ca = (float) Math.cos(b.legRot[i]);
		if (ca < 0.3f) {
			return -10f;
		}
		float l = (h - b.legY[i]) / ca;
		if (l > 0.79f) {
			return -10f;
		}
		return b.legZ[i] + Math.max(0f, l) * (float) Math.sin(b.legRot[i]);
	}

	/** Pushes points out of the blocks around the wearer, through the nearest open face. */
	private void blocks() {
		if (boxCount == 0) {
			return;
		}
		for (int k = cols; k < n; k++) {
			for (int b = 0; b < boxCount; b++) {
				int i = b * 6;
				float px = x[k], py = y[k], pz = z[k];
				if (px <= boxes[i] || px >= boxes[i + 3] || py <= boxes[i + 1] || py >= boxes[i + 4] || pz <= boxes[i + 2] || pz >= boxes[i + 5]) {
					continue;
				}
				int open = boxFaces[b];
				float best = 0.45f;
				int face = -1;
				for (int f = 0; f < 6; f++) {
					if ((open & 1 << f) == 0) {
						continue;
					}
					float p = f % 3 == 0 ? px : f % 3 == 1 ? py : pz;
					float d = f < 3 ? p - boxes[i + f] : boxes[i + f] - p;
					if (d < best) {
						best = d;
						face = f;
					}
				}
				if (face < 0) {
					continue;
				}
				float to = boxes[i + face];
				// friction on the ground and walls
				float rub = 0.35f;
				ox[k] += (px - ox[k]) * rub;
				oy[k] += (py - oy[k]) * rub;
				oz[k] += (pz - oz[k]) * rub;
				switch (face % 3) {
					case 0 -> {
						x[k] = to;
						ox[k] = to;
					}
					case 1 -> {
						y[k] = to;
						oy[k] = to;
					}
					default -> {
						z[k] = to;
						oz[k] = to;
					}
				}
			}
		}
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
