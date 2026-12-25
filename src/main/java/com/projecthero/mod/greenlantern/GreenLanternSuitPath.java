package com.projecthero.mod.greenlantern;

/**
 * v0.18.11, explicit user request (the suit must not "appear on every body part independently"): how far every point of a Lantern is
 * from the Power Ring, measured through the body. On the ring arm that is the straight line to the ring; everywhere else it is the
 * shortest line through the openings where the parts join -- the right shoulder into the chest, and from there through the left
 * shoulder, the hips and the neck. So the distance carries on across every joint and starts nowhere but at the ring.
 *
 * <p>Skin pixels, standing at rest, arms down: y up from the soles, the right arm on -x, the front on -z.
 */
public final class GreenLanternSuitPath {
	public enum Part {
		RIGHT_ARM, BODY, LEFT_ARM, RIGHT_LEG, LEFT_LEG, HEAD
	}

	/** Where the ring is drawn: on the outer side of the right fist ({@code RingPlacement}). */
	public static final float RING_X = -8f, RING_Y = 13.1f, RING_Z = 0f;
	/** No point of the suit is further than this. */
	public static final float LONGEST = 30.5f;

	// the openings, as points {x, y, z, distance from the ring}
	private static final float[][] RIGHT_SHOULDER = shoulder(-4f);
	private static final float[][] LEFT_SHOULDER = shoulder(4f);
	private static final float[][] RIGHT_HIP = level(-3.75f, -0.25f, 12f);
	private static final float[][] LEFT_HIP = level(0.25f, 3.75f, 12f);
	private static final float[][] NECK = level(-3.75f, 3.75f, 24f);

	static {
		for (float[] p : RIGHT_SHOULDER) {
			p[3] = distance(Part.RIGHT_ARM, p[0], p[1], p[2]);
		}
		for (float[][] opening : new float[][][] { LEFT_SHOULDER, RIGHT_HIP, LEFT_HIP, NECK }) {
			for (float[] p : opening) {
				p[3] = distance(Part.BODY, p[0], p[1], p[2]);
			}
		}
	}

	private GreenLanternSuitPath() {
	}

	/** Pixels from the ring to a point of {@code part}. */
	public static float distance(Part part, float x, float y, float z) {
		return switch (part) {
			case RIGHT_ARM -> length(x - RING_X, y - RING_Y, z - RING_Z);
			case BODY -> through(RIGHT_SHOULDER, x, y, z);
			case LEFT_ARM -> through(LEFT_SHOULDER, x, y, z);
			case RIGHT_LEG -> through(RIGHT_HIP, x, y, z);
			case LEFT_LEG -> through(LEFT_HIP, x, y, z);
			case HEAD -> through(NECK, x, y, z);
		};
	}

	private static float through(float[][] opening, float x, float y, float z) {
		float best = Float.MAX_VALUE;
		for (float[] p : opening) {
			best = Math.min(best, p[3] + length(x - p[0], y - p[1], z - p[2]));
		}
		return best;
	}

	private static float length(float x, float y, float z) {
		return (float) Math.sqrt(x * x + y * y + z * z);
	}

	private static float[][] shoulder(float x) {
		float[][] out = new float[8 * 4][];
		for (int i = 0; i < out.length; i++) {
			out[i] = new float[] { x, 20f + (i / 4) * 0.5f, -1.5f + i % 4, 0f };
		}
		return out;
	}

	private static float[][] level(float x0, float x1, float y) {
		int n = Math.round((x1 - x0) * 2f) + 1;
		float[][] out = new float[n * 4][];
		for (int i = 0; i < out.length; i++) {
			out[i] = new float[] { x0 + (i / 4) * 0.5f, y, -1.5f + i % 4, 0f };
		}
		return out;
	}
}
