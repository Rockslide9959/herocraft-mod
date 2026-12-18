package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.data.AdamWarlockState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Vector3f;

/**
 * v0.18.7 rebuild (user: "make his cocoon model look better, it looks ai generated rn") of Adam Warlock's golden cocoon (Shift+V, the
 * death save, the Birthing Pod), drawn around any player sealed in it. Not boxes any more: a smooth chrysalis mesh made here, in two
 * layers.
 * <ul>
 *   <li>The <b>shell</b>: an egg (fuller at the base), split into {@link #GORES} ribbed gores that bulge between sunken seams.</li>
 *   <li>The <b>petals</b>: {@link #GORES} pointed petals over it, offset half a gore, from the base up to a tip two thirds of the way up,
 *   their tips curling out a little. They fold up around him as it closes and peel open outward from the base as it bursts.</li>
 * </ul>
 * Painted smooth ({@code cocoon_petal.png}: a warm gradient, a centre vein, a pale rim; {@code scratchpad/adam_warlock/make_adam_warlock_rework.js}),
 * the seams and veins glow and pulse like a slow heartbeat ({@code cocoon_glow.png}, additive). Driven by the synced cocoon times, so
 * everyone sees it; as a player layer it isn't drawn in first person (the HUD tints the screen gold instead).
 */
public class AdamWarlockCocoonLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation PETAL = ProjectHeroMod.id("textures/entity/adam_warlock/cocoon_petal.png");
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/adam_warlock/cocoon_glow.png");
	/** Gores in the shell, and petals over it. */
	static final int GORES = 8;
	/** Grid steps: across a gore / petal, and down. */
	private static final int ACROSS = 4, SHELL_DOWN = 18, PETAL_DOWN = 12;
	/** The egg in the layer's space (blocks, y down; the feet are at 1.5, the top of the head at -0.5). */
	private static final float CY = 0.44f, HALF_H = 1.16f, RADIUS = 0.62f;
	/** Ticks it takes to fold shut, and to burst open. */
	private static final float CLOSE = 10f, OPEN = 8f;
	/** The petals' hinge (near the base) and how far they swing open (radians). */
	private static final float HINGE = 0.9f * Mth.PI, SWING = 1.95f;

	public AdamWarlockCocoonLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** The egg's radius at {@code theta} (0 = top, PI = base): fuller toward the base. */
	static float profile(float theta) {
		float s = Mth.sin(theta);
		return RADIUS * (float) Math.pow(Math.max(0f, s), 0.82) * (1f - 0.1f * Mth.cos(theta));
	}

	static float yAt(float theta) {
		return CY - HALF_H * Mth.cos(theta);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		float p = AdamWarlock.cocoonProgress(player, partialTick);
		if (p < 0f) {
			return;
		}
		AdamWarlockState s = AdamWarlock.peek(player);
		float len = s == null ? 100f : Math.max(1f, s.cocoonUntil - s.cocoonStart);
		float age = p * len;
		float left = len - age;
		float close = Mth.clamp(age / CLOSE, 0f, 1f);
		float burst = left < OPEN ? 1f - left / OPEN : 0f;
		float t = ageInTicks + partialTick;
		// petals: open at the start, folded shut once closed, flung open by the burst
		float shut = 1f - close;
		float open = Math.max(shut * shut * 0.9f, ease(burst));
		// the shell grows up from the feet as it closes, cracks and fades in the burst
		float shellRise = 0.2f + 0.8f * (1f - (1f - close) * (1f - close));
		float shellAlpha = (1f - Mth.clamp(burst * 1.6f, 0f, 1f)) * Mth.clamp(close * 1.5f, 0f, 1f);
		float heart = heartbeat(t);
		float breathe = 1f + 0.015f * heart;

		pose.pushPose();
		// the shell
		if (shellAlpha > 0.02f) {
			pose.pushPose();
			pose.translate(0, 1.5f, 0);
			pose.scale(breathe * (1f + 0.08f * burst), shellRise * (1f + 0.08f * burst), breathe * (1f + 0.08f * burst));
			pose.translate(0, -1.5f, 0);
			int a = Mth.clamp(Math.round(255 * shellAlpha), 0, 255);
			shell(pose, buffers.getBuffer(RenderType.entityTranslucentCull(PETAL)), light, (a << 24) | 0xE8C890);
			int g = Mth.clamp(Math.round(255 * shellAlpha * (0.35f + 0.45f * heart + 0.6f * burst)), 0, 255);
			shell(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, 0xFF000000 | (g << 16) | (g << 8) | g);
			pose.popPose();
		}
		// the petals
		float petalAlpha = 1f - Mth.clamp((burst - 0.6f) / 0.4f, 0f, 1f);
		if (petalAlpha > 0.02f) {
			pose.pushPose();
			pose.scale(breathe, 1f, breathe);
			int a = Mth.clamp(Math.round(255 * petalAlpha), 0, 255);
			petals(pose, buffers.getBuffer(RenderType.entityTranslucentCull(PETAL)), light, (a << 24) | 0xFFFFFF, open);
			int g = Mth.clamp(Math.round(255 * petalAlpha * (0.25f + 0.35f * heart + 0.5f * burst)), 0, 255);
			petals(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, 0xFF000000 | (g << 16) | (g << 8) | g, open);
			pose.popPose();
		}
		pose.popPose();
	}

	private static int shadeArgb(int argb, float k) {
		int r = Math.round(((argb >> 16) & 255) * k), g = Math.round(((argb >> 8) & 255) * k), b = Math.round((argb & 255) * k);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	private static float ease(float x) {
		float u = 1f - Mth.clamp(x, 0f, 1f);
		return 1f - u * u * u;
	}

	/** 0..1, a double beat every 1.6 s (lub-dub), resting low between. */
	static float heartbeat(float t) {
		float c = (t % 32f) / 32f;
		float a = (float) Math.exp(-Math.pow((c - 0.10f) / 0.05f, 2)), b = (float) Math.exp(-Math.pow((c - 0.26f) / 0.06f, 2)) * 0.7f;
		return Mth.clamp(a + b, 0f, 1f);
	}

	/** The ribbed shell: each gore bulges between sunken seams. */
	private static void shell(PoseStack pose, VertexConsumer vc, int light, int argb) {
		float[][] grid = new float[(ACROSS + 1) * (SHELL_DOWN + 1)][];
		for (int g = 0; g < GORES; g++) {
			for (int j = 0; j <= SHELL_DOWN; j++) {
				float theta = Mth.PI * j / SHELL_DOWN;
				for (int i = 0; i <= ACROSS; i++) {
					float u = (float) i / ACROSS;
					float phi = Mth.TWO_PI * (g + u) / GORES;
					float r = profile(theta) * (0.94f + 0.07f * Mth.sin(Mth.PI * u));
					grid[j * (ACROSS + 1) + i] = new float[] { r * Mth.cos(phi), yAt(theta), r * Mth.sin(phi), u, (float) j / SHELL_DOWN };
				}
			}
			quads(pose, vc, light, argb, grid, SHELL_DOWN);
		}
	}

	/** The petals, swung open by {@code open} (0 shut .. 1 flung open) about a hinge near the base. */
	private static void petals(PoseStack pose, VertexConsumer vc, int light, int argb, float open) {
		float[][] grid = new float[(ACROSS + 1) * (PETAL_DOWN + 1)][];
		float angle = open * SWING;
		for (int g = 0; g < GORES; g++) {
			float phiC = Mth.TWO_PI * (g + 1f) / GORES; // the middle of a petal sits over a shell seam
			float hr = profile(HINGE) * 1.08f;
			Vector3f hinge = new Vector3f(hr * Mth.cos(phiC), yAt(HINGE), hr * Mth.sin(phiC));
			Vector3f axis = new Vector3f(-Mth.sin(phiC), 0f, Mth.cos(phiC));
			for (int j = 0; j <= PETAL_DOWN; j++) {
				float v = (float) j / PETAL_DOWN;
				for (int i = 0; i <= ACROSS; i++) {
					float u = (float) i / ACROSS;
					float edge = Math.abs(2f * u - 1f);
					float tip = Mth.PI * (0.30f + 0.2f * (float) Math.pow(edge, 1.6));
					float theta = Mth.lerp(v, tip, 0.97f * Mth.PI);
					float phi = phiC + (u - 0.5f) * Mth.TWO_PI / GORES * 1.06f;
					float curl = 0.06f * Math.max(0f, 1f - v * 3f); // the tips lean out
					float r = profile(theta) * (1.07f + 0.05f * Mth.sin(Mth.PI * u) + curl);
					Vector3f pt = new Vector3f(r * Mth.cos(phi), yAt(theta), r * Mth.sin(phi));
					if (angle > 1.0e-3f) {
						pt.sub(hinge).rotateAxis(angle, axis.x, axis.y, axis.z).add(hinge);
					}
					grid[j * (ACROSS + 1) + i] = new float[] { pt.x, pt.y, pt.z, u, v };
				}
			}
			quads(pose, vc, light, argb, grid, PETAL_DOWN);
		}
	}

	private static void quads(PoseStack pose, VertexConsumer vc, int light, int argb, float[][] grid, int down) {
		PoseStack.Pose last = pose.last();
		for (int j = 0; j < down; j++) {
			for (int i = 0; i < ACROSS; i++) {
				float[] a = grid[j * (ACROSS + 1) + i], b = grid[j * (ACROSS + 1) + i + 1];
				float[] c = grid[(j + 1) * (ACROSS + 1) + i + 1], d = grid[(j + 1) * (ACROSS + 1) + i];
				// normal from the diagonals (layer space is y down, so flip to face outward)
				float ex = c[0] - a[0], ey = c[1] - a[1], ez = c[2] - a[2];
				float fx = d[0] - b[0], fy = d[1] - b[1], fz = d[2] - b[2];
				float nx = ey * fz - ez * fy, ny = ez * fx - ex * fz, nz = ex * fy - ey * fx;
				float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
				if (len < 1.0e-6f) {
					nx = 0f;
					ny = -1f;
					nz = 0f;
				} else {
					nx /= -len;
					ny /= -len;
					nz /= -len;
				}
				// both sides, each wound to face its own way with its own normal (culled), so the insides of the petals light
				// properly when they open: a-d-c-b faces out, a-b-c-d faces in (a little deeper gold)
				int inner = shadeArgb(argb, 0.8f);
				for (float[] q : new float[][] { a, d, c, b }) {
					vc.addVertex(last, q[0], q[1], q[2]).setColor(argb).setUv(q[3], q[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
							.setNormal(last, nx, ny, nz);
				}
				for (float[] q : new float[][] { a, b, c, d }) {
					vc.addVertex(last, q[0], q[1], q[2]).setColor(inner).setUv(q[3], q[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
							.setNormal(last, -nx, -ny, -nz);
				}
			}
		}
	}
}
