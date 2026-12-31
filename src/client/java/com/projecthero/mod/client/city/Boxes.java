package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;

/** City v2 part 6: textured boxes in block units, every face cut from one area of the texture. */
final class Boxes {
	private final PoseStack.Pose pose;
	private final VertexConsumer out;
	private final int light;
	private final int overlay;
	private final float size;
	private int tint = -1;

	Boxes(PoseStack stack, VertexConsumer out, int light, int overlay, int size) {
		this.pose = stack.last();
		this.out = out;
		this.light = light;
		this.overlay = overlay;
		this.size = size;
	}

	Boxes(PoseStack stack, VertexConsumer out, int light, int size) {
		this(stack, out, light, OverlayTexture.NO_OVERLAY, size);
	}

	/** Everything from here on in this colour. */
	Boxes tint(int argb) {
		tint = argb;
		return this;
	}

	/** The faces show the texture at 16 pixels a block, starting at (u, v). */
	Boxes box(double x0, double y0, double z0, double x1, double y1, double z1, float u, float v) {
		float w = (float) (x1 - x0) * 16;
		float h = (float) (y1 - y0) * 16;
		float d = (float) (z1 - z0) * 16;
		return faces(x0, y0, z0, x1, y1, z1, new float[] {u, v, w, h}, new float[] {u, v, d, h}, new float[] {u, v, w, d});
	}

	/** Like {@link #box}, for something wider or longer than its {@code w} by {@code d} pixels on the texture: as many boxes side by side as it takes. */
	Boxes tiles(double x0, double y0, double z0, double x1, double y1, double z1, float u, float v, float w, float d) {
		for (double x = x0; x < x1 - 1.0e-4; x += w / 16) {
			for (double z = z0; z < z1 - 1.0e-4; z += d / 16) {
				box(x, y0, z, Math.min(x1, x + w / 16), y1, Math.min(z1, z + d / 16), u, v);
			}
		}
		return this;
	}

	/** Every face shows the whole area. */
	Boxes area(double x0, double y0, double z0, double x1, double y1, double z1, float u, float v, float w, float h) {
		float[] a = {u, v, w, h};
		return faces(x0, y0, z0, x1, y1, z1, a, a, a);
	}

	private Boxes faces(double ax, double ay, double az, double bx, double by, double bz, float[] fz, float[] fx, float[] fy) {
		float x0 = (float) ax;
		float y0 = (float) ay;
		float z0 = (float) az;
		float x1 = (float) bx;
		float y1 = (float) by;
		float z1 = (float) bz;
		quad(fz, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		quad(fz, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		quad(fx, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
		quad(fx, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
		quad(fy, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		quad(fy, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
		return this;
	}

	private void quad(float[] t, float nx, float ny, float nz, float... p) {
		float u0 = t[0] / size;
		float v0 = t[1] / size;
		float u1 = (t[0] + t[2]) / size;
		float v1 = (t[1] + t[3]) / size;
		float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
		for (int i = 0; i < 4; i++) {
			out.addVertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).setColor(tint).setUv(uv[i][0], uv[i][1]).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
		}
	}
}
