package com.projecthero.mod.cloth;

/**
 * v0.18.11: the wearer as the cloth feels them, for one rendered frame: where the cape is pinned and the simple shapes it slides over.
 * Everything is in the model's own space (blocks, x = their left, y DOWN, z = behind them, feet at y 1.5), read off the posed model
 * parts, so any pose the mod gives the body carries the cape with it. Plain numbers: no game classes.
 */
public final class ClothBody {
	/** The torso part: its axes (row major, torso -> model) and its origin at the neck. */
	public final float[] rot = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };
	public float x, y, z;
	/** Where the top edge is pinned, torso space: height, distance behind the spine, and how far its corners come forward. */
	public float pinY = -0.035f, pinZ = 0.195f, pinCurl = 0.05f;
	/** The surface of the back (or of a backpack), and of the chest, torso space. */
	public float back = 0.178f, front = 0.17f;
	/** Half the torso's width. */
	public float half = 0.285f;
	/** Legs (0 = right, 1 = left): hip position and swing (radians, + = back). */
	public final float[] legX = { -0.119f, 0.119f }, legY = { 0.75f, 0.75f }, legZ = { 0, 0 }, legRot = { 0, 0 };
	public float legDepth = 0.182f;
	public static final int TORSO = 0, HEAD = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
	/** The boxes no cloth may be inside of, in model space: the six parts, then whatever he holds or wears besides ({@link #part}). */
	public final ClothSolid[] parts = new ClothSolid[10];
	public int partCount;
	/** What is worn over the skin adds this much all round (blocks). */
	public float suit = 0.016f;
	/** Skin boxes of the six parts, sixteenths, as the player model has them. */
	private static final float[][] SKIN = { { -4, 0, -2, 4, 12, 2 }, { -4, -8, -4, 4, 0, 4 }, { -3, -2, -2, 1, 10, 2 }, { -1, -2, -2, 3, 10, 2 }, { -2, 0, -2, 2, 12, 2 }, { -2, 0, -2, 2, 12, 2 } };
	private final float[] axes = new float[9];

	public ClothBody() {
		for (int i = 0; i < parts.length; i++) {
			parts[i] = new ClothSolid();
			parts[i].body = true;
			parts[i].id = i + 1;
		}
		standing();
	}

	/** The plain standing pose. */
	public ClothBody standing() {
		for (int i = 0; i < 9; i++) {
			rot[i] = i % 4 == 0 ? 1f : 0f;
		}
		x = y = z = 0f;
		partCount = 6;
		limb(TORSO, 0, 0, 0, 0, 0, 0);
		limb(HEAD, 0, 0, 0, 0, 0, 0);
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? -1f : 1f;
			legX[i] = s * 0.119f;
			legY[i] = 0.75f;
			legZ[i] = legRot[i] = 0f;
			limb(RIGHT_ARM + i, s * 5, 2, 0, 0, 0, 0);
			limb(RIGHT_LEG + i, s * 1.9f, 12, 0, 0, 0, 0);
		}
		return this;
	}

	/** One of the six parts as the model is posed: its pivot in sixteenths and its turns in radians, as a model part has them. */
	public void limb(int i, float px, float py, float pz, float rx, float ry, float rz) {
		turn(rx, ry, rz, axes);
		float[] b = SKIN[i];
		float more = i == HEAD ? Math.max(suit, 0.032f) : suit;
		part(i, axes, px / 16f, py / 16f, pz / 16f, b[0] / 16f - more, b[1] / 16f - more, b[2] / 16f - more, b[3] / 16f + more, b[4] / 16f + more, b[5] / 16f + more);
	}

	/** A box in a part's own space (blocks): {@code m} turns that space into the model's, {@code px} ... is its pivot there. */
	public void part(int i, float[] m, float px, float py, float pz, float x0, float y0, float z0, float x1, float y1, float z1) {
		ClothSolid s = parts[i];
		float a = (x0 + x1) / 2, b = (y0 + y1) / 2, c = (z0 + z1) / 2;
		System.arraycopy(m, 0, s.m, 0, 9);
		s.c[0] = px + m[0] * a + m[1] * b + m[2] * c;
		s.c[1] = py + m[3] * a + m[4] * b + m[5] * c;
		s.c[2] = pz + m[6] * a + m[7] * b + m[8] * c;
		s.h[0] = (x1 - x0) / 2;
		s.h[1] = (y1 - y0) / 2;
		s.h[2] = (z1 - z0) / 2;
	}

	/** Rz * Ry * Rx, the way a model part turns, row major. */
	public static void turn(float rx, float ry, float rz, float[] o) {
		float cx = (float) Math.cos(rx), sx = (float) Math.sin(rx), cy = (float) Math.cos(ry), sy = (float) Math.sin(ry), cz = (float) Math.cos(rz), sz = (float) Math.sin(rz);
		o[0] = cz * cy;
		o[1] = cz * sy * sx - sz * cx;
		o[2] = cz * sy * cx + sz * sx;
		o[3] = sz * cy;
		o[4] = sz * sy * sx + cz * cx;
		o[5] = sz * sy * cx - cz * sx;
		o[6] = -sy;
		o[7] = cy * sx;
		o[8] = cy * cx;
	}
}
