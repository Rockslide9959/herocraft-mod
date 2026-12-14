package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.entity.AstaSlash;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.7 rework: an anti-magic slash ({@link AstaSlash}) as a solid crescent blade. A black core, thickest in the middle and tapering to
 * points, with a bright edge on its cutting side and a smoky edge behind; a thin upright fin through it so the cut still reads when seen
 * edge-on (a flat cut from first person). A swing's trail opens across its arc in step with the arm and fades from its tail; a flying
 * crescent bulges forward with its tips trailing.
 */
public class AstaSlashRenderer extends EntityRenderer<AstaSlash> {
	private static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/asta/slash.png");
	private static final int SEGMENTS = 28;

	public AstaSlashRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(AstaSlash e) {
		return TEX;
	}

	@Override
	public void render(AstaSlash e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = e.tickCount + partial;
		int life = e.life();
		float fade = Mth.clamp((life - age) / 4f, 0f, 1f);
		if (e.kind() == AstaSlash.WAVE) {
			// round 2: a wave leaves from his chest; from his own eyes it fades in once it is clear of the camera (it was a white blob on screen)
			double d = Math.sqrt(entityRenderDispatcher.distanceToSqr(e));
			fade *= (float) Mth.clamp((d - 1.2) / 1.5, 0.0, 1.0);
		}
		if (fade <= 0f) {
			return;
		}
		boolean wave = e.kind() == AstaSlash.WAVE;
		float open = wave ? 1f : Mth.clamp(age / e.sweep(), 0f, 1f);
		open = 1f - (1f - open) * (1f - open); // fast, then easing into the end of the cut
		float r = e.radius(), arc = e.arc() * Mth.DEG_TO_RAD, thick = e.thick();
		if (!wave && entityRenderDispatcher.distanceToSqr(e) < 1.0) {
			// round 3: his own swing seen from inside the ring: a thinner, lighter band (the full core filled the screen)
			thick *= 0.4f;
			fade *= 0.75f;
		}
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, e.yRotO, e.getYRot())));
		pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, e.xRotO, e.getXRot())));
		pose.mulPose(Axis.ZP.rotationDegrees(e.roll()));
		if (wave) {
			pose.translate(0f, 0f, -r); // the bulge sits on the wave's point
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
		PoseStack.Pose last = pose.last();
		int core = e.core(), edge = e.edge();
		float a0 = -arc, a1 = -arc + 2f * arc * open;
		int n = Math.max(2, Math.round(SEGMENTS * open));
		for (int i = 0; i < n; i++) {
			float s0 = (float) i / n, s1 = (float) (i + 1) / n;
			float ang0 = Mth.lerp(s0, a0, a1), ang1 = Mth.lerp(s1, a0, a1);
			// where along the whole cut (0..1): the blade's width follows that, not the part drawn so far
			float u0 = (ang0 + arc) / (2f * arc), u1 = (ang1 + arc) / (2f * arc);
			float w0 = thick * width(u0), w1 = thick * width(u1);
			// a swing's trail is brightest at the blade and thins behind it
			float t0 = wave ? 1f : 0.35f + 0.65f * s0, t1 = wave ? 1f : 0.35f + 0.65f * s1;
			float al0 = fade * t0, al1 = fade * t1;
			// the black body
			band(vc, last, r, ang0, ang1, -w0 * 0.75f, w0 * 0.12f, -w1 * 0.75f, w1 * 0.12f, core, 0.97f * al0, 0.97f * al1);
			// the cutting edge, bright and thin
			band(vc, last, r, ang0, ang1, w0 * 0.12f, w0 * 0.34f, w1 * 0.12f, w1 * 0.34f, edge, 0.95f * al0, 0.95f * al1);
			// smoke behind
			band(vc, last, r, ang0, ang1, -w0 * 1.25f, -w0 * 0.75f, -w1 * 1.25f, -w1 * 0.75f, edge, 0.25f * al0, 0.25f * al1);
			// the upright fin
			fin(vc, last, r - w0 * 0.2f, r - w1 * 0.2f, ang0, ang1, w0 * 0.22f, w1 * 0.22f, core, 0.9f * al0, 0.9f * al1);
		}
		pose.popPose();
		super.render(e, yaw, partial, pose, buffers, light);
	}

	/** Thickest in the middle, sharp points at both ends. */
	private static float width(float u) {
		float s = Mth.sin(Mth.clamp(u, 0f, 1f) * Mth.PI);
		return (float) Math.pow(s, 0.65);
	}

	/** One flat piece of the crescent between two angles, from radius {@code r + in} to {@code r + out}. */
	private static void band(VertexConsumer vc, PoseStack.Pose pose, float r, float a0, float a1, float in0, float out0, float in1, float out1, int rgb,
			float al0, float al1) {
		float s0 = Mth.sin(a0), c0 = Mth.cos(a0), s1 = Mth.sin(a1), c1 = Mth.cos(a1);
		quad(vc, pose, s0 * (r + in0), 0f, c0 * (r + in0), s0 * (r + out0), 0f, c0 * (r + out0), s1 * (r + out1), 0f, c1 * (r + out1), s1 * (r + in1), 0f,
				c1 * (r + in1), rgb, al0, al1, 0f, 1f, 0f);
	}

	private static void fin(VertexConsumer vc, PoseStack.Pose pose, float r0, float r1, float a0, float a1, float h0, float h1, int rgb, float al0, float al1) {
		float s0 = Mth.sin(a0), c0 = Mth.cos(a0), s1 = Mth.sin(a1), c1 = Mth.cos(a1);
		quad(vc, pose, s0 * r0, -h0, c0 * r0, s0 * r0, h0, c0 * r0, s1 * r1, h1, c1 * r1, s1 * r1, -h1, c1 * r1, rgb, al0, al1, c0, 0f, -s0);
	}

	/** Both faces, so the cut shows from either side. Vertices 1-2 at alpha {@code al0}, 3-4 at {@code al1}. */
	private static void quad(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
			float x4, float y4, float z4, int rgb, float al0, float al1, float nx, float ny, float nz) {
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		int A0 = Mth.clamp((int) (al0 * 255f), 0, 255), A1 = Mth.clamp((int) (al1 * 255f), 0, 255);
		v(vc, pose, x1, y1, z1, r, g, b, A0, 0f, 0f, nx, ny, nz);
		v(vc, pose, x2, y2, z2, r, g, b, A0, 0f, 1f, nx, ny, nz);
		v(vc, pose, x3, y3, z3, r, g, b, A1, 1f, 1f, nx, ny, nz);
		v(vc, pose, x4, y4, z4, r, g, b, A1, 1f, 0f, nx, ny, nz);
		v(vc, pose, x4, y4, z4, r, g, b, A1, 1f, 0f, -nx, -ny, -nz);
		v(vc, pose, x3, y3, z3, r, g, b, A1, 1f, 1f, -nx, -ny, -nz);
		v(vc, pose, x2, y2, z2, r, g, b, A0, 0f, 1f, -nx, -ny, -nz);
		v(vc, pose, x1, y1, z1, r, g, b, A0, 0f, 0f, -nx, -ny, -nz);
	}

	private static void v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int r, int g, int b, int a, float u, float vv, float nx,
			float ny, float nz) {
		vc.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
				.setNormal(pose, nx, ny, nz);
	}
}
