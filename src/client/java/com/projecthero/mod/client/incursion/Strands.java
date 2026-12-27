package com.projecthero.mod.client.incursion;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11: solid things without a picture of their own: threads of web, struts and boxes in one colour. */
final class Strands {
	static final RenderType TYPE = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
	static final int WEB = 0xE4E8EE, BRIGHT = LightTexture.FULL_BRIGHT;

	private final VertexConsumer c;
	private final PoseStack.Pose m;

	Strands(VertexConsumer c, PoseStack.Pose m) {
		this.c = c;
		this.m = m;
	}

	private void quad(Vector3f a, Vector3f b, Vector3f d, Vector3f e, int rgb, int light) {
		Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
		n = n.lengthSquared() < 1e-14f ? n.set(0, 1, 0) : n.normalize();
		for (Vector3f p : new Vector3f[] { a, b, d, e }) {
			c.addVertex(m, p.x, p.y, p.z).setColor(0xFF000000 | rgb).setUv(.5f, .5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, n.x, n.y, n.z);
		}
	}

	/** A square bar from {@code a} to {@code b}, half as thick as {@code w0} at one end and {@code w1} at the other. */
	void bar(Vector3f a, Vector3f b, float w0, float w1, int rgb, int light) {
		Vector3f z = new Vector3f(b).sub(a);
		if (z.lengthSquared() < 1e-10f) {
			return;
		}
		z.normalize();
		Vector3f x = new Vector3f(Math.abs(z.y) > .95f ? 1 : 0, Math.abs(z.y) > .95f ? 0 : 1, 0).cross(z).normalize(), y = new Vector3f(z).cross(x);
		box(a, b, x, y, w0, w0, w1, w1, rgb, light);
	}

	private void box(Vector3f a, Vector3f b, Vector3f x, Vector3f y, float ax, float ay, float bx, float by, int rgb, int light) {
		Vector3f[] p = new Vector3f[8];
		for (int i = 0; i < 4; i++) {
			float s = i == 0 || i == 3 ? -1 : 1, t = i < 2 ? -1 : 1;
			p[i] = new Vector3f(a).add(x.x * s * ax + y.x * t * ay, x.y * s * ax + y.y * t * ay, x.z * s * ax + y.z * t * ay);
			p[i + 4] = new Vector3f(b).add(x.x * s * bx + y.x * t * by, x.y * s * bx + y.y * t * by, x.z * s * bx + y.z * t * by);
		}
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			quad(p[i], p[j], p[j + 4], p[i + 4], rgb, light);
		}
		quad(p[3], p[2], p[1], p[0], rgb, light);
		quad(p[4], p[5], p[6], p[7], rgb, light);
	}

	/** A box in the frame {@code o} + x along {@code r}, y up, z along {@code f}. */
	void box(Vector3f o, Vector3f r, Vector3f f, float x0, float x1, float y0, float y1, float z0, float z1, int rgb, int light) {
		float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
		Vector3f a = new Vector3f(o).add(r.x * cx + f.x * z0, cy + r.y * cx + f.y * z0, r.z * cx + f.z * z0), b = new Vector3f(o).add(r.x * cx + f.x * z1, cy + r.y * cx + f.y * z1, r.z * cx + f.z * z1);
		box(a, b, r, new Vector3f(0, 1, 0), (x1 - x0) / 2, (y1 - y0) / 2, (x1 - x0) / 2, (y1 - y0) / 2, rgb, light);
	}

	/** A thread that sags a little; {@code grow} 0..1 = how much of it is there. */
	void thread(Vector3f a, Vector3f b, float grow, float w, float sag, int light) {
		Vector3f e = new Vector3f(a).lerp(b, grow), last = a;
		float deep = sag * a.distance(e);
		for (int i = 1; i <= 8; i++) {
			float u = i / 8f;
			Vector3f p = new Vector3f(a).lerp(e, u).add(0, -(float) Math.sin(u * Math.PI) * deep, 0);
			bar(last, p, w, w, WEB, light);
			last = p;
		}
	}

	/** A round web spread at {@code c}, its rim {@code r} away, square to {@code x} and {@code y}. */
	void web(Vector3f c, Vector3f x, Vector3f y, float r, float turn, float w, int light) {
		int n = 10;
		Vector3f[][] p = new Vector3f[3][n];
		for (int k = 0; k < 3; k++) {
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n + turn;
				float q = r * (k + 1) / 3 * (k == 2 ? .92f + .16f * Hex.hash(i, 3, 5) : 1), cs = (float) Math.cos(a) * q, sn = (float) Math.sin(a) * q;
				p[k][i] = new Vector3f(c).add(x.x * cs + y.x * sn, x.y * cs + y.y * sn, x.z * cs + y.z * sn);
			}
		}
		for (int i = 0; i < n; i++) {
			bar(c, p[2][i], w, w, WEB, light);
			for (int k = 0; k < 3; k++) {
				bar(p[k][i], p[k][(i + 1) % n], w * .7f, w * .7f, WEB, light);
			}
		}
	}

	static Vector3f f(net.minecraft.world.phys.Vec3 v) {
		return v.toVector3f();
	}
}
