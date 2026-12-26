package com.projecthero.mod.client.shangchi;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.eyebeam.EyeBeamRenderType;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi's Great Protector: the dragon itself, built along {@link DragonBody}'s line. A scaled body with a mane down its back, a
 * head with antlers, a working jaw and whiskers, four legs, and streams of wind and water winding round it. The Ten Rings sit on it like bands.
 */
final class DragonMesh {
	private static final ResourceLocation SCALES = ProjectHeroMod.id("textures/entity/shangchi/dragon_scales.png"),
			PARTS = ProjectHeroMod.id("textures/entity/shangchi/dragon_parts.png");
	private static final int LIGHT = LightTexture.FULL_BRIGHT, CUTS = 56, SIDES = 14;
	private static final double NECK = 0.75;
	// texture patches of dragon_parts: u, v, width, height (of 64)
	private static final float[] HIDE = { 0, 0, 32, 32 }, FACE = { 32, 0, 32, 16 }, MOUTH = { 32, 16, 32, 16 }, MANE = { 0, 32, 32, 32 }, HORN = { 32, 32, 16, 32 }, CLAW = { 48, 32, 16, 16 };

	private DragonMesh() {
	}

	/** One place along it: the middle, the way it swims, its right and its up, and how big it is there. */
	private record Rib(Vec3 at, Vec3 dir, Vec3 side, Vec3 up, float size) {
	}

	private static Rib rib(RingShape sh, double t, double s, float partial) {
		Vec3 at = DragonBody.point(sh, t, s, partial), dir = DragonBody.point(sh, t, s - 0.15, partial).subtract(DragonBody.point(sh, t, s + 0.15, partial));
		dir = dir.lengthSqr() < 1.0e-8 ? sh.b() : dir.normalize();
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? RingPaths.side(sh.b()) : side.normalize();
		// it grows out of the rings at his palms
		double out = DragonBody.nose(t) - s;
		return new Rib(at, dir, side, side.cross(dir), (float) Mth.clamp((out + 1.6) / 3.2, 0, 1));
	}

	static void draw(PoseStack pose, MultiBufferSource buffers, RingShape sh, double age, Vec3 eye, float partial, RingInk ink) {
		double t = age - sh.val();
		if (t <= 0) {
			return;
		}
		float alpha = (float) Mth.clamp((ShangTable.DRAGON_FLY + 5 - t) / 7, 0, 1) * (float) Mth.clamp(t / 2, 0, 1);
		if (alpha <= 0.01f) {
			return;
		}
		PoseStack.Pose at = pose.last();
		Rib[] ribs = new Rib[CUTS + 1];
		for (int i = 0; i <= CUTS; i++) {
			ribs[i] = rib(sh, t, NECK + (DragonBody.LENGTH - NECK) * i / CUTS, partial);
		}
		int white = Math.round(255 * alpha) << 24 | ink.tint(0.30f), hair = Math.round(255 * alpha) << 24 | ink.tint(0.85f);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(SCALES));
		for (int i = 0; i < CUTS; i++) {
			double s0 = NECK + (DragonBody.LENGTH - NECK) * i / CUTS, s1 = NECK + (DragonBody.LENGTH - NECK) * (i + 1) / CUTS;
			float g0 = DragonBody.girth(s0) * ribs[i].size, g1 = DragonBody.girth(s1) * ribs[i + 1].size;
			if (g0 < 0.02f && g1 < 0.02f) {
				continue;
			}
			for (int q = 0; q < SIDES; q++) {
				skin(vc, at, ribs[i], g0, q, (float) (s0 / 2.2), eye, white);
				skin(vc, at, ribs[i], g0, q + 1, (float) (s0 / 2.2), eye, white);
				skin(vc, at, ribs[i + 1], g1, q + 1, (float) (s1 / 2.2), eye, white);
				skin(vc, at, ribs[i + 1], g1, q, (float) (s1 / 2.2), eye, white);
			}
		}
		vc = buffers.getBuffer(RenderType.entityTranslucent(PARTS));
		mane(vc, at, sh, t, eye, hair, partial);
		legs(vc, at, sh, t, eye, white, partial);
		head(vc, pose, rib(sh, t, 0.55, partial), t, eye, white, hair);
		streams(buffers.getBuffer(EyeBeamRenderType.GLOW), at.pose(), sh, t, eye, alpha, partial, ink);
	}

	private static void skin(VertexConsumer vc, PoseStack.Pose at, Rib r, float g, int q, float v, Vec3 eye, int colour) {
		double a = Math.PI * 2 * q / SIDES; // 0 = the belly
		double sx = Math.sin(a), sy = -Math.cos(a);
		Vec3 n = r.side.scale(sx).add(r.up.scale(sy)), p = r.at.add(r.side.scale(sx * g)).add(r.up.scale(sy * g * 1.08));
		put(vc, at, p, eye, n, (float) q / SIDES, v, colour);
	}

	private static void put(VertexConsumer vc, PoseStack.Pose at, Vec3 p, Vec3 eye, Vec3 n, float u, float v, int colour) {
		// close to the eyes it thins out
		float near = (float) Mth.clamp((p.distanceTo(eye) - 0.7) / 1.6, 0, 1);
		colour = near >= 1 || eye == Vec3.ZERO ? colour : Math.round((colour >>> 24) * near) << 24 | colour & 0xFFFFFF;
		vc.addVertex(at.pose(), (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT)
				.setNormal(at, (float) n.x, (float) n.y, (float) n.z);
	}

	/** The mane down its back, streaming behind, and the plume at the tail. */
	private static void mane(VertexConsumer vc, PoseStack.Pose at, RingShape sh, double t, Vec3 eye, int colour, float partial) {
		for (int row = -1; row <= 1; row++) {
			for (double s = 0.7; s < DragonBody.LENGTH - 0.8; s += 0.34) {
				Rib a = rib(sh, t, s, partial), b = rib(sh, t, s + 0.42, partial);
				float g = DragonBody.girth(s), big = a.size * (s < 3 ? 1.15f : 0.62f) * (1 - 0.35f * Math.abs(row)) * (float) (0.55 + 0.45 * g / 0.7);
				double wave = Math.sin(s * 2.1 - t * 0.7 + row) * 0.22, open = row * (s < 3 ? 0.75 : 0.45) + wave * 0.4;
				Vec3 out = a.up.scale(Math.cos(open)).add(a.side.scale(Math.sin(open)));
				Vec3 r0 = a.at.add(out.scale(g * a.size * 0.96)), r1 = b.at.add(out.scale(DragonBody.girth(s + 0.42) * b.size * 0.96));
				Vec3 flow = out.scale(big * 0.75).subtract(a.dir.scale(big * 0.95)).add(a.side.scale(wave * big));
				strip(vc, at, r0, r1, r1.add(flow), r0.add(flow), new Vec3(0, 1, 0), eye, colour, (float) (s * 0.31 % 0.75));
			}
		}
		Rib e = rib(sh, t, DragonBody.LENGTH - 0.6, partial);
		for (int q = 0; q < 7; q++) {
			double a = q * Math.PI * 2 / 7;
			Vec3 out = e.up.scale(Math.cos(a)).add(e.side.scale(Math.sin(a)));
			Vec3 flow = e.dir.scale(-1.5 * e.size).add(out.scale((0.35 + 0.12 * Math.sin(t * 0.8 + q)) * e.size));
			Vec3 w = e.dir.cross(out).scale(0.2 * e.size), r = e.at.add(out.scale(0.05));
			strip(vc, at, r.subtract(w), r.add(w), r.add(w).add(flow), r.subtract(w).add(flow), out, eye, colour, q * 0.1f);
		}
	}

	/** A patch of mane: the root from {@code a} to {@code b}, the tips from {@code d} to {@code c}. */
	private static void strip(VertexConsumer vc, PoseStack.Pose at, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 n, Vec3 eye, int colour, float shift) {
		float u0 = (MANE[0] + shift * MANE[2]) / 64f, u1 = u0 + 8 / 64f, v0 = MANE[1] / 64f + 0.005f, v1 = (MANE[1] + MANE[3]) / 64f - 0.005f;
		put(vc, at, a, eye, n, u0, v0, colour);
		put(vc, at, b, eye, n, u1, v0, colour);
		put(vc, at, c, eye, n, u1, v1, colour);
		put(vc, at, d, eye, n, u0, v1, colour);
	}

	private static void legs(VertexConsumer vc, PoseStack.Pose at, RingShape sh, double t, Vec3 eye, int colour, float partial) {
		for (int i = 0; i < 4; i++) {
			double s = i < 2 ? 4.4 : 9.6;
			int k = i % 2 == 0 ? 1 : -1;
			Rib r = rib(sh, t, s, partial);
			if (r.size < 0.3f) {
				continue;
			}
			float g = DragonBody.girth(s), z = r.size;
			double swim = Math.sin(t * 0.55 + i * 1.7) * 0.35;
			Vec3 hip = r.at.add(r.side.scale(k * g * 0.8 * z)).subtract(r.up.scale(g * 0.45 * z));
			Vec3 knee = hip.add(r.side.scale(k * 0.42 * z)).subtract(r.up.scale(0.42 * z)).subtract(r.dir.scale((0.35 + swim) * z));
			Vec3 foot = knee.subtract(r.up.scale(0.5 * z)).add(r.dir.scale((0.42 - swim) * z));
			limb(vc, at, hip, knee, 0.2f * z, 0.15f * z, HIDE, eye, colour);
			limb(vc, at, knee, foot, 0.14f * z, 0.11f * z, HIDE, eye, colour);
			for (int c = -1; c <= 2; c++) {
				Vec3 way = c == 2 ? r.dir.scale(-0.26) : r.dir.scale(0.36).add(r.side.scale(c * 0.17));
				limb(vc, at, foot, foot.add(way.scale(z)).subtract(r.up.scale(0.14 * z)), 0.07f * z, 0.012f * z, CLAW, eye, colour);
			}
		}
	}

	/** A square post from {@code a} to {@code b}, tapering. */
	private static void limb(VertexConsumer vc, PoseStack.Pose at, Vec3 a, Vec3 b, float wa, float wb, float[] tex, Vec3 eye, int colour) {
		Vec3 d = b.subtract(a);
		if (d.lengthSqr() < 1.0e-6) {
			return;
		}
		d = d.normalize();
		Vec3 x = d.cross(Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), z = x.cross(d);
		float u0 = tex[0] / 64f, u1 = (tex[0] + tex[2]) / 64f - 0.004f, v0 = tex[1] / 64f + 0.004f, v1 = (tex[1] + tex[3]) / 64f - 0.004f;
		for (int q = 0; q < 4; q++) {
			double p = q * Math.PI / 2 + Math.PI / 4, n = p + Math.PI / 2, m = p + Math.PI / 4;
			Vec3 e0 = x.scale(Math.cos(p) * 1.414).add(z.scale(Math.sin(p) * 1.414)), e1 = x.scale(Math.cos(n) * 1.414).add(z.scale(Math.sin(n) * 1.414));
			Vec3 out = x.scale(Math.cos(m)).add(z.scale(Math.sin(m)));
			put(vc, at, a.add(e0.scale(wa)), eye, out, u0, v0, colour);
			put(vc, at, a.add(e1.scale(wa)), eye, out, u1, v0, colour);
			put(vc, at, b.add(e1.scale(wb)), eye, out, u1, v1, colour);
			put(vc, at, b.add(e0.scale(wb)), eye, out, u0, v1, colour);
		}
	}

	// ---------------------------------------------------------------- the head

	private static void head(VertexConsumer vc, PoseStack pose, Rib r, double t, Vec3 eye, int colour, int hair) {
		pose.pushPose();
		pose.translate(r.at.x - eye.x, r.at.y - eye.y, r.at.z - eye.z);
		// local: x to its right, y up, z back
		pose.mulPose(new Matrix4f((float) r.side.x, (float) r.side.y, (float) r.side.z, 0, (float) r.up.x, (float) r.up.y, (float) r.up.z, 0, (float) -r.dir.x, (float) -r.dir.y,
				(float) -r.dir.z, 0, 0, 0, 0, 1));
		float k = 0.115f * (0.35f + 0.65f * r.size);
		pose.scale(k, k, k);
		float open = (float) (0.30 + 0.32 * Math.max(0, Math.sin(Math.min(Math.PI, t * 0.22))) + 0.04 * Math.sin(t * 0.9));
		// skull, brow, snout, nose
		box(vc, pose, -5.5f, -3.5f, -7, 5.5f, 5.5f, 6, HIDE, FACE, colour);
		box(vc, pose, -6, 3.6f, -7.6f, 6, 6.2f, -2.5f, HIDE, HIDE, colour);
		box(vc, pose, -4, -1.6f, -17, 4, 3, -6.5f, HIDE, HIDE, colour);
		box(vc, pose, -4.5f, 1.6f, -18, 4.5f, 4.2f, -14.5f, HIDE, HIDE, colour);
		box(vc, pose, -3.9f, -3.2f, -16.8f, 3.9f, -1.5f, -6.5f, MOUTH, MOUTH, colour);
		// the jaw
		pose.pushPose();
		pose.translate(0, -2.6f, -4.5f);
		pose.mulPose(new Quaternionf().rotationX(open));
		box(vc, pose, -3.6f, -2.8f, -11.2f, 3.6f, -0.9f, 1.5f, HIDE, HIDE, colour);
		box(vc, pose, -3.2f, -0.9f, -10.9f, 3.2f, 0.5f, 0, MOUTH, MOUTH, colour);
		for (int q = -1; q <= 1; q++) { // the beard
			fin(vc, pose, q * 2.4f, -2.6f, -9f + Math.abs(q) * 3, q * 0.25f, -7.5f, 5.5f + (float) Math.sin(t * 0.7 + q), 2.6f, hair);
		}
		pose.popPose();
		for (int s = -1; s <= 1; s += 2) {
			// antlers: a long beam sweeping back with two tines
			Vector3f a = new Vector3f(s * 3.2f, 5.8f, 0), b = new Vector3f(s * 5.6f, 11, 6), c = new Vector3f(s * 7.6f, 13.5f, 15), d = new Vector3f(s * 6.6f, 17.5f, 9.5f), e = new Vector3f(s * 10.6f, 13, 9);
			post(vc, pose, a, b, 1.25f, 0.95f, colour);
			post(vc, pose, b, c, 0.95f, 0.2f, colour);
			post(vc, pose, b, d, 0.7f, 0.15f, colour);
			post(vc, pose, new Vector3f(b).lerp(c, 0.25f), e, 0.6f, 0.12f, colour);
			// ears and the ruff behind the cheeks
			for (int q = 0; q < 5; q++) {
				float y = 5 - q * 2.2f;
				fin(vc, pose, s * 5.2f, y, 3.5f, s * (0.9f + 0.1f * q), y * 0.6f, 11f + (float) Math.sin(t * 0.8 + q) * 1.2f, 3.2f, hair);
			}
		}
		pose.popPose();
	}

	/** A tuft from a point, streaming back by {@code back} and out sideways / down. */
	private static void fin(VertexConsumer vc, PoseStack pose, float x, float y, float z, float out, float down, float back, float w, int colour) {
		PoseStack.Pose at = pose.last();
		float u0 = (MANE[0] + 9 + Math.abs(y * 3) % 12) / 64f, u1 = u0 + 9 / 64f, v0 = MANE[1] / 64f + 0.005f, v1 = 1 - 0.005f;
		float ex = x + out * back * 0.55f, ey = y + down * 0.5f, ez = z + back;
		vertex(vc, at, x, y - w / 2, z, u0, v0, out, 0, 0, colour);
		vertex(vc, at, x, y + w / 2, z, u1, v0, out, 0, 0, colour);
		vertex(vc, at, ex, ey + w * 0.7f, ez, u1, v1, out, 0, 0, colour);
		vertex(vc, at, ex, ey - w * 0.7f, ez, u0, v1, out, 0, 0, colour);
	}

	private static void post(VertexConsumer vc, PoseStack pose, Vector3f a, Vector3f b, float wa, float wb, int colour) {
		limb(vc, pose.last(), new Vec3(a), new Vec3(b), wa, wb, HORN, Vec3.ZERO, colour);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose at, float x, float y, float z, float u, float v, float nx, float ny, float nz, int colour) {
		vc.addVertex(at.pose(), x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(at, nx, ny, nz);
	}

	/** A box with {@code side} on its left and right (its front edge at the patch's left) and {@code rest} everywhere else. */
	private static void box(VertexConsumer vc, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, float[] rest, float[] side, int colour) {
		PoseStack.Pose at = pose.last();
		float a = side[0] / 64f + 0.004f, b = (side[0] + side[2]) / 64f - 0.004f, c = side[1] / 64f + 0.004f, d = (side[1] + side[3]) / 64f - 0.004f;
		float e = rest[0] / 64f + 0.004f, f = (rest[0] + rest[2]) / 64f - 0.004f, g = rest[1] / 64f + 0.004f, h = (rest[1] + rest[3]) / 64f - 0.004f;
		for (int s = 0; s < 2; s++) {
			float x = s == 0 ? x0 : x1, n = s == 0 ? -1 : 1;
			vertex(vc, at, x, y0, z0, a, d, n, 0, 0, colour);
			vertex(vc, at, x, y0, z1, b, d, n, 0, 0, colour);
			vertex(vc, at, x, y1, z1, b, c, n, 0, 0, colour);
			vertex(vc, at, x, y1, z0, a, c, n, 0, 0, colour);
			float y = s == 0 ? y0 : y1;
			vertex(vc, at, x0, y, z0, e, g, 0, n, 0, colour);
			vertex(vc, at, x1, y, z0, f, g, 0, n, 0, colour);
			vertex(vc, at, x1, y, z1, f, h, 0, n, 0, colour);
			vertex(vc, at, x0, y, z1, e, h, 0, n, 0, colour);
			float z = s == 0 ? z0 : z1;
			vertex(vc, at, x0, y0, z, e, h, 0, 0, n, colour);
			vertex(vc, at, x1, y0, z, f, h, 0, 0, n, colour);
			vertex(vc, at, x1, y1, z, f, g, 0, 0, n, colour);
			vertex(vc, at, x0, y1, z, e, g, 0, 0, n, colour);
		}
	}

	// ---------------------------------------------------------------- wind and water

	/** Three streams winding round the body, and the two long whiskers. */
	private static void streams(VertexConsumer vc, Matrix4f m, RingShape sh, double t, Vec3 eye, float alpha, float partial, RingInk ink) {
		for (int j = 0; j < 3; j++) {
			Vec3 last = null;
			float lastK = 0;
			for (double s = 0.8; s < DragonBody.LENGTH + 1.5; s += 0.22) {
				Rib r = rib(sh, t, s, partial);
				double a = s * 1.05 + t * 0.5 + j * Math.PI * 2 / 3, g = (DragonBody.girth(s) + 0.34 + 0.12 * Math.sin(s * 1.7 + j)) * r.size;
				Vec3 at = r.at.add(r.side.scale(Math.cos(a) * g)).add(r.up.scale(Math.sin(a) * g));
				float k = (float) (Mth.clamp((s - 0.8) / 2, 0, 1) * Mth.clamp((DragonBody.LENGTH + 1.5 - s) / 6, 0, 1)) * alpha * (0.55f + 0.45f * Mth.sin((float) (s * 2.3 - t * 1.3 + j)));
				if (last != null) {
					int rgb = ink.at(j == 0 ? 0.9f : j == 1 ? 0.6f : 0.35f, 1) & 0xFFFFFF;
					RingWorld.ribbon(vc, m, last, at, eye, 0.05f * lastK + 0.004f, 0.05f * k + 0.004f, Math.round(170 * lastK) << 24 | rgb, Math.round(170 * k) << 24 | rgb);
				}
				last = at;
				lastK = k;
			}
		}
		Rib h = rib(sh, t, 0.55, partial);
		float z = 0.35f + 0.65f * h.size;
		for (int s = -1; s <= 1; s += 2) {
			Vec3 at = h.at.add(h.dir.scale(1.9 * z)).add(h.side.scale(s * 0.5 * z)).add(h.up.scale(0.2 * z));
			for (int q = 0; q < 16; q++) {
				double f = q / 16.0, g = (q + 1) / 16.0;
				Vec3 next = at.subtract(h.dir.scale(0.27 * z * (q < 2 ? 0.1 : 1))).add(h.side.scale(s * 0.12 * z * (1 - f))).add(h.up.scale(Math.sin(t * 0.6 - f * 7 + s) * 0.11 * z));
				RingWorld.ribbon(vc, m, at, next, eye, (float) (0.05 * (1 - f)) * z, (float) (0.05 * (1 - g)) * z, Math.round(240 * alpha) << 24 | ink.at(0.95f, 1) & 0xFFFFFF, Math.round(240 * alpha) << 24 | ink.at(0.4f, 1) & 0xFFFFFF);
				at = next;
			}
		}
	}
}
