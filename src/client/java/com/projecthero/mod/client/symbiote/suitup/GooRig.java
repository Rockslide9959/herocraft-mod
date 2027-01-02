package com.projecthero.mod.client.symbiote.suitup;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

import org.joml.Matrix3f;

/** v0.18.12: where the wearer's head, body, arms and legs are this frame, in the body space of {@link GooCells}. */
final class GooRig {
	/** Per part: a 3x3 (row major) and an offset -- point = m * (local to the pivot) + t. */
	final float[][] m = new float[6][9];
	final float[][] t = new float[6][3];
	final boolean[] shown = new boolean[6];
	private final GooCells cells = GooCells.get();
	private final Matrix3f rot = new Matrix3f();

	void take(PlayerModel<?> model, boolean slim) {
		part(0, model.head, 0f);
		part(1, model.body, 0f);
		part(2, model.rightArm, slim ? 1.3f : 0f);
		part(3, model.leftArm, slim ? -1.3f : 0f);
		part(4, model.rightLeg, 0f);
		part(5, model.leftLeg, 0f);
	}

	/** {@code inner}: a slim arm is squeezed toward its (raised) inner edge, as the suit itself is; 0 = leave it. */
	private void part(int p, ModelPart q, float inner) {
		shown[p] = q.visible && !q.skipDraw;
		rot.rotationZYX(q.zRot, q.yRot, q.xRot);
		float[] a = m[p];
		// joml is column major; the model's y points down, ours up
		a[0] = rot.m00 * q.xScale;
		a[1] = -rot.m10 * q.yScale;
		a[2] = rot.m20 * q.zScale;
		a[3] = -rot.m01 * q.xScale;
		a[4] = rot.m11 * q.yScale;
		a[5] = -rot.m21 * q.zScale;
		a[6] = rot.m02 * q.xScale;
		a[7] = -rot.m12 * q.yScale;
		a[8] = rot.m22 * q.zScale;
		t[p][0] = q.x;
		t[p][1] = 24f - q.y;
		t[p][2] = q.z;
		if (inner != 0f) {
			float k = 3.6f / 4.6f, off = inner * (1f - k);
			t[p][0] += a[0] * off;
			t[p][1] += a[3] * off;
			t[p][2] += a[6] * off;
			a[0] *= k;
			a[3] *= k;
			a[6] *= k;
		}
	}

	float[] at(int p, float x, float y, float z) {
		float[] a = m[p], o = GooCells.PIVOT[p], q = t[p];
		x -= o[0];
		y -= o[1];
		z -= o[2];
		return new float[] { a[0] * x + a[1] * y + a[2] * z + q[0], a[3] * x + a[4] * y + a[5] * z + q[1], a[6] * x + a[7] * y + a[8] * z + q[2] };
	}

	float[] dir(int p, float x, float y, float z) {
		float[] a = m[p];
		return new float[] { a[0] * x + a[1] * y + a[2] * z, a[3] * x + a[4] * y + a[5] * z, a[6] * x + a[7] * y + a[8] * z };
	}

	/** A point {@code h} px above square {@code k}. */
	float[] on(int k, float h) {
		int p = cells.part[k];
		float[] b = GooCells.BOX[p];
		float fx = (cells.x[k] - b[0]) / b[3], fy = (cells.y[k] - b[1]) / b[4], fz = (cells.z[k] - b[2]) / b[5];
		return at(p, cells.x[k] + h * (2 * fx - 1), cells.y[k] + h * (2 * fy - 1), cells.z[k] + h * (2 * fz - 1));
	}
}
