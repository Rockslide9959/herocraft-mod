package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the shapes the Sentry Age wheel weapons are drawn from ({@link BarrierRenderer}, {@link ArsenalRenderer}). */
final class SentryAgeDraw {
	static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");

	private SentryAgeDraw() {
	}

	static void put(VertexConsumer vc, Matrix4f m, Vec3 v, int rgb, float alpha) {
		vc.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0f, 1f));
	}

	/** A quad seen from both sides. */
	static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alpha) {
		put(vc, m, a, rgb, alpha);
		put(vc, m, b, rgb, alpha);
		put(vc, m, c, rgb, alpha);
		put(vc, m, d, rgb, alpha);
		put(vc, m, d, rgb, alpha);
		put(vc, m, c, rgb, alpha);
		put(vc, m, b, rgb, alpha);
		put(vc, m, a, rgb, alpha);
	}

	/** A filled ring (or disc, {@code r0} 0) round {@code c} in the plane of {@code u} and {@code v}, its two edges in their own colours. */
	static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, double r0, double r1, int sides, double turn, int rgb0, float a0, int rgb1, float a1) {
		for (int i = 0; i < sides; i++) {
			double p = turn + i * Math.PI * 2 / sides, q = turn + (i + 1) * Math.PI * 2 / sides;
			Vec3 dp = u.scale(Math.cos(p)).add(v.scale(Math.sin(p))), dq = u.scale(Math.cos(q)).add(v.scale(Math.sin(q)));
			Vec3 a = c.add(dp.scale(r0)), b = c.add(dq.scale(r0)), d = c.add(dp.scale(r1)), e = c.add(dq.scale(r1));
			put(vc, m, a, rgb0, a0);
			put(vc, m, b, rgb0, a0);
			put(vc, m, e, rgb1, a1);
			put(vc, m, d, rgb1, a1);
			put(vc, m, d, rgb1, a1);
			put(vc, m, e, rgb1, a1);
			put(vc, m, b, rgb0, a0);
			put(vc, m, a, rgb0, a0);
		}
	}

	/** A ball. */
	static void ball(VertexConsumer vc, Matrix4f m, Vec3 c, double r, int rows, int sides, int rgb, float alpha) {
		for (int j = 0; j < rows; j++) {
			double t0 = Math.PI * j / rows, t1 = Math.PI * (j + 1) / rows;
			for (int i = 0; i < sides; i++) {
				double p = i * Math.PI * 2 / sides, q = (i + 1) * Math.PI * 2 / sides;
				quad(vc, m, on(c, r, t0, p), on(c, r, t0, q), on(c, r, t1, q), on(c, r, t1, p), rgb, alpha);
			}
		}
	}

	private static Vec3 on(Vec3 c, double r, double t, double p) {
		return c.add(Math.sin(t) * Math.cos(p) * r, Math.cos(t) * r, Math.sin(t) * Math.sin(p) * r);
	}

	/** A soft round puff facing the camera: full in the middle, nothing at the rim. */
	static void puff(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 toCamera, double r, int rgb, float alpha) {
		Vec3 n = toCamera.subtract(c);
		n = n.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : n.normalize();
		Vec3 u = n.cross(new Vec3(0, 1, 0));
		u = u.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : u.normalize();
		Vec3 v = u.cross(n);
		ring(vc, m, c, u, v, 0, r * 0.5, 10, 0, rgb, alpha, rgb, alpha * 0.7f);
		ring(vc, m, c, u, v, r * 0.5, r, 10, 0, rgb, alpha * 0.7f, rgb, 0f);
	}

	/** A solid lit box, {@code x0..z1} in blocks (white entity texture). */
	static void box(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
		face(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, rgb, light);
		face(vc, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, rgb, light);
		face(vc, pose, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, rgb, light);
		face(vc, pose, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, rgb, light);
		face(vc, pose, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, rgb, light);
		face(vc, pose, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, rgb, light);
	}

	private static void face(VertexConsumer vc, PoseStack.Pose pose, float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz, int rgb, int light) {
		corner(vc, pose, ax, ay, az, 0, 0, nx, ny, nz, rgb, light);
		corner(vc, pose, bx, by, bz, 0, 1, nx, ny, nz, rgb, light);
		corner(vc, pose, cx, cy, cz, 1, 1, nx, ny, nz, rgb, light);
		corner(vc, pose, dx, dy, dz, 1, 0, nx, ny, nz, rgb, light);
	}

	private static void corner(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, float nx, float ny, float nz, int rgb, int light) {
		vc.addVertex(pose, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
	}

	/** {@code a} to {@code b}, {@code k} 0..1. */
	static int mix(int a, int b, float k) {
		int r = (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255), l = (int) Mth.lerp(k, a & 255, b & 255);
		return r << 16 | g << 8 | l;
	}

	/** A steady random number 0..1 for piece {@code i}. */
	static float rnd(int seed, int i) {
		int h = seed * 73428767 ^ i * 912931;
		h ^= h >>> 13;
		h *= 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}
}
