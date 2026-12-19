package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.data.AstaState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/**
 * v0.18.10 Asta's transformation orb, drawn for every player who can see him (it is all in his synced {@code AstaState}: the form he is
 * turning into and when the sphere closed). While it is closed: an opaque black sphere that swells round him, swirling, with violet
 * anti-magic crackle full-bright over it and a quick swell just before it goes; he is hidden inside ({@link #hides}). After the burst: a
 * violet shockwave ring racing out along the ground and a thin shell of light blowing outward, both fading in half a second. Nothing is
 * kept here.
 */
public final class AstaOrbRenderer {
	private static final ResourceLocation SWIRL = ProjectHeroMod.id("textures/entity/asta/asta_orb_swirl.png");
	private static final ResourceLocation CRACKLE = ProjectHeroMod.id("textures/entity/asta/asta_orb_crackle.png");
	/** The sphere's radius (blocks): enough to swallow him, sword and all; its centre sits at his middle. */
	public static final float RADIUS = 1.5f, CENTRE = 0.95f;
	private static final float WAVE_LIFE = 12f;
	private static final int LAT = 14, LON = 28;

	private AstaOrbRenderer() {
	}

	/** Inside the closed orb: the player model isn't drawn at all. */
	public static boolean hides(Player p) {
		AstaState s = Asta.peek(p);
		return s != null && s.hasPower && s.orbForm >= 0;
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		long now = mc.level.getGameTime();
		PoseStack pose = context.matrixStack();
		Vec3 cam = context.camera().getPosition();
		for (Player p : mc.level.players()) {
			AstaState s = Asta.peek(p);
			if (s == null || !s.hasPower || s.orbAt <= 0L) {
				continue;
			}
			float age = now - s.orbAt + partial;
			Vec3 at = p.getPosition(partial);
			if (s.orbForm >= 0) {
				pose.pushPose();
				pose.translate(at.x - cam.x, at.y + CENTRE - cam.y, at.z - cam.z);
				closed(context, pose, Math.max(0f, age));
				pose.popPose();
			} else {
				float after = age - AstaConfig.ORB_TICKS;
				if (after >= 0f && after < WAVE_LIFE) {
					pose.pushPose();
					pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
					wave(context, pose, after);
					pose.popPose();
				}
			}
		}
	}

	private static void closed(WorldRenderContext context, PoseStack pose, float age) {
		float open = Mth.clamp(age / 5f, 0f, 1f);
		float grow = 1f - (1f - open) * (1f - open);
		float end = AstaConfig.ORB_TICKS - age;
		float swell = end < 6f ? 1f + (6f - end) / 6f * 0.12f + Mth.sin(age * 2.2f) * 0.02f : 1f + Mth.sin(age * 0.6f) * 0.015f;
		float r = RADIUS * grow * swell;
		if (r < 0.05f) {
			return;
		}
		pose.pushPose();
		pose.mulPose(Axis.YP.rotation(age * 0.12f));
		pose.mulPose(Axis.XP.rotation(Mth.sin(age * 0.05f) * 0.2f));
		sphere(context.consumers().getBuffer(RenderType.entityCutoutNoCull(SWIRL)), pose, r, age * 0.004f, 1f, 1f, 1f, 1f);
		pose.popPose();
		// the crackle: a second shell just outside, turning the other way, its pattern jumping every couple of ticks
		pose.pushPose();
		int jump = (int) (age / 2f);
		pose.mulPose(Axis.YP.rotation(-age * 0.2f + jump * 1.7f));
		pose.mulPose(Axis.ZP.rotation(jump * 0.9f));
		float flick = 0.55f + 0.45f * Mth.abs(Mth.sin(age * 1.3f));
		sphere(context.consumers().getBuffer(RenderType.eyes(CRACKLE)), pose, r * 1.015f, jump * 0.37f, flick, flick, flick, 1f);
		pose.popPose();
	}

	/** A UV sphere; u runs round it, v pole to pole, shifted by {@code vShift}. */
	private static void sphere(VertexConsumer vc, PoseStack pose, float r, float vShift, float cr, float cg, float cb, float ca) {
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		int light = 0xF000F0;
		for (int j = 0; j < LAT; j++) {
			float a0 = Mth.PI * j / LAT - Mth.HALF_PI, a1 = Mth.PI * (j + 1) / LAT - Mth.HALF_PI;
			float y0 = Mth.sin(a0), y1 = Mth.sin(a1), c0 = Mth.cos(a0), c1 = Mth.cos(a1);
			float v0 = j / (float) LAT + vShift, v1 = (j + 1) / (float) LAT + vShift;
			for (int i = 0; i < LON; i++) {
				float b0 = Mth.TWO_PI * i / LON, b1 = Mth.TWO_PI * (i + 1) / LON;
				float u0 = i / (float) LON, u1 = (i + 1) / (float) LON;
				vert(vc, last, m, r, Mth.cos(b0) * c0, y0, Mth.sin(b0) * c0, u0, v0, light, cr, cg, cb, ca);
				vert(vc, last, m, r, Mth.cos(b1) * c0, y0, Mth.sin(b1) * c0, u1, v0, light, cr, cg, cb, ca);
				vert(vc, last, m, r, Mth.cos(b1) * c1, y1, Mth.sin(b1) * c1, u1, v1, light, cr, cg, cb, ca);
				vert(vc, last, m, r, Mth.cos(b0) * c1, y1, Mth.sin(b0) * c1, u0, v1, light, cr, cg, cb, ca);
			}
		}
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose last, Matrix4f m, float r, float x, float y, float z, float u, float v, int light,
			float cr, float cg, float cb, float ca) {
		vc.addVertex(m, x * r, y * r, z * r).setColor(cr, cg, cb, ca).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(last, x, y, z);
	}

	/** The burst: a violet ring racing out along the ground and a thin shell blowing outward, both fading. */
	private static void wave(WorldRenderContext context, PoseStack pose, float after) {
		float k = after / WAVE_LIFE;
		float fade = (1f - k) * (1f - k);
		VertexConsumer vc = context.consumers().getBuffer(RenderType.debugQuads());
		Matrix4f m = pose.last().pose();
		float outer = 0.8f + k * 5.5f, inner = Math.max(0f, outer - 0.9f + k * 0.4f);
		ring(vc, m, 0.08f, inner, outer, 0.42f, 0.2f, 0.7f, 0.75f * fade);
		ring(vc, m, 0.1f, Math.max(0f, inner - 0.25f), inner, 0.75f, 0.55f, 1f, 0.5f * fade);
		// the shell: latitude bands of a sphere centred at his middle, brightest at the equator
		float r = RADIUS * (1f + k * 2.2f);
		int bands = 8;
		for (int j = 0; j < bands; j++) {
			float a0 = Mth.PI * j / bands - Mth.HALF_PI, a1 = Mth.PI * (j + 1) / bands - Mth.HALF_PI;
			float y0 = CENTRE + Mth.sin(a0) * r, y1 = CENTRE + Mth.sin(a1) * r, c0 = Mth.cos(a0) * r, c1 = Mth.cos(a1) * r;
			float al0 = 0.35f * fade * Mth.cos(a0), al1 = 0.35f * fade * Mth.cos(a1);
			for (int i = 0; i < LON; i++) {
				float b0 = Mth.TWO_PI * i / LON, b1 = Mth.TWO_PI * (i + 1) / LON;
				quad2(vc, m, Mth.cos(b0) * c0, y0, Mth.sin(b0) * c0, Mth.cos(b1) * c0, y0, Mth.sin(b1) * c0, Mth.cos(b1) * c1, y1, Mth.sin(b1) * c1,
						Mth.cos(b0) * c1, y1, Mth.sin(b0) * c1, 0.5f, 0.3f, 0.85f, al0, al1);
			}
		}
	}

	private static void ring(VertexConsumer vc, Matrix4f m, float y, float inner, float outer, float r, float g, float b, float a) {
		if (a < 0.01f || outer <= inner) {
			return;
		}
		for (int i = 0; i < LON * 2; i++) {
			float t0 = Mth.TWO_PI * i / (LON * 2), t1 = Mth.TWO_PI * (i + 1) / (LON * 2);
			float c0 = Mth.cos(t0), s0 = Mth.sin(t0), c1 = Mth.cos(t1), s1 = Mth.sin(t1);
			quad2(vc, m, c0 * inner, y, s0 * inner, c1 * inner, y, s1 * inner, c1 * outer, y, s1 * outer, c0 * outer, y, s0 * outer, r, g, b, a * 0.4f, a);
		}
	}

	/** One quad, both windings (seen from above and below, inside and out). */
	private static void quad2(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
			float x3, float y3, float z3, float r, float g, float b, float a01, float a23) {
		vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a01);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a01);
		vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a23);
		vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a23);
		vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a23);
		vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a23);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a01);
		vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a01);
	}
}
