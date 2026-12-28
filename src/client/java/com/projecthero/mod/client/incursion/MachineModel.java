package com.projecthero.mod.client.incursion;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** v0.18.11: Doom's machine that holds two Earths apart, box by box as in the previews (sizes in sixteenths, its foot at the origin). */
final class MachineModel {
	/** What has eaten how much of the point: over 1 it is gone, near 1 it is black. */
	interface Eaten {
		float at(float x, float y, float z);
	}

	private static final float[] DARK = { .055f, .06f, .07f }, STEEL = { .13f, .14f, .155f }, GREEN = { .02f, .11f, .05f }, GOLD = { .42f, .29f, .09f }, COLD = { .03f, .08f, .12f };
	private final VertexConsumer c;
	private final PoseStack.Pose pose;
	private final int light;
	private final Eaten eaten;

	private MachineModel(VertexConsumer c, PoseStack.Pose pose, int light, Eaten eaten) {
		this.c = c;
		this.pose = pose;
		this.light = light;
		this.eaten = eaten;
	}

	/** {@code on} 0..1 how it glows, {@code spin} radians, {@code open} how far the three arms lean out. */
	static void draw(VertexConsumer c, PoseStack.Pose pose, Matrix4f m, float on, float spin, float open, int light, Eaten eaten) {
		new MachineModel(c, pose, light, eaten).all(m, on, spin, open);
	}

	/** On somebody's back: {@code body} is their upper body's own space (sixteenths, y down), with two straps. */
	static void onBack(VertexConsumer c, PoseStack.Pose pose, Matrix4f body, float on, float spin, int light) {
		MachineModel w = new MachineModel(c, pose, light, null);
		float[] strap = { .09f, .07f, .05f };
		Matrix4f px = new Matrix4f(body).scale(16);
		for (int x = -1; x <= 1; x += 2) {
			w.box(px, x * 3 - .7f, -.3f, -2.6f, 1.4f, 10.3f, .4f, strap, 0);
			w.box(px, x * 3 - .7f, -.45f, -2.6f, 1.4f, .35f, 5.6f, strap, 0);
		}
		w.all(new Matrix4f(body).translate(0, 13.4f, 8.4f).scale(11.5f, -11.5f, -11.5f), on, spin, .2f);
	}

	private void all(Matrix4f m, float on, float spin, float open) {
		float[] hot = { .3f * (.35f + 1.5f * on), .7f * (.35f + 1.5f * on), .35f + 1.5f * on };
		box(m, -7, 0, -7, 14, 2, 14, DARK, 0);
		box(m, -6, 2, -6, 12, 1.5f, 12, STEEL, 0);
		box(m, -7.2f, .6f, -3, 14.4f, .8f, 6, GOLD, 0);
		box(m, -3, .6f, -7.2f, 6, .8f, 14.4f, GOLD, 0);
		box(m, -4, 3.5f, -4, 8, 2, 8, GREEN, 0);
		for (int x = -1; x <= 1; x += 2) {
			for (int z = -1; z <= 1; z += 2) {
				box(m, x * 5 - .8f, 3.5f, z * 5 - .8f, 1.6f, 13, 1.6f, STEEL, 0);
				box(m, x * 5 - 1, 9, z * 5 - 1, 2, 1, 2, GOLD, 0);
			}
		}
		box(m, -2.6f, 5.5f, -2.6f, 5.2f, 9, 5.2f, Hex.mix(COLD, hot, .25f + .75f * on), .15f + on * .85f);
		for (float y : new float[] { 6.6f, 9.6f, 12.6f }) {
			box(m, -3, y, -3, 6, .8f, 6, DARK, 0);
		}
		box(m, -6, 16.5f, -6, 12, 1.4f, 12, DARK, 0);
		box(m, -3.4f, 17.9f, -3.4f, 6.8f, 1.2f, 6.8f, GOLD, 0);
		for (int i = 0; i < 3; i++) {
			Matrix4f a = new Matrix4f(m).rotateY(i * 2.094f + spin).translate(0, 19 / 16f, 4.6f / 16).rotateX(.38f * open);
			box(a, -1, 0, -.7f, 2, 7, 1.4f, STEEL, 0);
			box(a, -.6f, 5.6f, -1.2f, 1.2f, 2.6f, 1.2f, hot, .2f + on * .8f);
		}
		for (int i = 0; i < 10; i++) {
			Matrix4f a = new Matrix4f(m).rotateY(i * .6283f - spin * 1.7f).translate(0, 10.4f / 16, 6.6f / 16);
			box(a, -1.4f, -.7f, -.6f, 2.8f, 1.4f, 1.2f, i % 2 == 1 ? GOLD : STEEL, 0);
		}
	}

	private void box(Matrix4f m, float x, float y, float z, float w, float h, float d, float[] col, float lit) {
		if (eaten == null) {
			cube(m, x, y, z, w, h, d, col, lit);
			return;
		}
		int nx = Math.max(1, Math.round(w / 2)), ny = Math.max(1, Math.round(h / 2)), nz = Math.max(1, Math.round(d / 2));
		for (int i = 0; i < nx; i++) {
			for (int j = 0; j < ny; j++) {
				for (int k = 0; k < nz; k++) {
					Vector3f p = m.transformPosition(new Vector3f((x + w * (i + .5f) / nx) / 16, (y + h * (j + .5f) / ny) / 16, (z + d * (k + .5f) / nz) / 16));
					float e = eaten.at(p.x, p.y, p.z) + (Hex.hash(Math.round(p.x * 41), Math.round(p.y * 43), Math.round(p.z * 47)) - .5f) * .3f;
					if (e < 1) {
						cube(m, x + w * i / nx, y + h * j / ny, z + d * k / nz, w / nx, h / ny, d / nz, e > .72f ? new float[] { .008f, .013f, .01f } : col, e > .72f ? 0 : lit);
					}
				}
			}
		}
	}

	private static float shown(float v) {
		return Mth.clamp((float) Math.pow(Math.max(0, v), .4545f) * 1.12f, 0, 1);
	}

	private void cube(Matrix4f m, float x, float y, float z, float w, float h, float d, float[] col, float lit) {
		int rgb = 0xFF000000 | (int) (255 * shown(col[0])) << 16 | (int) (255 * shown(col[1])) << 8 | (int) (255 * shown(col[2]));
		int l = lit <= 0 ? light : LightTexture.pack(Math.max(LightTexture.block(light), Math.min(15, Math.round(6 + 10 * lit))), Math.max(LightTexture.sky(light), Math.min(15, Math.round(15 * lit))));
		Vector3f[] p = new Vector3f[8];
		for (int i = 0; i < 8; i++) {
			p[i] = m.transformPosition(new Vector3f((x + ((i & 1) != 0 ? w : 0)) / 16, (y + ((i & 2) != 0 ? h : 0)) / 16, (z + ((i & 4) != 0 ? d : 0)) / 16));
		}
		Vector3f mid = new Vector3f(p[0]).add(p[7]).mul(.5f);
		quad(p[0], p[1], p[3], p[2], mid, rgb, l);
		quad(p[4], p[5], p[7], p[6], mid, rgb, l);
		quad(p[0], p[4], p[6], p[2], mid, rgb, l);
		quad(p[1], p[5], p[7], p[3], mid, rgb, l);
		quad(p[0], p[1], p[5], p[4], mid, rgb, l);
		quad(p[2], p[3], p[7], p[6], mid, rgb, l);
	}

	private void quad(Vector3f a, Vector3f b, Vector3f d, Vector3f e, Vector3f mid, int rgb, int l) {
		Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(e).sub(a)).normalize();
		if (n.dot(new Vector3f(a).add(d).mul(.5f).sub(mid)) < 0) {
			n.negate();
		}
		for (Vector3f q : new Vector3f[] { a, b, d, e }) {
			c.addVertex(pose, q.x, q.y, q.z).setColor(rgb).setUv(.5f, .5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, n.x, n.y, n.z);
		}
	}
}
