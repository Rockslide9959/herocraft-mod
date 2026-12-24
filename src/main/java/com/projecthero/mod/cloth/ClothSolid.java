package com.projecthero.mod.cloth;

/**
 * v0.18.11: one solid box a cape may never be inside of: a part of the wearer, a block, somebody standing near. It knows where it was
 * a step ago as well, so cloth it sweeps over (or that is swept into it) is stopped at the face it came in by, however fast. Plain
 * numbers: no game classes.
 */
public final class ClothSolid {
	/** The wearer's own (it comes first: he wins over a wall), and how much he prefers cloth to come out behind that part. */
	public boolean body;
	/** Who or what this is, so it can be recognised next frame; 0 for a block (it stands still). */
	public int id;
	/** Middle, axes (columns: local -> outside, row major) and half sizes. */
	public final float[] c = new float[3], m = { 1, 0, 0, 0, 1, 0, 0, 0, 1 }, h = new float[3];
	/** The same at the step before. */
	final float[] c0 = new float[3], m0 = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };
	/** Where the cloth has room to come out, body parts only: the local direction that is "behind him". */
	final float[] behind = new float[3];
	final float[] lo = new float[3], hi = new float[3];
	boolean near;

	public ClothSolid set(ClothSolid o) {
		body = o.body;
		id = o.id;
		System.arraycopy(o.c, 0, c, 0, 3);
		System.arraycopy(o.m, 0, m, 0, 9);
		System.arraycopy(o.h, 0, h, 0, 3);
		return this;
	}

	/** An upright box (a block). */
	public ClothSolid block(float x0, float y0, float z0, float x1, float y1, float z1) {
		body = false;
		id = 0;
		for (int i = 0; i < 9; i++) {
			m[i] = i % 4 == 0 ? 1f : 0f;
		}
		c[0] = (x0 + x1) / 2;
		c[1] = (y0 + y1) / 2;
		c[2] = (z0 + z1) / 2;
		h[0] = (x1 - x0) / 2;
		h[1] = (y1 - y0) / 2;
		h[2] = (z1 - z0) / 2;
		return this;
	}

	/** An upright box turned about the vertical (somebody near): half sizes along his own side, height and front. */
	public ClothSolid turned(int who, float x, float y, float z, float cos, float sin, float hx, float hy, float hz) {
		body = false;
		id = who;
		c[0] = x;
		c[1] = y;
		c[2] = z;
		m[0] = cos;
		m[1] = 0f;
		m[2] = -sin;
		m[3] = 0f;
		m[4] = 1f;
		m[5] = 0f;
		m[6] = sin;
		m[7] = 0f;
		m[8] = cos;
		h[0] = hx;
		h[1] = hy;
		h[2] = hz;
		return this;
	}

	/** How deep a point is inside (0 or less: outside), against its true size. */
	public float depth(float x, float y, float z) {
		x -= c[0];
		y -= c[1];
		z -= c[2];
		float a = Math.abs(m[0] * x + m[3] * y + m[6] * z), b = Math.abs(m[1] * x + m[4] * y + m[7] * z), e = Math.abs(m[2] * x + m[5] * y + m[8] * z);
		return Math.min(h[0] - a, Math.min(h[1] - b, h[2] - e));
	}
}
