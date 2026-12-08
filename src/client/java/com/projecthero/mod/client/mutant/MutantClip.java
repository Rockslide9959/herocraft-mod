package com.projecthero.mod.client.mutant;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.render.JointedLimbs;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.18.2 third-person clips for the Mutants, with elbows, knees and a real squat. A clip is a run of {@link #at} keys; each key
 * starts as a copy of the one before, so it only names what changes. Radians: an arm or leg x below 0 swings forward and up, the
 * right arm's z above 0 (the left's below) lifts it sideways, body x above 0 leans forward from the hips, body y above 0 brings the
 * right shoulder forward. {@link #squat} lowers the hips by that many pixels and bends the knees to keep the feet down.
 * {@link #AIM} as an arm x follows the look.
 */
public final class MutantClip {
	public static final float AIM = 99f;
	private static final int RA = 1, LA = 4, BX = 7, BY = 8, RL = 9, LL = 12, HX = 15, HY = 16, RE = 17, LE = 18, RK = 19, LK = 20, SQ = 21, RAIM = 22,
			LAIM = 23, COLS = 24;

	private final List<float[]> keys = new ArrayList<>();
	private float fadeIn = 2f, fadeOut = 4f;
	private boolean hold;

	/** The next key, at {@code tick}. */
	public MutantClip at(float tick) {
		float[] k = keys.isEmpty() ? new float[COLS] : keys.get(keys.size() - 1).clone();
		k[0] = tick;
		keys.add(k);
		return this;
	}

	private MutantClip set(int col, float... v) {
		System.arraycopy(v, 0, keys.get(keys.size() - 1), col, v.length);
		return this;
	}

	public MutantClip ra(float x, float y, float z) {
		return set(RA, x == AIM ? 0f : x, y, z).set(RAIM, x == AIM ? 1f : 0f);
	}

	public MutantClip la(float x, float y, float z) {
		return set(LA, x == AIM ? 0f : x, y, z).set(LAIM, x == AIM ? 1f : 0f);
	}

	public MutantClip body(float x, float y) {
		return set(BX, x, y);
	}

	public MutantClip rl(float x, float y, float z) {
		return set(RL, x, y, z);
	}

	public MutantClip ll(float x, float y, float z) {
		return set(LL, x, y, z);
	}

	/** Added to the look. */
	public MutantClip head(float x, float y) {
		return set(HX, x, y);
	}

	public MutantClip elbows(float right, float left) {
		return set(RE, right, left);
	}

	public MutantClip knees(float right, float left) {
		return set(RK, right, left);
	}

	public MutantClip squat(float px) {
		return set(SQ, px);
	}

	public MutantClip fade(float in, float out) {
		fadeIn = in;
		fadeOut = out;
		return this;
	}

	/** Stays on the last key instead of ending. */
	public MutantClip hold() {
		hold = true;
		return this;
	}

	public float length() {
		return keys.get(keys.size() - 1)[0];
	}

	/** Poses the model {@code tick} ticks in; false when the clip isn't playing then. */
	public boolean apply(HumanoidModel<?> m, float tick, float strength) {
		if (tick < 0f || !hold && tick > length()) {
			return false;
		}
		float w = Mth.clamp(Math.min(tick / fadeIn, hold ? 1f : (length() - tick) / fadeOut), 0f, 1f) * strength;
		pose(m, sample(Math.min(tick, length())), w, 1f);
		return true;
	}

	/** The pose at {@code tick} (held before the first and after the last key), for {@link #blend} and {@link #pose}. */
	public float[] poseAt(float tick) {
		return sample(Mth.clamp(tick, 0f, length()));
	}

	public static float[] blend(float[] a, float[] b, float t) {
		float[] out = new float[COLS];
		for (int k = 1; k < COLS; k++) {
			out[k] = Mth.lerp(t, a[k], b[k]);
		}
		return out;
	}

	/** {@code legs} 0 leaves the legs to the walk. */
	public static void pose(HumanoidModel<?> m, float[] p, float w, float legs) {
		float aim = m.head.xRot - Mth.HALF_PI;
		HipBend.pitch(m, w, p[BX]);
		float yaw = p[BY] * w;
		m.body.yRot = Mth.lerp(w, m.body.yRot, p[BY]);
		m.rightArm.x = Mth.lerp(w, m.rightArm.x, -5f * Mth.cos(yaw));
		m.leftArm.x = Mth.lerp(w, m.leftArm.x, 5f * Mth.cos(yaw));
		m.rightArm.z -= 5f * Mth.sin(yaw);
		m.leftArm.z += 5f * Mth.sin(yaw);
		turn(m.rightArm, p, RA, w, Mth.lerp(p[RAIM], p[RA], aim), Mth.lerp(p[RAIM], p[RA + 1], m.head.yRot + p[RA + 1]));
		turn(m.leftArm, p, LA, w, Mth.lerp(p[LAIM], p[LA], aim), Mth.lerp(p[LAIM], p[LA + 1], m.head.yRot + p[LA + 1]));
		float drop = p[SQ] * legs;
		float bend = (float) Math.acos(Mth.clamp(1f - drop / 12f, -1f, 1f));
		turn(m.rightLeg, p, RL, w * legs, p[RL] - bend, p[RL + 1]);
		turn(m.leftLeg, p, LL, w * legs, p[LL] - bend, p[LL + 1]);
		for (ModelPart part : new ModelPart[] { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg }) {
			part.y += drop * w;
		}
		m.head.xRot += p[HX] * w;
		m.head.yRot += p[HY] * w;
		m.hat.copyFrom(m.head);
		joint(JointedLimbs.RIGHT_ARM, -p[RE] * w);
		joint(JointedLimbs.LEFT_ARM, -p[LE] * w);
		joint(JointedLimbs.RIGHT_LEG, (p[RK] + 2f * bend) * w * legs);
		joint(JointedLimbs.LEFT_LEG, (p[LK] + 2f * bend) * w * legs);
	}

	private static void turn(ModelPart part, float[] p, int col, float w, float x, float y) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, p[col + 2]);
	}

	private static void joint(int limb, float angle) {
		JointedLimbs.setJoint(limb, Math.abs(angle) > 0.002f ? new Quaternionf().rotationX(angle) : null);
	}

	private float[] sample(float tick) {
		float[] a = keys.get(0);
		for (float[] b : keys) {
			if (tick <= b[0]) {
				float t = b == a ? 1f : (tick - a[0]) / Math.max(1e-4f, b[0] - a[0]);
				return blend(a, b, t * t * (3f - 2f * t));
			}
			a = b;
		}
		return a.clone();
	}
}
