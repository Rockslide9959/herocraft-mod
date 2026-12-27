package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Multiverse Gate while it runs: the same boxes as its block model, with the ring turning, and falling to flakes at the end. */
final class GateMachine {
	private static final int STEEL = 0, BRASS = 1, CORE = 2;
	private static final ResourceLocation[] TEX = { tex("steel"), tex("brass"), tex("core") };
	/** x, y, z, width, height, depth (sixteenths, the middle at 0; the beam leaves at -z), material. Keep in step with make_gate_assets.js. */
	private static final float[][] BOXES = { { -8, 0, -8, 16, 3, 16, STEEL }, { -7, 3, -7, 14, 1.5f, 14, BRASS }, { -6.5f, 4.5f, -6, 13, 6, 12, STEEL },
			{ -6.7f, 6, -3.5f, 13.4f, 2.6f, 7, CORE }, { -3, 5.4f, 5.6f, 6, 3.4f, .8f, CORE }, { -7.5f, 13, -8, 15, 1.4f, 2, STEEL }, { -7.5f, 13, 6, 15, 1.4f, 2, STEEL },
			{ -1.4f, 13.6f, -9, 2.8f, 2.8f, 12, STEEL }, { -2, 13, -10.6f, 4, 4, 2, BRASS }, { -1.1f, 13.9f, -11, 2.2f, 2.2f, .6f, CORE }, { -8, 3, -8, 2, 11, 2, BRASS },
			{ -8, 3, 6, 2, 11, 2, BRASS }, { 6, 3, -8, 2, 11, 2, BRASS }, { 6, 3, 6, 2, 11, 2, BRASS } };

	private GateMachine() {
	}

	private static ResourceLocation tex(String s) {
		return ProjectHeroMod.id("textures/block/multiverse_gate_" + s + ".png");
	}

	/** {@code gone}: seconds since Doom closed his fist, or less than 0. */
	static void render(PoseStack stack, MultiBufferSource buffers, Vec3 cam, Vec3 at, Direction facing, float charge, float spin, float gone, int light) {
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		stack.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
		stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
		for (int mat = 0; mat < 3; mat++) {
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX[mat]));
			int l = mat == CORE ? LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * Mth.clamp(.3f + charge, 0, 1))), LightTexture.sky(light)) : light;
			float shade = mat == CORE ? .45f + .55f * Mth.clamp(charge, 0, 1) : 1;
			for (float[] b : BOXES) {
				if (b[6] == mat) {
					box(stack.last(), vc, b[0], b[1], b[2], b[3], b[4], b[5], l, shade, gone, 0, 0);
				}
			}
			for (int i = 0; i < 12; i++) {
				if ((i % 3 == 0 ? STEEL : BRASS) != mat && !(mat == CORE && i % 3 == 0)) {
					continue;
				}
				float a = i * Mth.TWO_PI / 12 + spin, x = Mth.cos(a) * 5.2f, y = 15 + Mth.sin(a) * 5.2f;
				stack.pushPose();
				stack.translate(x, y, 0);
				stack.mulPose(Axis.ZP.rotation(a));
				if (mat == CORE) {
					box(stack.last(), vc, -.8f, -.8f, -2.5f, 1.6f, 1.6f, .3f, l, shade, gone, x, y);
				} else {
					box(stack.last(), vc, -1.3f, -1.3f, -2.2f, 2.6f, 2.6f, 4.4f, l, shade, gone, x, y);
				}
				stack.popPose();
			}
		}
		stack.popPose();
	}

	private static void box(PoseStack.Pose m, VertexConsumer vc, float x, float y, float z, float w, float h, float d, int light, float shade, float gone, float ox, float oy) {
		float X = x + w, Y = y + h, Z = z + d;
		face(m, vc, X, Y, z, -w, 0, 0, 0, -h, 0, w, h, 0, 0, -1, light, shade, gone, ox, oy);
		face(m, vc, x, Y, Z, w, 0, 0, 0, -h, 0, w, h, 0, 0, 1, light, shade, gone, ox, oy);
		face(m, vc, x, Y, z, 0, 0, d, 0, -h, 0, d, h, -1, 0, 0, light, shade, gone, ox, oy);
		face(m, vc, X, Y, Z, 0, 0, -d, 0, -h, 0, d, h, 1, 0, 0, light, shade, gone, ox, oy);
		face(m, vc, x, Y, z, w, 0, 0, 0, 0, d, w, d, 0, 1, 0, light, shade, gone, ox, oy);
		face(m, vc, x, y, Z, w, 0, 0, 0, 0, -d, w, d, 0, -1, 0, light, shade, gone, ox, oy);
	}

	/** One face from its corner along (ux..) and (vx..); while it is being eaten, in pieces of two pixels. */
	private static void face(PoseStack.Pose m, VertexConsumer vc, float x, float y, float z, float ux, float uy, float uz, float vx, float vy, float vz, float w, float h,
			float nx, float ny, float nz, int light, float shade, float gone, float ox, float oy) {
		int n = gone < 0 ? 1 : Math.max(1, Mth.ceil(w / 2)), k = gone < 0 ? 1 : Math.max(1, Mth.ceil(h / 2));
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < k; j++) {
				float a0 = i / (float) n, a1 = (i + 1) / (float) n, b0 = j / (float) k, b1 = (j + 1) / (float) k, r = shade, g = shade, b = shade;
				int l = light;
				if (gone >= 0) {
					float am = (a0 + a1) / 2, bm = (b0 + b1) / 2, px = (ox + x + ux * am + vx * bm) / 16, py = (oy + y + uy * am + vy * bm) / 16, pz = (z + uz * am + vz * bm) / 16;
					float e = eaten(gone, px, py, pz);
					if (e > .34f) {
						continue;
					}
					if (e > .12f) {
						r = b = .03f;
						g = .06f;
					} else if (e > 0) {
						r = .35f;
						g = 1;
						b = .35f;
						l = LightTexture.FULL_BRIGHT;
					} else if (e > -.1f) {
						r *= .6f;
						b *= .6f;
					}
				}
				corner(m, vc, x + ux * a0 + vx * b0, y + uy * a0 + vy * b0, z + uz * a0 + vz * b0, a0 * w, b0 * h, r, g, b, l, nx, ny, nz);
				corner(m, vc, x + ux * a0 + vx * b1, y + uy * a0 + vy * b1, z + uz * a0 + vz * b1, a0 * w, b1 * h, r, g, b, l, nx, ny, nz);
				corner(m, vc, x + ux * a1 + vx * b1, y + uy * a1 + vy * b1, z + uz * a1 + vz * b1, a1 * w, b1 * h, r, g, b, l, nx, ny, nz);
				corner(m, vc, x + ux * a1 + vx * b0, y + uy * a1 + vy * b0, z + uz * a1 + vz * b0, a1 * w, b0 * h, r, g, b, l, nx, ny, nz);
			}
		}
	}

	/** How far his magic is at a place of the machine (blocks): below 0 not there yet. It climbs from the ground. */
	static float eaten(float t, float x, float y, float z) {
		return t / 1.7f * 2.5f - .55f - (1 - Math.abs(x)) * .35f - y * .45f + Hex.noise2(x * 5 + 3, y * 5 + z * 3) * .5f - .3f;
	}

	private static void corner(PoseStack.Pose m, VertexConsumer vc, float x, float y, float z, float u, float v, float r, float g, float b, int light, float nx, float ny, float nz) {
		vc.addVertex(m, x, y, z).setColor(r, g, b, 1).setUv(u / 16, v / 16).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, nx, ny, nz);
	}
}
