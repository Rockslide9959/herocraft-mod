package com.projecthero.mod.client.saiyan.aura;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * v0.18.2 (user: "the auras need to be upgraded to look better", "ssg and ssb should have a much more flame like aura that flows like
 * fire"): the Saiyan aura as real licks of flame all round the body, replacing v0.17.4's smooth shell.
 *
 * <p>Every tongue is a <b>streakline</b>: it leaves one spot on the body, and each point along it is the bit of fire that left that
 * spot so many ticks ago. That bit has climbed since (always up in the WORLD, whatever way the body leans), been whipped sideways,
 * and stayed behind where the body was when it left ({@link #HIST} ticks of the player's path). So running, turning and flying drag
 * the fire out behind him by themselves, and a tongue lets go of the body after a while and breaks off upward. It is drawn
 * as a strip turned to the viewer along its length, with a 16-frame painted tongue on it (aura_flames.png: they lick, split and
 * fall apart over their life) in three layers: edge, body, hot core. All edges are drawn first, then all bodies, then all cores,
 * so the tongues melt into one fire instead of stacking up as separate shapes.
 *
 * <p>The fire between the viewer and the body is faded, so the player always shows; in first person only what is at the edges of
 * the view is drawn. Far away fewer tongues burn. Everything is in camera-relative world space; no per-frame allocation. Render
 * thread only.
 */
final class SaiyanFlame {
	/** Ticks of the player's path kept (x, y, z each). */
	static final int HIST = 26;
	private static final int SEG = 6, MAX = 130;
	/** The furthest a tongue is left behind (blocks). */
	private static final float MAX_TRAIL = 5f;
	private static final int COLS = 32, ROWS = 8;
	/** The round glow's cell. */
	private static final float GU0 = (240 % COLS) / (float) COLS, GU1 = GU0 + 1f / COLS, GV0 = (240 / COLS) / (float) ROWS, GV1 = GV0 + 1f / ROWS;

	private static final float[][] PX = new float[MAX][SEG + 1], PY = new float[MAX][SEG + 1], PZ = new float[MAX][SEG + 1];
	private static final float[][] SX = new float[MAX][SEG + 1], SY = new float[MAX][SEG + 1], SZ = new float[MAX][SEG + 1], AL = new float[MAX][SEG + 1];
	private static final int[] CELL = new int[MAX];
	private static final boolean[] FLIP = new boolean[MAX];
	private static final Vector3f T = new Vector3f();

	// the body this frame (camera-relative world space): its middle line at the feet, along it, to its side, to its front; its scale
	private static float ox, oy, oz, ux, uy, uz, rx, ry, rz, fx, fy, fz, scale, upright;
	private static float tcx, tcz, lookX, lookY, lookZ, distance;
	private static double[] hist;
	private static float partial, nowX, nowY, nowZ;
	private static boolean firstPerson;

	private SaiyanFlame() {
	}

	/** Reads where the body stands from the model's matrix. {@code path} may be null (no trail). */
	static void begin(Matrix4f m, double[] path, float partialTick, boolean inFirstPerson) {
		drawn++;
		hist = path;
		partial = partialTick;
		firstPerson = inFirstPerson;
		m.transformPosition(0f, SaiyanAuraRenderer.FEET, 0f, T);
		ox = T.x;
		oy = T.y;
		oz = T.z;
		m.transformDirection(0f, -1f, 0f, T);
		scale = Math.max(0.01f, T.length() / 0.9375f);
		T.normalize();
		ux = T.x;
		uy = T.y;
		uz = T.z;
		upright = Mth.clamp(uy, 0f, 1f);
		m.transformDirection(1f, 0f, 0f, T).normalize();
		rx = T.x;
		ry = T.y;
		rz = T.z;
		m.transformDirection(0f, 0f, 1f, T).normalize();
		fx = T.x;
		fy = T.y;
		fz = T.z;
		// from the body's middle to the camera (the origin), level
		float mx = ox + ux * scale, my = oy + uy * scale, mz = oz + uz * scale, l = Mth.sqrt(mx * mx + mz * mz) + 1e-4f;
		tcx = -mx / l;
		tcz = -mz / l;
		distance = Mth.sqrt(mx * mx + my * my + mz * mz);
		Vector3f look = Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
		lookX = look.x();
		lookY = look.y();
		lookZ = look.z();
		path(0f);
		nowX = T.x;
		nowY = T.y;
		nowZ = T.z;
	}

	/** Auras drawn this frame and the one before: a crowd of Saiyans shares the fire out. */
	private static int drawn, crowd;

	static void newFrame() {
		crowd = drawn;
		drawn = 0;
	}

	/** Fewer tongues further off, and fewer each when many burn at once. */
	private static float detail() {
		float far = distance < 12f ? 1f : distance > 48f ? 0.25f : 1f - 0.75f * (distance - 12f) / 36f;
		return Math.max(0.2f, crowd > 3 ? far * Mth.sqrt(3f / crowd) : far);
	}

	/** Where the player was {@code age} ticks ago, relative to the newest tick, into {@link #T}. */
	private static void path(float age) {
		if (hist == null) {
			T.set(0f, 0f, 0f);
			return;
		}
		float f = Mth.clamp(age + 1f - partial, 0f, HIST - 1.001f);
		int i = (int) f;
		float k = f - i;
		int a = i * 3, b = a + 3;
		T.set((float) (hist[a] + (hist[b] - hist[a]) * k - hist[0]), (float) (hist[a + 1] + (hist[b + 1] - hist[a + 1]) * k - hist[1]),
				(float) (hist[a + 2] + (hist[b + 2] - hist[a + 2]) * k - hist[2]));
	}

	/**
	 * The bit of fire that left the body {@code age} ticks ago, at {@code ang} round it and {@code h0} blocks up it, into {@link #T}.
	 * {@code out}: how far off the body it stands.
	 */
	private static void point(SaiyanAuraStyle s, float size, float time, float ang, float h0, float age, float out, float seedPh) {
		float born = time - age;
		path(age);
		float dx = (T.x - nowX) * 0.85f, dy = (T.y - nowY) * 0.85f, dz = (T.z - nowZ) * 0.85f;
		float lim = 1f / (1f + Mth.sqrt(dx * dx + dy * dy + dz * dz) / (MAX_TRAIL * size));
		// at speed the wind lays the fire down behind him instead of letting it climb
		float climb = s.rise() * age * (1f + 0.025f * age) * size * lim * lim;
		// how far up the whole flame this bit is now
		float v = (h0 * upright + climb) / (2.5f + 0.7f * size);
		float r = out * (0.34f + 0.3f * Mth.sin(Mth.clamp(v * 1.5f + 0.15f, 0f, 1f) * Mth.HALF_PI));
		// sweeping in over the head
		float in = Mth.clamp((v - 0.45f) / 0.75f, 0f, 1f);
		r *= 1f - s.converge() * 0.92f * in * in * (3f - 2f * in);
		// the whip: a wave frozen into the fire as it leaves the body, so it travels up with it; growing the further it gets
		float k = Math.min(age / s.span(), 1.6f);
		float w = s.sway() * size * k * (0.5f + 0.5f * k);
		float n1 = Mth.sin(born * s.whip() + ang * 2f + seedPh) + 0.35f * Mth.sin(born * s.whip() * 1.9f + ang * 3f + seedPh * 1.7f);
		float n2 = 0.8f * Mth.sin(born * s.whip() * 0.8f + ang + seedPh * 2.3f) + 0.3f * Mth.sin(born * s.whip() * 1.7f + seedPh);
		float a = ang + 0.25f * Mth.sin(time * 0.04f);
		float c = Mth.cos(a), sn = Mth.sin(a);
		float side = r * c - sn * w * n1 + c * w * n2, front = r * sn * 0.82f + c * w * n1 + sn * w * n2;
		T.set(ox + (ux * h0 + rx * side + fx * front) * scale + dx * lim, oy + (uy * h0 + ry * side + fy * front + climb) * scale + dy * lim,
				oz + (uz * h0 + rz * side + fz * front) * scale + dz * lim);
	}

	/** How much of a point shows: little over the body (seen from outside), nothing near or in front of the eyes (first person). */
	private static float seen(float x, float y, float z) {
		if (firstPerson) {
			float d = Mth.sqrt(x * x + y * y + z * z) + 1e-4f;
			float dot = (x * lookX + y * lookY + z * lookZ) / d;
			return smooth(0.55f, 1.05f, d) * (1f - smooth(0.56f, 0.83f, dot)) * (1f - smooth(0f, 0.6f, y)) * 0.6f;
		}
		float qx = x - ox - ux * scale, qz = z - oz - uz * scale;
		float near = qx * tcx + qz * tcz;
		if (near < -0.05f) {
			return 1f;
		}
		float side = Math.abs(-qx * tcz + qz * tcx) / scale;
		float above = (y - oy) / scale;
		return 1f - 0.97f * (1f - smooth(0.3f, 0.62f, side)) * (1f - smooth(1.9f, 2.5f, above)) * smooth(-0.05f, 0.15f, near);
	}

	static float smooth(float a, float b, float x) {
		float t = Mth.clamp((x - a) / (b - a), 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	private static float hash(long s) {
		return SaiyanAuraRenderer.hash(s);
	}

	/**
	 * One flame.
	 *
	 * @param power    how fiercely it burns (idle about 0.6, charging 1, a transformation a little over)
	 * @param strength 0 to 1, fading the whole flame in or out
	 * @param girth    stands this much wider than usual (the outer one of two flames)
	 * @param daylight 0 to 1
	 */
	static void draw(MultiBufferSource buffers, SaiyanAuraStyle s, float time, long seed, float power, float strength, float girth, float daylight) {
		if (strength < 0.02f || power < 0.02f) {
			return;
		}
		float size = 0.8f + 0.32f * power, detail = detail();
		if (firstPerson) {
			// he stands inside it: finer licks burning a step further out, so they rise at the edges of the view
			detail *= 1.6f;
			girth *= 1.9f;
		}
		int n = Math.min(MAX, Math.round(s.count() * Math.min(1.25f, 0.4f + 0.6f * power) * detail));
		// what is lost in number far off is made up in width
		float fat = firstPerson ? 0.42f : 1f / Mth.sqrt(detail);
		int live = 0;
		for (int i = 0; i < n; i++) {
			long is = seed + i * 977L;
			float total = s.span() * (1.45f + 0.6f * hash(is));
			float ph = time / total + hash(is + 13);
			int cycle = Mth.floor(ph);
			ph -= cycle;
			// every life starts somewhere new, so it never repeats
			long cs = is + cycle * 7919L;
			float ang = (i + hash(cs + 3)) * 2.399963f;
			float b = hash(cs + 5);
			float from = 0.02f + 1.72f * b * (0.55f + 0.45f * b);
			float big = 0.72f + 0.56f * hash(cs + 7);
			float out = s.radius() * girth * (0.92f + 0.2f * hash(cs + 11)) * (0.85f + 0.15f * size);
			float sp = hash(cs + 17) * 1.4f;
			float age = ph * total;
			// as long as it is wide times the shape's own stretch, however fast it climbs, so a lick stays a lick and never a string
			float run = s.width() * big * size * fat * s.stretch() / (s.rise() * size * (1f + 0.05f * age));
			float headAge = age + run * 0.25f, tailAge = Math.max(0f, headAge - run);
			float fade = smooth(0f, 0.14f, ph) * (1f - smooth(0.9f, 1f, ph)) * strength;
			float w = s.width() * big * size * scale * fat * (0.55f + 0.45f * smooth(0f, 0.3f, ph));
			float any = 0f;
			float[] px = PX[live], py = PY[live], pz = PZ[live];
			for (int k = 0; k <= SEG; k++) {
				point(s, size, time, ang, from, Mth.lerp(k / (float) SEG, tailAge, headAge), out, sp);
				px[k] = T.x;
				py[k] = T.y;
				pz[k] = T.z;
				float a = fade * seen(T.x, T.y, T.z);
				AL[live][k] = a;
				any = Math.max(any, a);
			}
			if (firstPerson) {
				// close up and on its own, each lick shows or hides as one, soft at its foot and gone before it falls to bits
				any = fade * (1f - smooth(0.6f, 0.78f, ph)) * seen(px[SEG / 2], py[SEG / 2], pz[SEG / 2]);
				for (int k = 0; k <= SEG; k++) {
					AL[live][k] = any * smooth(0f, 0.5f, k / (float) SEG);
				}
			}
			if (any < 0.015f) {
				continue;
			}
			// left behind by a running body it gets squeezed short at the end: thin it to match, so it stays a lick
			float len = 0f;
			for (int k = 0; k < SEG; k++) {
				float lx = px[k + 1] - px[k], ly = py[k + 1] - py[k], lz = pz[k + 1] - pz[k];
				len += Mth.sqrt(lx * lx + ly * ly + lz * lz);
			}
			if (tailAge > 0f) {
				w = Math.min(w, len / (s.stretch() * 0.75f));
			}
			// across the strip: square to its run and to the view
			for (int k = 0; k <= SEG; k++) {
				int a = Math.max(0, k - 1), c = Math.min(SEG, k + 1);
				float tx = px[c] - px[a], ty = py[c] - py[a], tz = pz[c] - pz[a];
				float cx = ty * pz[k] - tz * py[k], cy = tz * px[k] - tx * pz[k], cz = tx * py[k] - ty * px[k];
				float l = Mth.sqrt(cx * cx + cy * cy + cz * cz);
				if (l < 1e-5f) {
					cx = l = 1f;
					cy = cz = 0f;
				}
				SX[live][k] = cx / l * w;
				SY[live][k] = cy / l * w;
				SZ[live][k] = cz / l * w;
			}
			CELL[live] = s.shapes()[(int) (hash(cs + 19) * 0.999f * s.shapes().length)] * 48 + Math.min(15, (int) (ph * 16f));
			FLIP[live] = hash(cs + 23) > 0.5f;
			live++;
		}
		VertexConsumer paint = buffers.getBuffer(SaiyanAuraRenderType.FLAME);
		layer(paint, live, 0, s.edge(), s.solid() * (0.5f + 0.2f * daylight));
		layer(paint, live, 16, s.body(), s.solid() * (0.72f + 0.14f * daylight));
		VertexConsumer light = buffers.getBuffer(SaiyanAuraRenderType.FLAME_GLOW);
		// a soft glow hanging in the fire, then the hot cores; by day additive light washes out, so less of it
		for (int i = 0; i < live; i += 2) {
			// (not on the dying ones: alone in the dark it would show as a faint patch)
			if ((CELL[i] & 15) < 8) {
				strip(light, i, GU0, GU1, GV1, s.body(), s.solid() * (0.12f - 0.08f * daylight), 1.8f);
			}
		}
		layer(light, live, 32, s.hot(), s.solid() * (0.62f - 0.12f * daylight));
		embers(light, s, time, seed + 31, Math.round(s.embers() * power * detail), size, strength, girth);
	}

	private static void layer(VertexConsumer vc, int live, int offset, int col, float alpha) {
		for (int i = 0; i < live; i++) {
			int cell = CELL[i] + offset;
			float u0 = (cell % COLS) / (float) COLS, u1 = u0 + 1f / COLS, v1 = (cell / COLS + 1) / (float) ROWS;
			strip(vc, i, FLIP[i] ? u1 : u0, FLIP[i] ? u0 : u1, v1, col, alpha, 1f);
		}
	}

	private static void strip(VertexConsumer vc, int i, float u0, float u1, float v0, int col, float alpha, float wide) {
		float[] px = PX[i], py = PY[i], pz = PZ[i], sx = SX[i], sy = SY[i], sz = SZ[i], al = AL[i];
		for (int k = 0; k < SEG; k++) {
			int j = k + 1;
			if (al[k] <= 0.004f && al[j] <= 0.004f) {
				continue;
			}
			float va = v0 - k / (float) (SEG * ROWS), vb = v0 - j / (float) (SEG * ROWS);
			vert(vc, px[k] - sx[k] * wide, py[k] - sy[k] * wide, pz[k] - sz[k] * wide, u0, va, col, al[k] * alpha);
			vert(vc, px[k] + sx[k] * wide, py[k] + sy[k] * wide, pz[k] + sz[k] * wide, u1, va, col, al[k] * alpha);
			vert(vc, px[j] + sx[j] * wide, py[j] + sy[j] * wide, pz[j] + sz[j] * wide, u1, vb, col, al[j] * alpha);
			vert(vc, px[j] - sx[j] * wide, py[j] - sy[j] * wide, pz[j] - sz[j] * wide, u0, vb, col, al[j] * alpha);
		}
	}

	/** What a format doesn't carry (the two flame types differ) is skipped. */
	private static void vert(VertexConsumer vc, float x, float y, float z, float u, float v, int rgb, float a) {
		vc.addVertex(x, y, z).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, Mth.clamp((int) (a * 255f), 0, 255)).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
	}

	/** Sparks: single bits of fire thrown further up and out than the tongues, left behind the same way. */
	private static void embers(VertexConsumer vc, SaiyanAuraStyle s, float time, long seed, int count, float size, float strength, float girth) {
		for (int i = 0; i < count; i++) {
			long is = seed + i * 41L;
			float total = 18f + 8f * hash(is);
			float ph = time / total + hash(is + 1);
			int cycle = Mth.floor(ph);
			ph -= cycle;
			long cs = is + cycle * 104729L;
			float h = hash(cs + 2);
			point(s, size, time, hash(cs + 3) * Mth.TWO_PI, 1.7f * h, ph * total * 0.95f, s.radius() * girth * (1.1f + 0.7f * ph), h * 6f);
			float x = T.x, y = T.y, z = T.z;
			float a = Mth.sin(Mth.PI * ph) * (0.6f + 0.4f * Mth.sin(time * 1.1f + i * 2.1f)) * seen(x, y, z) * strength;
			float r = (0.035f + 0.04f * hash(cs + 4)) * scale * (1f - 0.5f * ph);
			float l = Mth.sqrt(x * x + z * z) + 1e-4f;
			float ax = z / l * r, az = -x / l * r;
			vert(vc, x - ax, y - r, z - az, GU0, GV1, s.hot(), a);
			vert(vc, x + ax, y - r, z + az, GU1, GV1, s.hot(), a);
			vert(vc, x + ax, y + r, z + az, GU1, GV0, s.hot(), a);
			vert(vc, x - ax, y + r, z - az, GU0, GV0, s.hot(), a);
		}
	}

	// ---------------------------------------------------------------- lightning (Super Saiyan 2 and 3, Kaioken III)

	private static final int BOLT_SEGS = 9;

	/** {@code count} jagged arcs crawling over the aura, each alight for a few ticks and redrawn every tick, then gone. */
	static void bolts(VertexConsumer vc, float time, long seed, int count, float radius, int col, float strength) {
		long step = Mth.floor(time);
		for (int i = 0; i < count; i++) {
			long is = seed + i * 613L;
			float ph = time / (9f + 5f * hash(is)) + hash(is + 1);
			int cycle = Mth.floor(ph);
			ph -= cycle;
			if (ph > 0.5f) {
				continue;
			}
			long cs = is + cycle * 7919L;
			float a0 = hash(cs) * Mth.TWO_PI, turn = (hash(cs + 1) - 0.5f) * 3.4f;
			float h0 = 0.1f + 1.5f * hash(cs + 2), up = (hash(cs + 3) - 0.25f) * 1.8f;
			float lx = 0f, ly = 0f, lz = 0f;
			float bright = strength * (0.65f + 0.35f * hash(cs + step));
			for (int k = 0; k <= BOLT_SEGS; k++) {
				float t = k / (float) BOLT_SEGS;
				long js = cs + k * 31L + step * 101L;
				float ang = a0 + turn * t + (hash(js) - 0.5f) * 0.5f;
				float r = radius * (0.62f + 0.34f * hash(js + 1));
				float h = h0 + up * t + (hash(js + 2) - 0.5f) * 0.34f;
				float side = r * Mth.cos(ang), front = r * Mth.sin(ang) * 0.85f;
				float x = ox + (ux * h + rx * side + fx * front) * scale, y = oy + (uy * h + ry * side + fy * front) * scale,
						z = oz + (uz * h + rz * side + fz * front) * scale;
				if (k > 0) {
					float a = bright * Math.min(seen(x, y, z), seen(lx, ly, lz));
					float w = 0.016f * scale * (1f - 0.6f * Math.abs(t * 2f - 1f));
					bolt(vc, lx, ly, lz, x, y, z, w * 4.5f, col, a * 0.5f);
					bolt(vc, lx, ly, lz, x, y, z, w + 0.004f, 0xFFFFFF, a);
				}
				lx = x;
				ly = y;
				lz = z;
			}
		}
	}

	/** A line turned to the viewer: bright along its middle, soft at both sides. */
	private static void bolt(VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float w, int col, float a) {
		float tx = bx - ax, ty = by - ay, tz = bz - az;
		float cx = ty * az - tz * ay, cy = tz * ax - tx * az, cz = tx * ay - ty * ax;
		float l = Mth.sqrt(cx * cx + cy * cy + cz * cz) + 1e-5f;
		cx *= w / l;
		cy *= w / l;
		cz *= w / l;
		for (int s = -1; s <= 1; s += 2) {
			flat(vc, ax, ay, az, col, a);
			flat(vc, bx, by, bz, col, a);
			flat(vc, bx + cx * s, by + cy * s, bz + cz * s, col, 0f);
			flat(vc, ax + cx * s, ay + cy * s, az + cz * s, col, 0f);
		}
	}

	private static void flat(VertexConsumer vc, float x, float y, float z, int rgb, float a) {
		vc.addVertex(x, y, z).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, Mth.clamp((int) (a * 255f), 0, 255));
	}
}
