package com.projecthero.mod.client.doctordoom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the light round Doom, shared by the boss ({@link DoctorDoomRenderer}) and a player in his armour ({@code client.doomarmour}):
 * the halo behind the head and the Force Field's dome. The pose is his feet, y up, his back toward +z.
 */
public final class DoomLook {
	private DoomLook() {
	}

	/**
	 * A ring of light behind his head: the sorcerer's rune halo, or with {@code crown} the God Emperor's gold crown with rays.
	 * {@code back}: how far behind the middle of the head it hangs (blocks). {@code alpha} 0..1.
	 */
	public static void halo(PoseStack pose, MultiBufferSource buffers, float t, float s, float back, int rgb, boolean crown, float alpha) {
		pose.pushPose();
		pose.translate(0, 1.72 * s, back * s);
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(t * 0.02f));
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(DoctorDoomRenderer.WHITE));
		PoseStack.Pose p = pose.last();
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		int a = (int) ((150 + 60 * Mth.sin(t * 0.15f)) * alpha);
		float r0 = 0.42f * s, r1 = 0.5f * s;
		int n = 24;
		for (int i = 0; i < n; i++) {
			double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
			ring(vc, p, r0, r1, a0, a1, r, g, b, a);
			// rune ticks every third segment (green halo) or rays (the crown)
			if (i % 3 == 0) {
				float out = crown ? (i % 6 == 0 ? 0.95f : 0.72f) * s : 0.58f * s;
				ring(vc, p, r1, out, a0 + 0.05, a1 - 0.05, r, g, b, crown ? a : a / 2);
			}
		}
		pose.popPose();
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose p, float r0, float r1, double a0, double a1, int r, int g, int b, int a) {
		float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
		hv(vc, p, c0 * r0, s0 * r0, r, g, b, a);
		hv(vc, p, c1 * r0, s1 * r0, r, g, b, a);
		hv(vc, p, c1 * r1, s1 * r1, r, g, b, a);
		hv(vc, p, c0 * r1, s0 * r1, r, g, b, a);
		// both faces
		hv(vc, p, c0 * r1, s0 * r1, r, g, b, a);
		hv(vc, p, c1 * r1, s1 * r1, r, g, b, a);
		hv(vc, p, c1 * r0, s1 * r0, r, g, b, a);
		hv(vc, p, c0 * r0, s0 * r0, r, g, b, a);
	}

	private static void hv(VertexConsumer vc, PoseStack.Pose p, float x, float y, int r, int g, int b, int a) {
		vc.addVertex(p, x, y, 0).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 0, 1);
	}

	/** The Force Field: a pulsing sphere of green cells round him. */
	public static void dome(PoseStack pose, MultiBufferSource buffers, float t, float scale) {
		float r = 1.55f * scale;
		pose.pushPose();
		pose.translate(0, 1.0 * scale, 0);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(DoctorDoomRenderer.WHITE));
		int a = (int) (70 + 30 * Mth.sin(t * 0.25f));
		int lat = 10, lon = 16;
		PoseStack.Pose p = pose.last();
		for (int i = 0; i < lat; i++) {
			double th0 = Math.PI * i / lat, th1 = Math.PI * (i + 1) / lat;
			for (int j = 0; j < lon; j++) {
				double ph0 = Math.PI * 2 * j / lon + t * 0.01, ph1 = Math.PI * 2 * (j + 1) / lon + t * 0.01;
				int alpha = (i + j) % 2 == 0 ? a : (int) (a * 0.7);
				sv(vc, p, r, th0, ph0, alpha);
				sv(vc, p, r, th0, ph1, alpha);
				sv(vc, p, r, th1, ph1, alpha);
				sv(vc, p, r, th1, ph0, alpha);
			}
		}
		pose.popPose();
	}

	private static void sv(VertexConsumer vc, PoseStack.Pose p, float r, double th, double ph, int alpha) {
		float x = (float) (Math.sin(th) * Math.cos(ph)), y = (float) Math.cos(th), z = (float) (Math.sin(th) * Math.sin(ph));
		vc.addVertex(p, x * r, y * r, z * r).setColor(70, 255, 120, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(p, x, y, z);
	}
}
