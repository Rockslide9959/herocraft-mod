package com.projecthero.mod.client.gambit;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.gambit.Gambit;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.2 Gambit: cards, glows and the staff, drawn the same way in the air, in his hands and in first person. Sizes in blocks. */
final class GambitDraw {
	private static final ResourceLocation CARDS = ProjectHeroMod.id("textures/entity/gambit/cards.png");
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/gambit/glow.png");
	private static final ResourceLocation CHARGE = ProjectHeroMod.id("textures/entity/gambit/charge.png");
	private static final ResourceLocation STAFF = ProjectHeroMod.id("textures/entity/gambit/staff.png");
	static final float CARD_W = 0.25f, CARD_H = 0.354f;
	static final int GOLD = 0xFFD76A;

	private GambitDraw() {
	}

	static void quad(VertexConsumer vc, Matrix4f m, PoseStack.Pose n, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1,
			int argb, int light) {
		vertex(vc, m, n, x0, y1, z, u0, v1, argb, light);
		vertex(vc, m, n, x1, y1, z, u1, v1, argb, light);
		vertex(vc, m, n, x1, y0, z, u1, v0, argb, light);
		vertex(vc, m, n, x0, y0, z, u0, v0, argb, light);
	}

	static void vertex(VertexConsumer vc, Matrix4f m, PoseStack.Pose n, float x, float y, float z, float u, float v, int argb, int light) {
		vc.addVertex(m, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n, 0f, 1f, 0f);
	}

	/** A card centred on the origin in the XY plane, +y up, its face toward +z, its back toward -z, glowing at the edges. */
	static void card(PoseStack pose, MultiBufferSource buffers, int face, float size, float charge, boolean gold) {
		PoseStack.Pose p = pose.last();
		float w = CARD_W * size / 2f, h = CARD_H * size / 2f;
		if (charge > 0.01f) {
			int a = (int) (Mth.clamp(charge, 0f, 1f) * 235f) << 24;
			VertexConsumer g = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
			quad(g, p.pose(), p, -w * 2.3f, h * 1.9f, w * 2.3f, -h * 1.9f, 0f, 0, 0, 1, 1, a | (gold ? GOLD : Gambit.PINK), LightTexture.FULL_BRIGHT);
			float e = 0.018f * size;
			VertexConsumer edge = buffers.getBuffer(RenderType.entityTranslucentEmissive(CARDS));
			float u = 36f / 312f, v = 150f / 170f;
			quad(edge, p.pose(), p, -w - e, h + e, w + e, -h - e, 0f, u, v, u, v, a | (gold ? 0xFFF2C0 : 0xFF7AE0), LightTexture.FULL_BRIGHT);
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CARDS));
		float u = face % 13 * 24f / 312f, v = face / 13 * 34f / 170f;
		int tint = gold ? 0xFFFFF4D0 : charge > 0.5f ? 0xFFFFE6F8 : 0xFFFFFFFF;
		quad(vc, p.pose(), p, -w, h, w, -h, 0.004f * size, u, v, u + 24f / 312f, v + 34f / 170f, tint, LightTexture.FULL_BRIGHT);
		quad(vc, p.pose(), p, -w, h, w, -h, -0.004f * size, 0f, 136f / 170f, 24f / 312f, 1f, 0xFFFFFFFF, LightTexture.FULL_BRIGHT);
	}

	/** A soft spot of light facing +z. */
	static void glow(PoseStack pose, MultiBufferSource buffers, float size, int rgb, float alpha) {
		PoseStack.Pose p = pose.last();
		quad(buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), p.pose(), p, -size, size, size, -size, 0f, 0, 0, 1, 1,
				(int) (Mth.clamp(alpha, 0f, 1f) * 255f) << 24 | rgb, LightTexture.FULL_BRIGHT);
	}

	/** The crackling charge on every face of a box from (0,0,0) to (w,h,d). */
	static void chargedBox(PoseStack pose, MultiBufferSource buffers, float w, float h, float d, float alpha) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(CHARGE));
		int c = (int) (Mth.clamp(alpha, 0f, 1f) * 255f) << 24 | 0xFFFFFF;
		PoseStack.Pose p = pose.last();
		Matrix4f m = p.pose();
		float[][] faces = { { 0, 0, 0, w, 0, 0, w, h, 0, 0, h, 0 }, { 0, 0, d, w, 0, d, w, h, d, 0, h, d }, { 0, 0, 0, 0, 0, d, 0, h, d, 0, h, 0 },
				{ w, 0, 0, w, 0, d, w, h, d, w, h, 0 }, { 0, 0, 0, w, 0, 0, w, 0, d, 0, 0, d }, { 0, h, 0, w, h, 0, w, h, d, 0, h, d } };
		for (float[] f : faces) {
			vertex(vc, m, p, f[0], f[1], f[2], 0, 1, c, LightTexture.FULL_BRIGHT);
			vertex(vc, m, p, f[3], f[4], f[5], 1, 1, c, LightTexture.FULL_BRIGHT);
			vertex(vc, m, p, f[6], f[7], f[8], 1, 0, c, LightTexture.FULL_BRIGHT);
			vertex(vc, m, p, f[9], f[10], f[11], 0, 0, c, LightTexture.FULL_BRIGHT);
		}
	}

	/** The bo staff along Z through the origin, the striking end at {@code +z}; {@code out} 0..1 telescopes it. */
	static void staff(PoseStack pose, MultiBufferSource buffers, int light, float out, float charge) {
		float r = 0.034f, front = 1.15f * out, back = -0.85f * out;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(STAFF));
		PoseStack.Pose p = pose.last();
		Matrix4f m = p.pose();
		float[][] ring = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
		for (int i = 0; i < 4; i++) {
			float[] a = ring[i], b = ring[(i + 1) % 4];
			float u0 = i / 4f, u1 = u0 + 0.25f;
			vertex(vc, m, p, a[0], a[1], back, u0, 1, -1, light);
			vertex(vc, m, p, b[0], b[1], back, u1, 1, -1, light);
			vertex(vc, m, p, b[0], b[1], front, u1, 0, -1, light);
			vertex(vc, m, p, a[0], a[1], front, u0, 0, -1, light);
		}
		for (float z : new float[] { back, front }) {
			for (int i = 0; i < 4; i++) {
				vertex(vc, m, p, ring[i][0], ring[i][1], z, 0.1f, 0.02f, -1, light);
			}
		}
		if (charge > 0.01f) {
			pose.pushPose();
			pose.translate(-r * 1.6f, -r * 1.6f, front - 0.5f * out);
			chargedBox(pose, buffers, r * 3.2f, r * 3.2f, 0.52f * out, charge);
			pose.popPose();
			for (int i = 0; i < 2; i++) {
				pose.pushPose();
				pose.translate(0, 0, front - 0.1f);
				pose.mulPose(Axis.YP.rotationDegrees(i * 90f));
				glow(pose, buffers, 0.38f, Gambit.PINK, charge * 0.8f);
				pose.popPose();
			}
		}
	}
}
