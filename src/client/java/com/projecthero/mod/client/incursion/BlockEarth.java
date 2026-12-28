package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.smooth;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;

/** v0.18.11: an Earth made of blocks, as in the approved previews: sea, land and ice, a thin layer of cloud blocks; it can be broken and burn. */
final class BlockEarth {
	/** Where a piece is pushed to, in radii, for a place {@code q} on the ball (already turned) and its own number {@code r}; false: gone. */
	interface Push {
		boolean of(Vector3f q, float r, Vector3f to);
	}

	interface Heat {
		float of(Vector3f q, float r);
	}

	/** One face of a block: its four corners, the way it looks, the place on the ball, its colour, how much it shines by itself. */
	private record Face(float[] p, int side, float x, float y, float z, float r, float g, float b, float lit, float rnd) {
	}

	private static final int[][] SIDES = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };
	private static BlockEarth ours, his;
	private final Face[] faces;

	/** Ours, or the other one with its lights. */
	static BlockEarth of(boolean other) {
		if (other) {
			return his == null ? his = new BlockEarth(44, 3, true) : his;
		}
		return ours == null ? ours = new BlockEarth(48, 1, false) : ours;
	}

	private static double n3(double x, double y, double z) {
		double k = Math.floor(z), f = z - k, u = f * f * (3 - 2 * f);
		return Mth.lerp(u, Hex.noise2(x + k * 37.7, y + k * 11.3), Hex.noise2(x + (k + 1) * 37.7, y + (k + 1) * 11.3));
	}

	private static double land(int seed, double x, double y, double z) {
		return n3(x * 1.7 + seed + 5, y * 1.7 + 9, z * 1.7 + 7) * .62 + n3(x * 4 + seed, y * 4 + 3, z * 4 + 20) * .28 + n3(x * 9 + 2, y * 9 + 3, z * 9 + 31) * .1;
	}

	private BlockEarth(int n, int seed, boolean other) {
		List<Face> out = new ArrayList<>();
		boolean[] is = new boolean[n * n * n];
		for (int i = 0; i < is.length; i++) {
			double x = (i % n + .5) / n * 2 - 1, y = (i / n / n + .5) / n * 2 - 1, z = (i / n % n + .5) / n * 2 - 1, l = Math.sqrt(x * x + y * y + z * z);
			is[i] = l < 1 && !(l > 1 - 2.2 / n && land(seed, x / l, y / l, z / l) < .5);
		}
		for (int i = 0; i < is.length; i++) {
			if (!is[i]) {
				continue;
			}
			int a = i % n, b = i / n / n, c = i / n % n;
			float x = (a + .5f) / n * 2 - 1, y = (b + .5f) / n * 2 - 1, z = (c + .5f) / n * 2 - 1, l = Mth.sqrt(x * x + y * y + z * z);
			if (l < 1 - 6f / n) {
				continue;
			}
			double u = x / l, v = y / l, w = z / l, e = land(seed, u, v, w);
			float r = hash(a, b, c), lit = 0;
			float[] col;
			if (Math.abs(v) + (r - .5) * .08 > .87) {
				col = new float[] { .8f, .85f, .9f };
			} else if (e < .5) {
				col = Hex.mix(new float[] { .012f, .07f, .24f }, new float[] { .03f, .2f, .42f }, clamp((float) (e - .36) * 7));
			} else {
				double dry = n3(u * 2.4 + 40, v * 2.4, w * 2.4 + seed) - Math.abs(v) * .3;
				col = other ? dry > .42 ? new float[] { .27f, .24f, .21f } : new float[] { .1f, .2f, .14f } : dry > .45 ? new float[] { .45f, .36f, .17f } : dry > .32 ? new float[] { .17f, .33f, .08f } : new float[] { .06f, .22f, .05f };
				if (e > .63) {
					col = new float[] { .36f, .34f, .32f };
				}
				if (other && n3(u * 6 + 3, v * 6, w * 6) > .56) {
					col = new float[] { .3f, .31f, .34f };
					if (r < .28f) {
						col = new float[] { 1, .62f, .22f };
						lit = .75f;
					}
				}
			}
			float k = .86f + .28f * r;
			for (int s = 0; s < 6; s++) {
				int p = a + SIDES[s][0], q = b + SIDES[s][1], t = c + SIDES[s][2];
				if (p < 0 || q < 0 || t < 0 || p >= n || q >= n || t >= n || !is[(q * n + t) * n + p]) {
					out.add(face(x, y, z, 1f / n, s, l, col[0] * k, col[1] * k, col[2] * k, lit, r));
				}
			}
		}
		int m = n + 6;
		boolean[] cloud = new boolean[m * m * m];
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < cloud.length; i++) {
				int a = i % m, b = i / m / m, c = i / m % m;
				float x = (a + .5f - m / 2f) / n * 2, y = (b + .5f - m / 2f) / n * 2, z = (c + .5f - m / 2f) / n * 2, l = Mth.sqrt(x * x + y * y + z * z);
				if (pass == 0) {
					double u = x / l, v = y / l, w = z / l;
					cloud[i] = l > 1 + 2.4 / n && l < 1 + 4.6 / n && n3(u * 2.6 + 60 + seed, v * 5.2, w * 2.6) * .65 + n3(u * 7, v * 9 + 50, w * 7 + seed) * .35 > .625;
				} else if (cloud[i]) {
					for (int s = 0; s < 6; s++) {
						int p = a + SIDES[s][0], q = b + SIDES[s][1], t = c + SIDES[s][2];
						if (p < 0 || q < 0 || t < 0 || p >= m || q >= m || t >= m || !cloud[(q * m + t) * m + p]) {
							out.add(face(x, y, z, 1f / n, s, l, .82f, .85f, .9f, .03f, hash(a, b, c)));
						}
					}
				}
			}
		}
		faces = out.toArray(new Face[0]);
	}

	private static Face face(float x, float y, float z, float h, int s, float l, float r, float g, float b, float lit, float rnd) {
		int[] n = SIDES[s];
		float[] p = new float[12];
		for (int i = 0; i < 4; i++) {
			float u = i < 2 ? -h : h, v = i == 0 || i == 3 ? h : -h;
			p[i * 3] = x + n[0] * h + (n[0] != 0 ? 0 : u);
			p[i * 3 + 1] = y + n[1] * h + (n[1] != 0 ? 0 : n[0] != 0 ? u : v);
			p[i * 3 + 2] = z + n[2] * h + (n[2] != 0 ? 0 : v);
		}
		return new Face(p, s, x / l, y / l, z / l, r, g, b, lit, rnd);
	}

	private static float shown(float v, float gain) {
		return (float) Math.pow(clamp(v * gain), .4545);
	}

	/**
	 * Its middle at {@code c} from the camera, {@code size} from there to its edge. {@code sun}: which way the light comes from, or null for even
	 * light. {@code tint} is mixed in by {@code haze} (air between it and us).
	 */
	void draw(VertexConsumer vc, Vector3f c, float size, float tilt, float yaw, Vector3f sun, float gain, Push push, Heat heat, float[] tint, float haze, float alpha) {
		Matrix3f m = new Matrix3f().rotateX(tilt).rotateY(yaw);
		Vector3f[] n = new Vector3f[6];
		for (int s = 0; s < 6; s++) {
			n[s] = m.transform(new Vector3f(SIDES[s][0], SIDES[s][1], SIDES[s][2]));
		}
		Vector3f q = new Vector3f(), to = new Vector3f(), v = new Vector3f();
		int al = (int) (255 * clamp(alpha));
		for (Face f : faces) {
			m.transform(q.set(f.x, f.y, f.z));
			to.set(0);
			if (push != null && !push.of(q, f.rnd, to)) {
				continue;
			}
			to.mul(size).add(c);
			m.transform(v.set(f.p[0], f.p[1], f.p[2])).mul(size).add(to);
			if (n[f.side].dot(v) >= 0) {
				continue; // looks away from us
			}
			float light = sun == null ? .55f + .45f * Math.max(0, n[f.side].y * .6f + n[f.side].z * .4f) : .05f + .95f * smooth(-.22f, .4f, q.dot(sun)), hot = heat == null ? 0 : heat.of(q, f.rnd);
			light = Math.max(light, f.lit) * gain;
			float r = f.r * light, g = f.g * light, b = f.b * light;
			if (hot > .02f) {
				float k = Math.min(1, hot * 1.5f);
				r = Mth.lerp(k, r, Mth.lerp(hot, 1, 1.6f));
				g = Mth.lerp(k, g, Mth.lerp(hot, .22f, 1.1f));
				b = Mth.lerp(k, b, Mth.lerp(hot, .02f, .5f));
			}
			if (haze > 0) {
				float k = haze * (1 - .8f * Math.min(1, hot * 1.5f));
				r = Mth.lerp(k, r, tint[0]);
				g = Mth.lerp(k, g, tint[1]);
				b = Mth.lerp(k, b, tint[2]);
			}
			int cr = (int) (255 * shown(r, 1)), cg = (int) (255 * shown(g, 1)), cb = (int) (255 * shown(b, 1));
			for (int i = 0; i < 4; i++) {
				m.transform(v.set(f.p[i * 3], f.p[i * 3 + 1], f.p[i * 3 + 2])).mul(size).add(to);
				vc.addVertex(v.x, v.y, v.z).setColor(cr, cg, cb, al);
			}
		}
	}
}
