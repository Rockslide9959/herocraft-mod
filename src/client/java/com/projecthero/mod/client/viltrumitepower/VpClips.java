package com.projecthero.mod.client.viltrumitepower;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.viltrumitepower.VpAnim;

import net.minecraft.util.Mth;

/**
 * v0.18.11 the Viltrumite power's body clips ({@link VpAnim}), as keys on a time line. Each key: time, then right hand, left hand, right foot,
 * left foot (x y z), the body's turn (yaw, pitch, roll), the hips' move. The pixels and the limbs are {@code ShangPose}'s: x to his left, y down
 * (shoulders 2, hips 12, ground 24), z backwards; arms and legs stay straight.
 */
final class VpClips {
	static final int SIZE = 20, RH = 0, LH = 3, RF = 6, LF = 9, YAW = 12, HIP = 15, SPIN = 18, FEET = 19;
	private static final Map<Integer, float[][]> CLIPS = new HashMap<>();

	private VpClips() {
	}

	/** Square on, fists low and wide: he doesn't guard. */
	private static final float[] READY = { 0, -6.5f, 9.5f, -3.5f, 6.5f, 9.5f, -3.5f, -2.8f, 24, 1.5f, 2.8f, 24, -1.5f, 0, 3, 0, 0, 0.6f, 0 };

	private static float[] at(float t) {
		float[] k = READY.clone();
		k[0] = t;
		return k;
	}

	private static void clip(int id, float[]... keys) {
		CLIPS.put(id, keys);
	}

	static {
		clip(VpAnim.HOOK_R, at(0), new float[] { 1.3f, -9.5f, 5, 2.5f, 4.5f, 7, -5, -3.4f, 24, 3.5f, 2.8f, 24, -3, 46, 2, 3, 0, 1.6f, 0.6f },
				new float[] { 3, 2.6f, 3, -10.4f, 6.5f, 8, 1, -3, 24, 5, 2.6f, 24, -4.5f, -50, 8, -3, 0, 1.6f, -2 },
				new float[] { 5.5f, 4.6f, 4, -8.8f, 6.5f, 8, 1.5f, -3, 24, 5, 2.6f, 24, -4.5f, -56, 7, -3, 0, 1.6f, -1.8f }, at(11));
		clip(VpAnim.HOOK_L, at(0), new float[] { 1.3f, -4.5f, 7, -5, 9.5f, 5, 2.5f, -2.8f, 24, -3, 3.4f, 24, 3.5f, -46, 2, -3, 0, 1.6f, 0.6f },
				new float[] { 3, -6.5f, 8, 1, -2.6f, 3, -10.4f, -2.6f, 24, -4.5f, 3, 24, 5, 50, 8, 3, 0, 1.6f, -2 },
				new float[] { 5.5f, -6.5f, 8, 1.5f, -4.6f, 4, -8.8f, -2.6f, 24, -4.5f, 3, 24, 5, 56, 7, 3, 0, 1.6f, -1.8f }, at(11));
		clip(VpAnim.KNEE, at(0), new float[] { 1.4f, -3, 2, -9.5f, 3, 2, -9.5f, -2.4f, 24, 4.5f, 2.4f, 24, -2, 10, 12, 0, 0, 1.4f, 0 },
				new float[] { 3, -5, 8, -4.5f, 5, 8, -4.5f, -1.6f, 13, -10, 2.2f, 24, 1.5f, -8, -14, 0, 0, 0, -1.5f },
				new float[] { 6, -5, 8, -4.5f, 5, 8, -4.5f, -1.6f, 14.5f, -9, 2.2f, 24, 1.5f, -6, -10, 0, 0, 0, -1.2f }, at(12));
		float[][] overhead = { at(0), { 3, -2, -8, -1, 2, -8, -1, -3.4f, 24, 3.5f, 3.4f, 24, -2, 0, -16, 0, 0, 0, 1 },
				{ 5, -1.6f, 5, -10, 1.6f, 5, -10, -3.6f, 24, 4.5f, 3.4f, 24, -4, 0, 26, 0, 0, 2.6f, -1.6f },
				{ 9, -1.6f, 9.5f, -8.4f, 1.6f, 9.5f, -8.4f, -3.6f, 24, 4.5f, 3.4f, 24, -4, 0, 30, 0, 0, 3, -1.4f }, at(18) };
		clip(VpAnim.SMASH, overhead);
		clip(VpAnim.HAMMER, at(0), new float[] { 4, -2, -9, 1, 2, -9, 1, -3.8f, 24, 3, 3.8f, 24, -2, 0, -22, 0, 0, 0, 1.4f },
				new float[] { 6, -1.6f, 8, -9.4f, 1.6f, 8, -9.4f, -4, 24, 4, 3.8f, 24, -4, 0, 34, 0, 0, 3.4f, -1.4f },
				new float[] { 10, -1.6f, 11, -7, 1.6f, 11, -7, -4, 24, 4, 3.8f, 24, -4, 0, 36, 0, 0, 3.6f, -1.2f }, at(18));
		clip(VpAnim.GRAB, at(0), new float[] { 3, -5, 2.4f, -9.6f, 5, 2.4f, -9.6f, -2.2f, 23, 5, 2.2f, 23, 2, 0, 18, 0, 0, 0, -1 },
				new float[] { 14, -4, 2.6f, -10, 4, 2.6f, -10, -2.4f, 24, 3, 2.4f, 24, -1, 0, 8, 0, 0, 0.6f, -0.6f });
		clip(VpAnim.PUMMEL, new float[] { 0, -8.5f, 5.5f, 3, 3.4f, 2.6f, -10, -2.8f, 24, 3, 2.8f, 24, -2, 38, 4, 0, 0, 1, 0 },
				new float[] { 2.5f, -0.4f, 2.4f, -11, 3.4f, 2.6f, -10, -2.8f, 24, 3, 2.8f, 24, -2, -24, 10, 0, 0, 1, -1 },
				new float[] { 7, -8.5f, 5.5f, 3, 3.4f, 2.6f, -10, -2.8f, 24, 3, 2.8f, 24, -2, 38, 4, 0, 0, 1, 0 });
		clip(VpAnim.THROW, new float[] { 0, -4, -7, -2, 4, -7, -2, -3, 24, 3.5f, 3, 24, -2, 24, -14, 0, 0, 0.6f, 1.2f },
				new float[] { 4, -3, 3, -10.6f, 3, 3, -10.6f, -3.2f, 24, 5, 3, 24, -4.5f, -12, 22, 0, 0, 1.8f, -2 },
				new float[] { 8, -3.4f, 6, -9, 3.4f, 6, -9, -3.2f, 24, 5, 3, 24, -4.5f, -12, 20, 0, 0, 1.6f, -1.6f }, at(16));
		clip(VpAnim.HEADBUTT, new float[] { 0, -4, 2.6f, -9.6f, 4, 2.6f, -9.6f, -2.8f, 24, 3, 2.8f, 24, -2, 0, -20, 0, 0, 0.4f, 1.4f },
				new float[] { 4, -5, 4, -8, 5, 4, -8, -2.8f, 24, 4, 2.8f, 24, -3, 0, 34, 0, 0, 1.4f, -2.4f }, at(14));
		clip(VpAnim.SLAM, new float[] { 0, -4, 11, -6, 4, 11, -6, -4, 24, 3, 4, 24, -3, 0, 38, 0, 0, 4.4f, 0 },
				new float[] { 6, -4, 11, -6, 4, 11, -6, -4, 24, 3, 4, 24, -3, 0, 36, 0, 0, 4.2f, 0 }, at(16));
		clip(VpAnim.CLAP, new float[] { 0, -11, 2, -2, 11, 2, -2, -3.4f, 24, 2, 3.4f, 24, -2, 0, -8, 0, 0, 0.8f, 0.6f },
				new float[] { 4, -0.8f, 2.6f, -10.8f, 0.8f, 2.6f, -10.8f, -3.4f, 24, 4, 3.4f, 24, -4, 0, 12, 0, 0, 1.8f, -1.6f },
				new float[] { 9, -1.4f, 2.8f, -10.4f, 1.4f, 2.8f, -10.4f, -3.4f, 24, 4, 3.4f, 24, -4, 0, 10, 0, 0, 1.8f, -1.4f }, at(16));
		clip(VpAnim.ANSWER, new float[] { 0, -1.5f, 2, -8, 1.5f, 2, -8, -3, 24, 4, 3, 24, -3, 0, 10, 0, 0, 1.4f, 0 },
				new float[] { 3, -11, 3, -4, 11, 3, -4, -3.4f, 24, 4, 3.4f, 24, -4, 0, -8, 0, 0, 1, -1 }, at(14));
		clip(VpAnim.ROAR, at(0), new float[] { 5, -8, 8, 3.5f, 8, 8, 3.5f, -3.6f, 24, 1, 3.6f, 24, -1, 0, -20, 0, 0, 0.8f, 0.8f },
				new float[] { 18, -8.4f, 8, 4, 8.4f, 8, 4, -3.6f, 24, 1, 3.6f, 24, -1, 0, -22, 0, 0, 0.8f, 0.8f }, at(26));
		clip(VpAnim.SWITCH, at(0), new float[] { 4, -5.4f, 6, -6, 5.4f, 6, -6, -3, 24, 1, 3, 24, -1, 0, 10, 0, 0, 1.6f, 0 }, at(12));
		// the awakening: doubled over, hands to his chest; flung open off the ground; then upright and still, fists closing
		clip(VpAnim.AWAKEN, at(0), new float[] { 12, -1.5f, 5, -6, 1.5f, 6, -6, -3, 24, 1, 3, 24, -1, 0, 26, 0, 0, 2, 0 },
				new float[] { 60, -1, 6.5f, -5.5f, 1, 7.5f, -5.5f, -4, 24, 1, 4, 24, -1, 0, 40, 4, 0, 4.5f, 0 },
				new float[] { 74, -10.5f, 1, 2, 10.5f, 1, 2, -3, 23, 2.5f, 3, 23, 1.5f, 0, -26, 0, 0, 0, 0 },
				new float[] { 106, -10, 3, 2.5f, 10, 3, 2.5f, -2.6f, 23, 3, 2.6f, 23, 1.5f, 0, -20, 0, 0, 0, 0 },
				new float[] { 122, -7, 9.6f, -1, 7, 9.6f, -1, -2, 24, 0, 2, 24, 0, 0, 0, 0, 0, 0, 0 },
				new float[] { 160, -6.6f, 10, -1, 6.6f, 10, -1, -2, 24, 0, 2, 24, 0, 0, 0, 0, 0, 0, 0 });
	}

	/** Do the legs belong to the clip even while he walks or flies? */
	private static boolean feet(int anim) {
		return anim == VpAnim.KNEE || anim == VpAnim.AWAKEN || anim == VpAnim.SLAM || anim == VpAnim.HAMMER;
	}

	/** The pose {@code t} ticks into {@code anim} into {@code out}; false when it has none. {@code time} runs on, for the held ones. */
	static boolean sample(int anim, float t, double time, float[] out) {
		float s = Mth.sin((float) time * 0.9f), slow = Mth.sin((float) time * 0.12f);
		switch (anim) {
			case VpAnim.RUSH -> { // straight punches in turn, three ticks each
				float a = Mth.sin(t * Mth.PI / 3);
				put(out, -2.4f, 3 + 1.5f * Math.max(0, -a), -6.5f - 4.6f * a, 2.4f, 3 + 1.5f * Math.max(0, a), -6.5f + 4.6f * a, -2.4f, 23, 5, 2.4f, 23, 2, -24 * a, 14, 0, 0, 0, -1);
			}
			case VpAnim.HOLD -> put(out, -3.6f, 2.4f + 0.3f * slow, -10, 3.6f, 2.4f + 0.3f * slow, -10, -2.6f, 24, 2, 2.6f, 24, -1.5f, 0, 2, 0, 0, 0.6f, 0);
			case VpAnim.DRAG -> put(out, -2.6f, 9.6f + 0.3f * s, -8.4f, 7.5f, 7, 5, -2.4f, 22, 7, 2.4f, 21, 4, -18, 36, 0, 0, 0, -1);
			case VpAnim.DASH -> put(out, -1.2f, 2, -11.4f, 6.4f, 9.4f, 4.6f, -2, 22.6f, 5, 2, 22.6f, 3.5f, -34, 16, 0, 0, 0, 0);
			case VpAnim.FLYBY -> put(out, -6.8f, 9.4f, 4.4f, 6.8f, 9.4f, 4.4f, -2, 22.6f, 4.5f, 2, 22.6f, 3.5f, 0, 20, 0, 0, 0, 0);
			case VpAnim.BRACE -> put(out, 2.2f, 1.6f, -8.4f, -2.2f, 2.4f + 0.2f * slow, -8.8f, -3.6f, 24, 4, 3.6f, 24, -3, 0, 12, 0, 0, 2.2f, 0.6f);
			case VpAnim.RISE -> put(out, -3.2f, -7.6f, -4, 3.2f, -7.6f, -4, -2, 24, 1.5f, 2, 24, 0.5f, 0, -6, 0, 0, 0, 0);
			case VpAnim.DIVE -> put(out, -3, 8, -9, 3, 8, -9, -2.2f, 23, 5, 2.2f, 23, 4, 0, 30, 0, 0, 0, 0);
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
				u = u * u * (3 - 2 * u);
				for (int c = 0; c < SPIN; c++) {
					out[c] = Mth.lerp(u, a[c + 1], b[c + 1]);
				}
				if (anim == VpAnim.AWAKEN && t < 70) { // it shakes him
					float shake = Mth.sin((float) time * 2.7f) * Math.min(1, t / 40) * 0.35f;
					out[RH] += shake;
					out[LH] += shake;
					out[YAW] += shake * 5;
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

	static float[] ready() {
		return READY;
	}
}
