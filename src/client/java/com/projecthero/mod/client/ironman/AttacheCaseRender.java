package com.projecthero.mod.client.ironman;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * v0.17.7 (user) the Stark attache case's drawing, for renderers outside the worn fold / unfold prop -- the Suit Platform's
 * arms racking a case ({@code IronManSuitPlatformRenderer}). The same models, texture and proportions as
 * {@link Mk3AttacheProp}, in the Mk III's red-gold or the Mk V's stealth colours.
 *
 * <p>Frames are absolute case-pixel frames (origin at the bottom centre of the closed case, +y up, front face at -z; 1 unit =
 * 1 case pixel): build them from {@code pose.last().pose()}.
 */
public final class AttacheCaseRender {
	/** Case pixels: half width, height, half thickness. */
	public static final float HALF_W = Mk3AttacheProp.HALF_W, H = Mk3AttacheProp.H, HALF_T = Mk3AttacheProp.HALF_T;

	private AttacheCaseRender() {
	}

	/** The closed case (both halves + the handle). */
	public static void drawWhole(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m, boolean mk5) {
		Mk3AttacheProp.mk5 = mk5;
		try {
			Mk3AttacheProp.drawWhole(pose, buffers, light, m);
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}

	/** One half ({@code side} -1 / +1), without the handle. */
	public static void drawHalf(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m, int side, boolean mk5) {
		Mk3AttacheProp.mk5 = mk5;
		try {
			Mk3AttacheProp.drawHalf(pose, buffers, light, m, side);
		} finally {
			Mk3AttacheProp.mk5 = false;
		}
	}

	/** The suit's glow inside the opened case: a full-bright cube of the case's arc cell (blue -- the Mk V's red). */
	public static void drawGlow(PoseStack pose, MultiBufferSource buffers, Matrix4f m, float x0, float y0, float z0, float x1,
			float y1, float z1, boolean mk5) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(mk5 ? Mk3AttacheProp.TEXTURE_MK5 : Mk3AttacheProp.TEXTURE));
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		Mk3AttacheProp.emit(pose.last(), vc, x0, y0, z0, x1, y1, z1, Mk3AttacheProp.ARC, 255, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}
}
