package com.projecthero.mod.client.shangchi;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11 Shang-Chi: one of the Ten Rings, as a real band: a slightly rounded face with the engraving, bevelled gold edges and an inside.
 * Its hole runs along local Y. On an arm it is squared off to fit a blocky forearm and rounds out as it leaves ({@code square}). Cold it is
 * blue-teal metal; {@code heat} turns the metal dark bronze and lights the engraving like embers.
 */
public final class RingMesh {
	private static final ResourceLocation REST = tex("ring_rest"), HOT = tex("ring_hot"), GLOW = tex("ring_glow");
	/** The profile from the bottom edge round the face to the top and back down the inside: how far out (0..1 of the thickness), height (-1..1), texture row (of 32). */
	private static final float[][] PROFILE = { { 0f, -0.90f, 23.9f }, { 0.55f, -1f, 20f }, { 1f, -0.80f, 0f }, { 1.14f, 0f, 10f }, { 1f, 0.80f, 20f }, { 0.55f, 1f, 20f },
			{ 0f, 0.90f, 23.9f } };

	private RingMesh() {
	}

	private static ResourceLocation tex(String n) {
		return ProjectHeroMod.id("textures/entity/shangchi/" + n + ".png");
	}

	/**
	 * @param rx     the hole's half width along local X (blocks); {@code rz} along Z
	 * @param thick  how thick the band is, {@code half} half its height (blocks)
	 * @param square 0 a circle .. 1 squared off
	 * @param heat   0 cold .. 1 glowing
	 * @param turn   the band turned on itself (the engraving runs round)
	 * @param seed   which ring (its engraving starts elsewhere, its embers flicker by themselves)
	 */
	public static void draw(PoseStack.Pose at, MultiBufferSource buffers, int light, float rx, float rz, float thick, float half, float square, float heat, int seed,
			float time, float turn, boolean far) {
		int seg = far ? 14 : 32;
		heat = Mth.clamp(heat, 0f, 1f);
		if (heat > 0f) {
			int block = Math.max(LightTexture.block(light), Math.round(9 * heat));
			light = LightTexture.pack(block, LightTexture.sky(light));
		}
		if (heat < 0.985f) {
			pass(at, buffers.getBuffer(RenderType.entityCutoutNoCull(RingTexture.ensure(REST))), light, rx, rz, thick, half, square, seg, 0xFFFFFFFF, 0f, seed, time, turn);
		}
		if (heat > 0.015f) {
			int a = heat >= 0.985f ? 255 : Math.round(255 * heat);
			pass(at, buffers.getBuffer(heat >= 0.985f ? RenderType.entityCutoutNoCull(RingTexture.ensure(HOT)) : RenderType.entityTranslucent(RingTexture.ensure(HOT))), light, rx, rz, thick, half, square, seg,
					a << 24 | 0xFFFFFF, 0f, seed, time, turn);
			pass(at, buffers.getBuffer(RenderType.eyes(RingTexture.ensure(GLOW))), LightTexture.FULL_BRIGHT, rx, rz, thick, half, square, seg, 0xFFFFFFFF, heat, seed, time, turn);
		}
	}

	private static void pass(PoseStack.Pose at, VertexConsumer vc, int light, float rx, float rz, float thick, float half, float square, int seg, int colour, float glow,
			int seed, float time, float turn) {
		Matrix4f m = at.pose();
		float n = 2f + 2.2f * square, e = 2f / n;
		float[][] ring = new float[seg + 1][4];
		for (int i = 0; i <= seg; i++) {
			double a = Math.PI * 2 * (i % seg) / seg;
			float c = (float) Math.cos(a), s = (float) Math.sin(a);
			float px = Math.signum(c) * (float) Math.pow(Math.abs(c), e), pz = Math.signum(s) * (float) Math.pow(Math.abs(s), e);
			// the way out: the curve's own normal
			float nx = Math.signum(c) * (float) Math.pow(Math.abs(px), n - 1), nz = Math.signum(s) * (float) Math.pow(Math.abs(pz), n - 1);
			float l = Math.max(1.0e-4f, Mth.sqrt(nx * nx + nz * nz));
			ring[i][0] = px;
			ring[i][1] = pz;
			ring[i][2] = nx / l;
			ring[i][3] = nz / l;
		}
		float u0 = (seed * 0.37f) % 1f + turn / Mth.TWO_PI;
		int faces = PROFILE.length - 1;
		for (int i = 0; i < seg; i++) {
			float[] A = ring[i], B = ring[i + 1];
			float ua = u0 + (float) i / seg, ub = u0 + (float) (i + 1) / seg;
			int ca = colour, cb = colour;
			if (glow > 0f) {
				ca = ember(glow, seed, i, time);
				cb = ember(glow, seed, (i + 1) % seg, time);
			}
			for (int f = 0; f <= faces; f++) {
				float[] p = PROFILE[f], q = f == faces ? PROFILE[0] : PROFILE[f + 1];
				float vp = p[2], vq = q[2];
				if (f == faces) { // the inside
					vp = 31.9f;
					vq = 24.1f;
				} else if (f == 1 || f == faces - 2) { // the bevels: the gold strip
					vp = 20.1f;
					vq = 23.9f;
				}
				float dy = (q[1] - p[1]) * half, dr = (q[0] - p[0]) * thick;
				float nl = Math.max(1.0e-5f, Mth.sqrt(dy * dy + dr * dr));
				float nr = dy / nl, ny = -dr / nl;
				if (f == faces) {
					nr = -1f;
					ny = 0f;
				}
				// wound to face outwards: the glow's render type (eyes) shows front faces only
				v(vc, m, at, A, rx, rz, thick, half, q, ua, vq, ca, light, nr, ny);
				v(vc, m, at, B, rx, rz, thick, half, q, ub, vq, cb, light, nr, ny);
				v(vc, m, at, B, rx, rz, thick, half, p, ub, vp, cb, light, nr, ny);
				v(vc, m, at, A, rx, rz, thick, half, p, ua, vp, ca, light, nr, ny);
			}
		}
	}

	/** The embers in the engraving breathe and flicker along the band. */
	private static int ember(float glow, int seed, int i, float time) {
		float k = 0.72f + 0.2f * Mth.sin(time * 0.35f + i * 0.9f + seed * 2.1f) + 0.13f * Mth.sin(time * 1.13f - i * 1.7f + seed);
		int v = Math.round(255 * Mth.clamp(k * glow, 0f, 1f));
		return 0xFF000000 | v << 16 | v << 8 | v;
	}

	private static void v(VertexConsumer vc, Matrix4f m, PoseStack.Pose at, float[] R, float rx, float rz, float thick, float half, float[] p, float u, float row, int colour,
			int light, float nr, float ny) {
		float o = p[0] * thick;
		vc.addVertex(m, R[0] * rx + R[2] * o, p[1] * half, R[1] * rz + R[3] * o).setColor(colour).setUv(u, row / 32f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(at, R[2] * nr, ny, R[3] * nr);
	}

	/** A turn that brings local Y onto {@code axis}. */
	static Quaternionf along(Vector3f axis) {
		return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), axis);
	}

	static Quaternionf along(net.minecraft.world.phys.Vec3 axis) {
		return along(new Vector3f((float) axis.x, (float) axis.y, (float) axis.z).normalize());
	}

	static Matrix3f normal(Matrix4f m) {
		return new Matrix3f(m).invert().transpose();
	}
}
