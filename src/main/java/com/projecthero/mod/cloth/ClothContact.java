package com.projecthero.mod.cloth;

/**
 * v0.18.11: keeps points of cloth out of a set of {@link ClothSolid}s. This has the last word over the cloth's own lengths.
 *
 * <p>A point that entered a box since the step before goes back to the face it came in by (so nothing tunnels and nothing hops to the
 * wrong side of an arm). A point that is inside for any other reason (a teleport, a door that closed, a change of size) takes the
 * nearest way out that is not inside something else. With no free way out it is pressed flat against the wearer.
 */
final class ClothContact {
	ClothSolid[] solids = new ClothSolid[0];
	int count;
	/** The answer of {@link #resolve}. */
	float x, y, z;
	/** How the surface it was pushed to moved over the step. */
	float mx, my, mz;
	private final float[] a = new float[3], b = new float[3];

	void size(int n) {
		if (solids.length < n) {
			ClothSolid[] more = java.util.Arrays.copyOf(solids, n + 8);
			for (int i = solids.length; i < more.length; i++) {
				more[i] = new ClothSolid();
			}
			solids = more;
		}
		count = n;
	}

	/** The solids whose bounds (over the whole step) meet the cloth's, in order: the only ones {@link #resolve} looks at. */
	private int[] close = new int[0];
	private int closeCount;
	/** The bounds of a solid are this much wider than it is: more than any gap that is asked for. */
	private static final float CLOSE = 0.08f;
	/** Set when a point had to be left in a wall, flat against him. */
	boolean pressed;

	/** Notes which solids are anywhere near the cloth, given the box round all of it (min, max). */
	void cull(float x0, float y0, float z0, float x1, float y1, float z1, float pad) {
		if (close.length < count) {
			close = new int[solids.length];
		}
		closeCount = 0;
		for (int i = 0; i < count; i++) {
			ClothSolid s = solids[i];
			if (!s.near) {
				continue;
			}
			for (int k = 0; k < 3; k++) {
				float e = Math.abs(s.m[k * 3]) * s.h[0] + Math.abs(s.m[k * 3 + 1]) * s.h[1] + Math.abs(s.m[k * 3 + 2]) * s.h[2] + CLOSE;
				float e0 = Math.abs(s.m0[k * 3]) * s.h[0] + Math.abs(s.m0[k * 3 + 1]) * s.h[1] + Math.abs(s.m0[k * 3 + 2]) * s.h[2] + CLOSE;
				s.lo[k] = Math.min(s.c[k] - e, s.c0[k] - e0);
				s.hi[k] = Math.max(s.c[k] + e, s.c0[k] + e0);
			}
			if (s.lo[0] - pad < x1 && s.hi[0] + pad > x0 && s.lo[1] - pad < y1 && s.hi[1] + pad > y0 && s.lo[2] - pad < z1 && s.hi[2] + pad > z0) {
				close[closeCount++] = i;
			}
		}
	}

	private static void local(float[] c, float[] m, float x, float y, float z, float[] out) {
		x -= c[0];
		y -= c[1];
		z -= c[2];
		out[0] = m[0] * x + m[3] * y + m[6] * z;
		out[1] = m[1] * x + m[4] * y + m[7] * z;
		out[2] = m[2] * x + m[5] * y + m[8] * z;
	}

	/** Whether a point is inside (or nearer than {@code pad} to) any part of the wearer. */
	boolean him(float x, float y, float z, float pad) {
		return inside(x, y, z, pad, -1, true);
	}

	/** Whether a point is inside anything; pressed flat against him where he is in a wall himself doesn't count. */
	boolean any(float x, float y, float z, float pad) {
		return inside(x, y, z, pad, -1, true) || inside(x, y, z, pad, -1, false) && !him(x, y, z, 0.07f);
	}

	private boolean inside(float x, float y, float z, float pad, int but, boolean bodyOnly) {
		for (int j = 0; j < closeCount; j++) {
			int i = close[j];
			ClothSolid s = solids[i];
			if (i == but || bodyOnly && !s.body || x < s.lo[0] || x > s.hi[0] || y < s.lo[1] || y > s.hi[1] || z < s.lo[2] || z > s.hi[2]) {
				continue;
			}
			if (s.depth(x, y, z) > -pad) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param px  where the point is now, likewise {@code py}, {@code pz}
	 * @param ox  where it was a step ago (the solids' {@code c0}/{@code m0} go with it), if {@code swept}
	 * @param pad how far from a surface it has to stay
	 * @param pin the point it hangs from and how much cloth there is between them ({@code most}; 0 = don't care)
	 * @return whether it had to be moved (the answer is in {@link #x}...)
	 */
	boolean resolve(float px, float py, float pz, float ox, float oy, float oz, boolean swept, float pad, float pinX, float pinY, float pinZ, float most) {
		x = px;
		y = py;
		z = pz;
		boolean moved = false;
		for (int round = 0; round < 3; round++) {
			boolean again = false;
			boolean first = swept && round == 0;
			for (int j = 0; j < closeCount; j++) {
				int i = close[j];
				ClothSolid s = solids[i];
				if (first ? Math.max(x, ox) < s.lo[0] || Math.min(x, ox) > s.hi[0] || Math.max(y, oy) < s.lo[1] || Math.min(y, oy) > s.hi[1] || Math.max(z, oz) < s.lo[2]
						|| Math.min(z, oz) > s.hi[2] : x < s.lo[0] || x > s.hi[0] || y < s.lo[1] || y > s.hi[1] || z < s.lo[2] || z > s.hi[2]) {
					continue;
				}
				local(s.c, s.m, x, y, z, b);
				float h0 = s.h[0] + pad, h1 = s.h[1] + pad, h2 = s.h[2] + pad;
				boolean in = Math.abs(b[0]) < h0 && Math.abs(b[1]) < h1 && Math.abs(b[2]) < h2;
				int face = -1;
				if (first) {
					local(s.c0, s.m0, ox, oy, oz, a);
					boolean was = Math.abs(a[0]) < h0 - 1e-4f && Math.abs(a[1]) < h1 - 1e-4f && Math.abs(a[2]) < h2 - 1e-4f;
					if (!was) {
						face = entry(a, b, h0, h1, h2);
						if (face < 0 && !in) {
							continue;
						}
					} else if (!in) {
						continue;
					}
				} else if (!in) {
					continue;
				}
				if (face >= 0) {
					put(s, face, pad);
					if (!reach(tx, ty, tz, pinX, pinY, pinZ, most)) {
						if (!in) {
							continue; // slipped off the far side: the cloth is no longer than it is
						}
						face = -1;
					} else if (inside(tx, ty, tz, pad * 0.95f, i, false)) {
						face = -1;
					}
				}
				if (face < 0) {
					if (!in) {
						// it crossed, and the way back is shut: stay if this side is free
						if (!inside(x, y, z, pad * 0.95f, i, false)) {
							continue;
						}
					}
					face = way(s, i, pad, pinX, pinY, pinZ, most);
					put(s, face, pad);
					if (!s.body && inside(tx, ty, tz, 0f, i, true) && !inside(x, y, z, 0f, i, true)) {
						// no room between him and it: it stays pressed flat on him, or, if it isn't on him, it still wants a way out
						moved |= !him(x, y, z, 0.07f);
						pressed = true;
						continue;
					}
				}
				x = tx;
				y = ty;
				z = tz;
				moved = again = true;
				// how that face moved
				local(s.c, s.m, x, y, z, b);
				mx = x - (s.c0[0] + s.m0[0] * b[0] + s.m0[1] * b[1] + s.m0[2] * b[2]);
				my = y - (s.c0[1] + s.m0[3] * b[0] + s.m0[4] * b[1] + s.m0[5] * b[2]);
				mz = z - (s.c0[2] + s.m0[6] * b[0] + s.m0[7] * b[1] + s.m0[8] * b[2]);
			}
			if (!again) {
				return moved;
			}
		}
		pressed = true; // pushed to and fro between two things: somebody has to look again
		return moved;
	}

	private static boolean reach(float x, float y, float z, float px, float py, float pz, float most) {
		if (most <= 0f) {
			return true;
		}
		x -= px;
		y -= py;
		z -= pz;
		return x * x + y * y + z * z < most * most * 1.1f;
	}

	/** The face (0..5: -x -y -z +x +y +z) the way from {@code a} to {@code b} goes in by, or -1. */
	private static int entry(float[] a, float[] b, float h0, float h1, float h2) {
		float in = 0f, out = 1f;
		int face = -1;
		for (int k = 0; k < 3; k++) {
			float h = k == 0 ? h0 : k == 1 ? h1 : h2, d = b[k] - a[k];
			if (Math.abs(d) < 1e-9f) {
				if (Math.abs(a[k]) >= h) {
					return -1;
				}
				continue;
			}
			float t0 = (-h - a[k]) / d, t1 = (h - a[k]) / d;
			int f = k;
			if (t0 > t1) {
				float s = t0;
				t0 = t1;
				t1 = s;
				f = k + 3;
			}
			if (t0 >= in) {
				in = t0;
				face = f;
			}
			out = Math.min(out, t1);
			if (in > out) {
				return -1;
			}
		}
		return face;
	}

	private float tx, ty, tz;

	/** The point (local, in {@code b}) laid on a face. */
	private void put(ClothSolid s, int face, float pad) {
		float p = b[0], q = b[1], r = b[2];
		int k = face % 3;
		float to = (face < 3 ? -1f : 1f) * (s.h[k] + pad + 1e-4f);
		if (k == 0) {
			p = to;
		} else if (k == 1) {
			q = to;
		} else {
			r = to;
		}
		// something that crossed right through may be past the box's edge by now: keep it on the face
		if (k != 0) {
			p = Math.max(-s.h[0] - pad, Math.min(s.h[0] + pad, p));
		}
		if (k != 1) {
			q = Math.max(-s.h[1] - pad, Math.min(s.h[1] + pad, q));
		}
		if (k != 2) {
			r = Math.max(-s.h[2] - pad, Math.min(s.h[2] + pad, r));
		}
		tx = s.c[0] + s.m[0] * p + s.m[1] * q + s.m[2] * r;
		ty = s.c[1] + s.m[3] * p + s.m[4] * q + s.m[5] * r;
		tz = s.c[2] + s.m[6] * p + s.m[7] * q + s.m[8] * r;
	}

	/** The best way out of a box for the point in {@code b}: near, free, behind him rather than in front, and within the cloth's length. */
	private int way(ClothSolid s, int self, float pad, float pinX, float pinY, float pinZ, float most) {
		int best = 0;
		float least = Float.MAX_VALUE;
		local(s.c, s.m, pinX, pinY, pinZ, a);
		for (int f = 0; f < 6; f++) {
			int k = f % 3;
			float sign = f < 3 ? -1f : 1f, cost = s.h[k] + pad - sign * b[k];
			if (s.body) {
				float back = sign * s.behind[k];
				cost *= back > 0.5f ? 0.7f : back < -0.5f ? 2.5f : 1.5f;
			}
			if (!s.body && sign * a[k] < s.h[k] - 0.02f) {
				cost += 1.5f; // a side the collar is not on: that way lies the far side of the wall
			}
			if (cost >= least) {
				continue;
			}
			put(s, f, pad);
			if (inside(tx, ty, tz, pad * 0.6f, self, false)) {
				cost += 0.3f; // a free way a little further round is better, but no leaping about for it
				if (inside(tx, ty, tz, 0f, self, true)) {
					cost += 8f; // the wall may have it, he may not
				}
			}
			if (!reach(tx, ty, tz, pinX, pinY, pinZ, most)) {
				cost += 2f;
			}
			if (cost < least) {
				least = cost;
				best = f;
			}
		}
		return best;
	}
}
