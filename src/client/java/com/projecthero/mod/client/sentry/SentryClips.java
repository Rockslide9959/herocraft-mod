package com.projecthero.mod.client.sentry;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.sentry.SentryAnim;

import net.minecraft.util.Mth;

/**
 * v0.18.11 Sentry, moveset 3: his body clips ({@link SentryAnim}) as keys on a time line. Each key: time, then right hand, left hand, right foot,
 * left foot (x y z), the body's turn (yaw, pitch, roll), the hips' move. The pixels and the straight limbs are {@code ShangPose}'s: x to his left, y
 * down (shoulders 2, hips 12, ground 24), z backwards. The blows land on tick 2 or 3: the hit itself is the server's, on the press.
 */
final class SentryClips {
	static final int SIZE = 20, RH = 0, LH = 3, RF = 6, LF = 9, YAW = 12, HIP = 15, SPIN = 18, FEET = 19;
	private static final Map<Integer, float[][]> CLIPS = new HashMap<>();

	private SentryClips() {
	}

	/** Chest out, fists loose at his sides: he has nothing to fear. */
	private static final float[] READY = { 0, -6.4f, 10, -2.5f, 6.4f, 10, -2.5f, -2.6f, 24, 1.4f, 2.6f, 24, -1.4f, 0, 0, 0, 0, 0.4f, 0 };

	private static float[] at(float t) {
		float[] k = READY.clone();
		k[0] = t;
		return k;
	}

	private static float[] k(float... v) {
		return v;
	}

	private static float[] mirror(float[] v) {
		float[] o = v.clone();
		for (int c = 0; c < 3; c++) {
			float s = c == 0 ? -1 : 1;
			o[1 + c] = s * v[4 + c];
			o[4 + c] = s * v[1 + c];
			o[7 + c] = s * v[10 + c];
			o[10 + c] = s * v[7 + c];
		}
		o[13] = -v[13];
		o[15] = -v[15];
		o[16] = -v[16];
		return o;
	}

	private static void both(int right, int left, float[]... keys) {
		CLIPS.put(right, keys);
		float[][] m = new float[keys.length][];
		for (int i = 0; i < m.length; i++) {
			m[i] = mirror(keys[i]);
		}
		CLIPS.put(left, m);
	}

	private static void clip(int id, float[]... keys) {
		CLIPS.put(id, keys);
	}

	static {
		// a straight cross from the hip, the whole body turning into it
		both(SentryAnim.PUNCH_R, SentryAnim.PUNCH_L, k(0, -9, 5.5f, 4, 4, 4, -8, -3.4f, 24, 4, 3, 24, -3.4f, 42, 2, 2, 0, 1.4f, 0.8f),
				k(2, 0.4f, 2.4f, -11.6f, 7, 7, 3, -3.2f, 24, 5.4f, 2.8f, 24, -5, -46, 12, -3, 0, 1.8f, -2.6f),
				k(5, 1.4f, 2.8f, -11, 7, 7.4f, 3, -3.2f, 24, 5.4f, 2.8f, 24, -5, -52, 12, -3, 0, 1.8f, -2.4f), at(11));
		// both hands take it by the head and pull it onto the knee
		clip(SentryAnim.KNEE, k(0, -3, 1.4f, -10, 3, 1.4f, -10, -2.6f, 24, 4.6f, 2.4f, 24, -2, 6, 10, 0, 0, 1.2f, -0.4f),
				k(2.4f, -4, 8.6f, -5, 4, 8.6f, -5, -1.4f, 12.4f, -10.6f, 2.4f, 24, 2.4f, -12, -16, 0, 0, -0.4f, -2.4f),
				k(6, -4.4f, 9, -4.6f, 4.4f, 9, -4.6f, -1.4f, 13.6f, -10, 2.4f, 24, 2.4f, -10, -13, 0, 0, -0.2f, -2.2f), at(12));
		// from a crouch up through the chin, off his heels
		clip(SentryAnim.UPPERCUT, k(0, -6, 13.6f, 2, 4, 5, -7.6f, -3.6f, 24, 3.6f, 3.4f, 24, -2.6f, 34, 26, 4, 0, 4.4f, -0.4f),
				k(2.4f, -1.4f, -8.4f, -5.4f, 7, 9, 3, -2.6f, 24, 4.4f, 2.6f, 23, -1, -30, -14, -4, 0, -0.6f, -1.8f),
				k(6.5f, -1, -9.4f, -3.4f, 7.4f, 9.4f, 3, -2.6f, 24, 4.4f, 2.6f, 23, -1, -36, -18, -4, 0, -0.8f, -1.6f), at(14));
		// the big one: wound right back, then all the way through
		clip(SentryAnim.HAYMAKER, k(0, -9.6f, 0.4f, 6.6f, 5, 3.4f, -8.4f, -4, 24, 4.6f, 3.4f, 24, -3.4f, 66, -6, 6, 0, 1.6f, 1.6f),
				k(3, 1.6f, 2.6f, -11.8f, 8.4f, 6, 4, -4, 24, 6.4f, 3.4f, 24, -6, -58, 18, -6, 0, 2.6f, -3.6f),
				k(5, 5.4f, 4.4f, -9.6f, 8.8f, 6, 4.6f, -4, 24, 6.4f, 3.4f, 24, -6, -80, 20, -6, 0, 2.8f, -3.4f),
				k(10, 6.4f, 6, -8, 8.8f, 7, 4.4f, -4, 24, 6, 3.4f, 24, -5.4f, -78, 18, -5, 0, 2.6f, -3), at(18));
		// both fists over his head, down with everything
		clip(SentryAnim.SMASH, k(0, -1.6f, -9.4f, 1.4f, 1.6f, -9.4f, 1.4f, -3, 21, 6, 3, 21, 4, 0, -24, 0, 0, 0, 1.4f),
				k(2.6f, -1.2f, 8, -9.8f, 1.2f, 8, -9.8f, -3, 21.6f, 6, 3, 20.6f, 3, 0, 40, 0, 0, 0.6f, -1.6f),
				k(7, -1.2f, 11, -7.6f, 1.2f, 11, -7.6f, -3, 22, 5, 3, 21, 2.4f, 0, 46, 0, 0, 1, -1.4f), at(18));
		clip(SentryAnim.SLAM, k(0, -2, -8.6f, 0, 2, -8.6f, 0, -3.8f, 24, 3, 3.8f, 24, -2, 0, -20, 0, 0, 0, 1.4f),
				k(2.6f, -1.8f, 11.4f, -8, 1.8f, 11.4f, -8, -4.4f, 24, 4.4f, 4, 24, -4.4f, 0, 42, 0, 0, 4.6f, -1.6f),
				k(8, -1.8f, 12.4f, -7, 1.8f, 12.4f, -7, -4.4f, 24, 4.4f, 4, 24, -4.4f, 0, 44, 0, 0, 5, -1.4f), at(18));
		// Sun Breaker let go: the drawn fist straight through, a long lunge
		clip(SentryAnim.BREAKER, k(0, -8.8f, 5.6f, 8, 4.6f, 3, -9.6f, -4.6f, 24, 5.4f, 4, 24, -4, 54, 6, 0, 0, 3.2f, 1.4f),
				k(2.6f, -0.4f, 2.6f, -12, 8.6f, 6, 5.4f, -4.8f, 24, 8.6f, 3.6f, 24, -7, -54, 22, 0, 0, 4, -4.4f),
				k(9, 0.6f, 3, -11.6f, 8.6f, 6.6f, 5.4f, -4.8f, 24, 8.4f, 3.6f, 24, -7, -58, 21, 0, 0, 4, -4.2f), at(20));
		// a palm thrown out, the other hand drawn back for the next
		both(SentryAnim.BLAST_R, SentryAnim.BLAST_L, k(0, -7, 4.6f, -2, 4, 3.4f, -9, -2.8f, 24, 2.6f, 2.8f, 24, -2, 18, 0, 0, 0, 0.8f, 0.4f),
				k(1.4f, -2.4f, 1.8f, -11.6f, 6, 5.6f, -2, -2.8f, 24, 3.2f, 2.8f, 24, -2.8f, -24, 4, 0, 0, 0.9f, -1),
				k(4, -3, 2, -10.8f, 5.8f, 5.4f, -2.6f, -2.8f, 24, 3, 2.8f, 24, -2.6f, -18, 3, 0, 0, 0.9f, -0.7f), at(9));
		// arms swept up and out as the lances form, then both thrown forward: go
		clip(SentryAnim.LANCES, k(0, -3, 6, -8, 3, 6, -8, -2.8f, 24, 1.6f, 2.8f, 24, -1.6f, 0, 10, 0, 0, 1, 0),
				k(5, -10.4f, -4, 1.4f, 10.4f, -4, 1.4f, -3.2f, 24, 1.8f, 3.2f, 24, -1.8f, 0, -13, 0, 0, 0.6f, 0.6f),
				k(8.5f, -10.6f, -4.6f, 2, 10.6f, -4.6f, 2, -3.2f, 24, 1.8f, 3.2f, 24, -1.8f, 0, -16, 0, 0, 0.6f, 0.8f),
				k(11, -2.6f, 2, -11.4f, 2.6f, 2, -11.4f, -3.2f, 24, 4.4f, 3, 24, -4, 0, 16, 0, 0, 1.6f, -2.4f),
				k(22, -3.2f, 2.4f, -11, 3.2f, 2.4f, -11, -3.2f, 24, 4.2f, 3, 24, -3.8f, 0, 13, 0, 0, 1.5f, -2), at(30));
		// one hand up to the sun, then he brings it down on them
		clip(SentryAnim.STORM, k(0, -6, 6, -6, 6.4f, 9, 0, -2.8f, 24, 1.6f, 2.8f, 24, -1.6f, 0, 4, 0, 0, 0.8f, 0),
				k(4, -4, -10, -1.4f, 8.4f, 8, 1.6f, -3.2f, 24, 2.4f, 3.2f, 24, -2, 16, -15, 0, 0, 0.6f, 0.6f),
				k(10, -4, -10.2f, -0.6f, 8.6f, 7.6f, 1.8f, -3.2f, 24, 2.4f, 3.2f, 24, -2, 18, -18, 0, 0, 0.6f, 0.8f),
				k(13, -3, 5, -11, 7, 8, 3, -3.2f, 24, 4.4f, 3, 24, -4, -26, 16, 0, 0, 1.6f, -2),
				k(18, -3.4f, 4.4f, -10.8f, 7, 8.4f, 2.6f, -3.2f, 24, 4.2f, 3, 24, -3.6f, -20, 12, 0, 0, 1.4f, -1.6f), at(26));
		// arms crossed over the chest, flung wide as the two leave him, held there, and brought together: they meet
		clip(SentryAnim.TWIN, k(0, 3, 4.6f, -7, -3, 5.8f, -6.4f, -2.8f, 24, 2, 2.8f, 24, -1.6f, 0, 12, 0, 0, 1.2f, 0),
				k(4, -11.4f, 0.6f, -2, 11.4f, 0.6f, -2, -3.4f, 24, 2.4f, 3.4f, 24, -2, 0, -14, 0, 0, 0.6f, 0.8f),
				k(19, -11.2f, -1.4f, 0.6f, 11.2f, -1.4f, 0.6f, -3.6f, 24, 2.8f, 3.6f, 24, -2, 0, -18, 0, 0, 0.8f, 1),
				k(24, -0.9f, 3, -11.6f, 0.9f, 3, -11.6f, -3.4f, 24, 4.6f, 3.2f, 24, -4, 0, 18, 0, 0, 1.8f, -2.6f),
				k(31, -1.4f, 3.6f, -11, 1.4f, 3.6f, -11, -3.4f, 24, 4.4f, 3.2f, 24, -3.8f, 0, 15, 0, 0, 1.6f, -2.2f), at(38));
		// round and off
		clip(SentryAnim.THROW, k(0, -3.4f, 2, -10.4f, 3.4f, 2, -10.4f, -3.4f, 24, 2, 3.4f, 24, -1, 46, -14, 0, 0, 1, 1),
				k(3, -2.6f, 1.4f, -11.6f, 2.6f, 1.4f, -11.6f, -3.6f, 24, 6, 3.2f, 24, -5, -16, 24, 0, 0, 2, -3),
				k(8, -3.6f, 4, -10.4f, 3.6f, 4, -10.4f, -3.6f, 24, 6, 3.2f, 24, -5, -14, 20, 0, 0, 1.8f, -2.4f), at(16));
	}

	/** Do the legs belong to the clip even while he walks or flies? */
	private static boolean feet(int anim) {
		return switch (anim) {
			case SentryAnim.KNEE, SentryAnim.UPPERCUT, SentryAnim.HAYMAKER, SentryAnim.BREAKER, SentryAnim.SLAM, SentryAnim.SMASH, SentryAnim.CYCLONE -> true;
			default -> false;
		};
	}

	/** The pose {@code t} ticks into {@code anim} into {@code out}; false when it has none. {@code time} runs on, for the held ones. */
	static boolean sample(int anim, float t, double time, float[] out) {
		float s = Mth.sin((float) time * 0.9f), slow = Mth.sin((float) time * 0.14f);
		switch (anim) {
			case SentryAnim.CHASE -> put(out, -3, -9 + 0.3f * s, 0.6f, 3, -9 + 0.3f * s, 0.6f, -1.6f, 23.4f, 4.4f, 2, 22, 2.6f, 0, -10, 0, 0, 0, 0);
			case SentryAnim.BREAKER_CHARGE -> { // sinking into his stance, the fist drawn right back, shaking harder the fuller it gets
				float in = Mth.clamp(t / 7, 0, 1), k = in * in * (3 - 2 * in), shake = Mth.clamp((t - 8) / 22, 0, 1) * 0.28f * Mth.sin((float) time * 2.9f);
				float[] v = { -8.8f + shake, 5.6f + 0.2f * slow, 8, 4.6f, 3 + shake * 0.6f, -9.6f, -4.6f, 24, 5.4f, 4, 24, -4, 54, 6, 0, shake * 0.3f, 3.2f, 1.4f };
				for (int c = 0; c < SPIN; c++) {
					out[c] = Mth.lerp(k, READY[c + 1], v[c]);
				}
			}
			case SentryAnim.REACH -> put(out, -3.6f, 2, -11.4f, 3.6f, 2, -11.4f, -2, 23, 5, 2, 22, 3, 0, 18, 0, 0, 0, -1);
			case SentryAnim.DRAG -> { // bent low over it, one hand driving it into the ground, the other thrown back
				float jolt = 0.5f * Mth.sin((float) time * 2.3f);
				put(out, -2, 11.4f + jolt, -8.4f, 9.4f, 4.4f, 6.4f + jolt, -2.6f, 22.4f, 8, 2.6f, 20.6f, 4.6f, -26, 46, 0, 0, 1.6f + 0.3f * jolt, -1);
			}
			case SentryAnim.COMET -> put(out, -1.6f, 1.4f + 0.15f * s, -11.6f, 6.4f, 10.4f, 2.4f, -1.8f, 23.6f, 1.6f, 1.8f, 22.4f, 3, -26, -4, 0, 0, 0, 0);
			case SentryAnim.CYCLONE -> { // leaning back against the weight he swings
				float in = Mth.clamp(t / 4, 0, 1);
				put(out, -3, 1.8f, -11, 3, 1.8f, -11, -4.4f, 24, 2.4f + s * 0.8f, 4.4f, 24, -1.6f - s * 0.8f, 0, -20 * in, 0, 0, 1.8f, 1.8f * in);
			}
			default -> {
				float[][] k = CLIPS.get(anim);
				if (k == null) {
					return false;
				}
				int i = 0;
				while (i < k.length - 2 && t >= k[i + 1][0]) {
					i++;
				}
				float[] a = k[i], b = k[i + 1];
				float u = Mth.clamp((t - a[0]) / (b[0] - a[0]), 0, 1);
				u = i == 0 && b[0] < 4 ? 1 - (1 - u) * (1 - u) : u * u * (3 - 2 * u); // a blow snaps out
				for (int c = 0; c < SPIN; c++) {
					out[c] = Mth.lerp(u, a[c + 1], b[c + 1]);
				}
			}
		}
		out[SPIN] = 0;
		out[FEET] = feet(anim) ? 1 : 0;
		return true;
	}

	private static void put(float[] out, float... v) {
		System.arraycopy(v, 0, out, 0, SPIN);
	}
}
