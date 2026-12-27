package com.projecthero.mod.client.incursion;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.18.11: how a figure stands. Arms and legs are straight and given as the direction they point in: {to their right, up, forward}.
 * {@code head} is {up, left, tilt}; {@code twist}, {@code bend} (forwards) and {@code side} turn the upper body at the hip.
 */
public record ScenePose(float[] ra, float[] la, float[] rl, float[] ll, float[] head, float twist, float bend, float side) {
	private static final float[] NONE = { 0, 0, 0 };
	public static final ScenePose REST = new ScenePose(new float[] { .12f, -1, .05f }, new float[] { -.12f, -1, .05f }, new float[] { .04f, -1, 0 },
			new float[] { -.04f, -1, 0 }, NONE, 0, 0, 0);

	public static float[] v(double a, double b, double c) {
		return new float[] { (float) a, (float) b, (float) c };
	}

	public ScenePose arms(float[] right, float[] left) {
		return new ScenePose(right, left, rl, ll, head, twist, bend, side);
	}

	public ScenePose legs(float[] right, float[] left) {
		return new ScenePose(ra, la, right, left, head, twist, bend, side);
	}

	public ScenePose head(double up, double left, double tilt) {
		return new ScenePose(ra, la, rl, ll, v(up, left, tilt), twist, bend, side);
	}

	public ScenePose body(double twist, double bend, double side) {
		return new ScenePose(ra, la, rl, ll, head, (float) twist, (float) bend, (float) side);
	}

	public static ScenePose mix(ScenePose a, ScenePose b, float u) {
		if (u <= 0) {
			return a;
		}
		if (u >= 1) {
			return b;
		}
		return new ScenePose(Hex.mix(a.ra, b.ra, u), Hex.mix(a.la, b.la, u), Hex.mix(a.rl, b.rl, u), Hex.mix(a.ll, b.ll, u), Hex.mix(a.head, b.head, u),
				Mth.lerp(u, a.twist, b.twist), Mth.lerp(u, a.bend, b.bend), Mth.lerp(u, a.side, b.side));
	}

	private static Matrix3f limb(float[] d) {
		float l = Mth.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
		return new Matrix3f().rotationX((float) Math.atan2(-d[2] / l, -d[1] / l)).rotateZ((float) Math.asin(Mth.clamp(d[0] / l, -1, 1)));
	}

	private static void turn(ModelPart p, Matrix3f m) {
		Vector3f e = m.getEulerAnglesZYX(new Vector3f());
		p.xRot = e.x;
		p.yRot = e.y;
		p.zRot = e.z;
	}

	/** Poses {@code m}; its lower foot stands on the ground unless {@code air}. */
	public void apply(HumanoidModel<?> m, boolean air) {
		Matrix3f right = limb(rl), left = limb(ll);
		float low = -99;
		if (!air) {
			for (Matrix3f l : new Matrix3f[] { right, left }) {
				for (int i = 0; i < 4; i++) {
					low = Math.max(low, 12 + l.transform(new Vector3f(i % 2 == 0 ? -2 : 2, 12, i < 2 ? -2 : 2)).y);
				}
			}
		}
		float dy = air ? 0 : 24 - low;
		turn(m.rightLeg, right);
		m.rightLeg.setPos(-1.9f, 12 + dy, 0);
		turn(m.leftLeg, left);
		m.leftLeg.setPos(1.9f, 12 + dy, 0);
		Matrix3f t = new Matrix3f().rotationZYX(side, twist, bend);
		at(m.body, t, 0, 0, dy);
		at(m.head, t, 0, 0, dy);
		at(m.rightArm, t, -5, 2, dy);
		at(m.leftArm, t, 5, 2, dy);
		turn(m.body, t);
		turn(m.head, new Matrix3f(t).rotateZYX(head[2], head[1], -head[0]));
		turn(m.rightArm, new Matrix3f(t).mul(limb(ra)));
		turn(m.leftArm, new Matrix3f(t).mul(limb(la)));
		m.hat.copyFrom(m.head);
		if (m instanceof PlayerModel<?> p) {
			p.jacket.copyFrom(p.body);
			p.rightSleeve.copyFrom(p.rightArm);
			p.leftSleeve.copyFrom(p.leftArm);
			p.rightPants.copyFrom(p.rightLeg);
			p.leftPants.copyFrom(p.leftLeg);
		}
	}

	private static void at(ModelPart p, Matrix3f t, float x, float y, float dy) {
		Vector3f v = t.transform(new Vector3f(x, y - 12, 0));
		p.setPos(v.x, v.y + 12 + dy, v.z);
	}
}
