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
	public float legDepth = 0.172f;
	/** Arms (0 = right, 1 = left): shoulder and hand, and their thickness. */
	public final float[] armA = new float[6], armB = new float[6];
	public float armRadius = 0.16f;
	public boolean arms = true;

	public ClothBody() {
		standing();
	}

	/** The plain standing pose. */
	public ClothBody standing() {
		for (int i = 0; i < 9; i++) {
			rot[i] = i % 4 == 0 ? 1f : 0f;
		}
		x = y = z = 0f;
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? -1f : 1f;
			legX[i] = s * 0.119f;
			legY[i] = 0.75f;
			legZ[i] = legRot[i] = 0f;
			arm(i, s * 0.375f, 0.06f, 0f, s * 0.375f, 0.68f, 0f);
		}
		return this;
	}

	public void arm(int i, float ax, float ay, float az, float bx, float by, float bz) {
		armA[i * 3] = ax;
		armA[i * 3 + 1] = ay;
		armA[i * 3 + 2] = az;
		armB[i * 3] = bx;
		armB[i * 3 + 1] = by;
		armB[i * 3 + 2] = bz;
	}
}
