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
 * Its hole runs along local Y. On an arm it is squared off to fit a blocky forearm and rounds out as it leaves ({@code square}). Dark metal,
 * the engraving always in the colour he picked ({@link RingInk}); {@code heat} makes that same colour glow, with many small bright points
 * along the rims.
 */
public final class RingMesh {
	private static final ResourceLocation METAL = tex("ring_metal"), INK = tex("ring_ink"), GLOW = tex("ring_glow"), POINTS = tex("ring_points");
	private static final int ALL = 0, FACE = 1;
	/** How round a squared-off ring's corners are, of its half width. */
	private static final float CORNER = 0.1f;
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
	 * @param square 0 a circle .. 1 a rectangle with small round corners, close round a blocky arm
	 * @param heat   0 cold .. 1 glowing
	 * @param turn   the band turned on itself (the engraving runs round)
	 * @param seed   which ring (its engraving starts elsewhere, its embers flicker by themselves)
	 */
	public static void draw(PoseStack.Pose at, MultiBufferSource buffers, int light, RingInk ink, float rx, float rz, float thick, float half, float square, float heat,
			int seed, float time, float turn, boolean far) {
		int seg = far ? 16 : 32;
		heat = Mth.clamp(heat, 0f, 1f);
		if (heat > 0f) {
			int block = Math.max(LightTexture.block(light), Math.round(9 * heat));
			light = LightTexture.pack(block, LightTexture.sky(light));
		}
		pass(at, buffers.getBuffer(RenderType.entityCutoutNoCull(RingTexture.ensure(METAL))), light, rx, rz, thick, half, square, seg, 0xFF000000 | ink.tint(0.12f + 0.3f * heat), ALL, null, 0f, seed, time,
				turn);
		pass(at, buffers.getBuffer(RenderType.entityTranslucent(RingTexture.ensure(INK))), light, rx, rz, thick, half, square, seg, 0xFF000000 | ink.rgb, FACE, null, 0f, seed, time, turn);
		if (heat > 0.015f) {
			pass(at, buffers.getBuffer(RenderType.eyes(RingTexture.ensure(GLOW))), LightTexture.FULL_BRIGHT, rx, rz, thick, half, square, seg, 0, FACE, ink, heat, seed, time, turn);
			if (!far) {
				pass(at, buffers.getBuffer(RenderType.eyes(RingTexture.ensure(POINTS))), LightTexture.FULL_BRIGHT, rx, rz, thick, half, square, seg, 1, FACE, ink, heat, seed, time, turn);
			}
		}
	}

	private static void pass(PoseStack.Pose at, VertexConsumer vc, int light, float rx, float rz, float thick, float half, float square, int seg, int colour, int part,
			RingInk ink, float glow, int seed, float time, float turn) {
		Matrix4f m = at.pose();
		float[][] ring = outline(rx, rz, square, seg);
		float u0 = (seed * 0.37f) % 1f + turn / Mth.TWO_PI;
		int faces = PROFILE.length - 1;
		for (int i = 0; i < seg; i++) {
			float[] A = ring[i], B = ring[i + 1];
			float ua = u0 + A[4], ub = u0 + B[4];
			int ca = colour, cb = colour;
			if (glow > 0f) {
				ca = colour == 0 ? ember(ink, glow, seed, i, time) : point(ink, glow, seed, i, time);
				cb = colour == 0 ? ember(ink, glow, seed, (i + 1) % seg, time) : point(ink, glow, seed, (i + 1) % seg, time);
			}
			for (int f = part == FACE ? 2 : 0; f <= (part == FACE ? 3 : faces); f++) {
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
				v(vc, m, at, A, thick, half, q, ua, vq, ca, light, nr, ny);
				v(vc, m, at, B, thick, half, q, ub, vq, cb, light, nr, ny);
				v(vc, m, at, B, thick, half, p, ub, vp, cb, light, nr, ny);
				v(vc, m, at, A, thick, half, p, ua, vp, ca, light, nr, ny);
			}
		}
	}

	/** The hole's outline: x and z, the way out there, and how far round it is (0..1, so the engraving runs evenly). */
	private static float[][] outline(float rx, float rz, float square, int seg) {
		float[][] ring = new float[seg + 1][5];
		float r = Math.min(rx, rz) * Mth.lerp(square, 1f, CORNER), sx = rx - r, sz = rz - r;
		int side = seg / 4, turn = r > 0.999f * Math.max(rx, rz) ? side : Mth.clamp(Math.round(side * (1 - square) + (seg > 16 ? 3 : 2) * square), 2, side - 1), flat = side - turn;
		float run = 0;
		for (int i = 0; i <= seg; i++) {
			int q = i / side % 4, k = i % side;
			// a corner first, then the flat side after it
			double a = Math.PI / 2 * (q + Math.min(1, (double) k / turn));
			float nx = (float) Math.cos(a), nz = (float) Math.sin(a), on = k <= turn ? 0 : (float) (k - turn) / flat;
			float cx = q == 0 || q == 3 ? sx : -sx, cz = q < 2 ? sz : -sz;
			if (q % 2 == 0) {
				cx = Mth.lerp(on, cx, -cx);
			} else {
				cz = Mth.lerp(on, cz, -cz);
			}
			ring[i][0] = cx + nx * r;
			ring[i][1] = cz + nz * r;
			ring[i][2] = nx;
			ring[i][3] = nz;
			if (i > 0) {
				run += Mth.sqrt(Mth.square(ring[i][0] - ring[i - 1][0]) + Mth.square(ring[i][1] - ring[i - 1][1]));
			}
			ring[i][4] = run;
		}
		for (float[] p : ring) {
			p[4] /= Math.max(1.0e-6f, run);
		}
		return ring;
	}

	/** The light in the engraving breathes and flickers along the band. */
	private static int ember(RingInk ink, float glow, int seed, int i, float time) {
		float k = 0.72f + 0.2f * Mth.sin(time * 0.35f + i * 0.9f + seed * 2.1f) + 0.13f * Mth.sin(time * 1.13f - i * 1.7f + seed);
		return ink.glow(0.42f + 0.16f * k, k * glow);
	}

	/** The bright points along the rims twinkle, each stretch by itself. */
	private static int point(RingInk ink, float glow, int seed, int i, float time) {
		float k = RingFire.noise(time * (ink.cool ? 0.75 : 0.3) + i * 5.3, seed * 31 + i);
		return ink.glow(0.85f, (0.45f + 0.75f * k * k) * glow * glow);
	}

	private static void v(VertexConsumer vc, Matrix4f m, PoseStack.Pose at, float[] R, float thick, float half, float[] p, float u, float row, int colour,
			int light, float nr, float ny) {
		float o = p[0] * thick;
		vc.addVertex(m, R[0] + R[2] * o, p[1] * half, R[1] + R[3] * o).setColor(colour).setUv(u, row / 32f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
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
