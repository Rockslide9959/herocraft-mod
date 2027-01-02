package com.projecthero.mod.client.symbiote.suitup;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.client.fpbody.CullingBufferSource;

import net.minecraft.client.renderer.texture.OverlayTexture;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** v0.18.12: draws flat coloured squares given in the wearer's body space ({@link GooCells}); faces that point away are left out. */
final class GooPen {
	final Matrix4f world = new Matrix4f();
	VertexConsumer out;
	int light;
	boolean cull;
	final int[] tones;
	/** "Up", in the space the vertices are given in: goo carries its own painted light, so every face of it is lit the same. */
	final Vector3f up = new Vector3f();
	int faces;
	/** The wearer looks out of this body (first person): nothing right at the lens. */
	boolean inside;
	private final Vector3f v = new Vector3f();

	GooPen(PoseStack pose, VertexConsumer out, int light, int[] tones, boolean cull) {
		world.set(pose.last().pose()).scale(1f / 16f, -1f / 16f, 1f / 16f).translate(0f, -24f, 0f);
		pose.last().transformNormal(0f, -1f, 0f, up);
		this.out = out;
		this.light = light;
		this.tones = tones;
		this.cull = cull;
	}

	void vertex(float x, float y, float z, int colour, float nx, float ny, float nz) {
		out.addVertex(x, y, z, colour, .5f, .5f, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
	}

	private final float[] q = new float[12];

	/** One goo square; {@code n} its outward normal (body space). */
	void quad(float[] a, float[] b, float[] c, float[] d, float nx, float ny, float nz) {
		put(0, a);
		put(3, b);
		put(6, c);
		put(9, d);
		if (cull) {
			world.transformDirection(v.set(nx, ny, nz));
			if (v.x * q[0] + v.y * q[1] + v.z * q[2] >= 0f) {
				return;
			}
		}
		int col = tones[Goo.tone(nx, ny, nz)];
		for (int i = 0; i < 12; i += 3) {
			vertex(q[i], q[i + 1], q[i + 2], col, up.x, up.y, up.z);
		}
		faces++;
	}

	private void put(int i, float[] p) {
		world.transformPosition(v.set(p[0], p[1], p[2]));
		q[i] = v.x;
		q[i + 1] = v.y;
		q[i + 2] = v.z;
	}

	/** A four-sided strand through {@code pts}. */
	void tube(float[][] pts, float... r) {
		int n = pts.length;
		if (inside) { // a whole strand or none: no cut-off tips floating before the eyes
			for (float[] p : pts) {
				world.transformPosition(v.set(p[0], p[1], p[2]));
				if (v.lengthSquared() < .42f * .42f || CullingBufferSource.hides(v.x, v.y, v.z, 0, 0, 0)) {
					return;
				}
			}
		}
		float ux = 0, uy = 0, uz = 0;
		float[][] last = null;
		for (int i = 0; i < n; i++) {
			float[] p = pts[i], a = pts[Math.max(0, i == n - 1 ? i - 1 : i)], b = pts[i == n - 1 ? i : i + 1];
			float[] t = Goo.nrm(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
			float[] u;
			if (i == 0) {
				u = Math.abs(t[1]) < .9f ? Goo.nrm(-t[2], 0, t[0]) : Goo.nrm(0, t[2], -t[1]);
			} else {
				float d = ux * t[0] + uy * t[1] + uz * t[2];
				u = Goo.nrm(ux - t[0] * d, uy - t[1] * d, uz - t[2] * d);
			}
			ux = u[0];
			uy = u[1];
			uz = u[2];
			float bx = t[1] * uz - t[2] * uy, by = t[2] * ux - t[0] * uz, bz = t[0] * uy - t[1] * ux;
			float[][] ring = new float[4][];
			float w = r[i] * .7071f;
			for (int k = 0; k < 4; k++) {
				float c = k == 0 || k == 3 ? w : -w, s = k < 2 ? w : -w;
				ring[k] = new float[] { p[0] + ux * c + bx * s, p[1] + uy * c + by * s, p[2] + uz * c + bz * s };
			}
			if (last == null) {
				quad(ring[0], ring[1], ring[2], ring[3], -t[0], -t[1], -t[2]);
			} else {
				for (int k = 0; k < 4; k++) {
					int k2 = k + 1 & 3;
					float[] m = Goo.nrm(ring[k][0] + ring[k2][0] - 2 * p[0], ring[k][1] + ring[k2][1] - 2 * p[1], ring[k][2] + ring[k2][2] - 2 * p[2]);
					quad(last[k], last[k2], ring[k2], ring[k], m[0], m[1], m[2]);
				}
				if (i == n - 1) {
					quad(ring[0], ring[1], ring[2], ring[3], t[0], t[1], t[2]);
				}
			}
			last = ring;
		}
	}
}
