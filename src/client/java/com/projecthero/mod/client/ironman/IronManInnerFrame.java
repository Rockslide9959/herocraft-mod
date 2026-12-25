package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the silver skeleton under an Iron Man suit's coloured plates ({@link IronManPlates}): ribs, pistons and cabling in
 * bands round the torso, the arms and the legs, drawn on the player's own body parts. Each band slides out of the one before it
 * and stands a little proud of the body until the plates come down over it. Texture: {@code textures/entity/iron_man_inner_frame.png},
 * laid out like a player skin ({@code scratchpad/v01811/gen_inner_frame.js}).
 */
public final class IronManInnerFrame {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/iron_man_inner_frame.png");
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/iron_man_inner_frame_glow.png");

	private IronManInnerFrame() {
	}

	/** The bands of a part: {rows, pixel height of the part}. */
	public static int bands(int part) {
		return part == IronManPlates.BODY ? 3 : part == IronManPlates.R_ARM || part == IronManPlates.L_ARM ? 4 : 3;
	}

	/** Where the frame is right now. */
	public interface State {
		/** How far band {@code row} (0 = top) of {@code part} is out (0 = not there, 1 = home). */
		float out(int part, int row);

		/** How far the plates have closed over that band (1 = shut: the frame lies flat under them). */
		float covered(int part, int row);

		/** The same for the band's back, where that closes on its own. */
		default float backCovered(int part, int row) {
			return covered(part, row);
		}

		/** The chest reactor's light, 0 .. 1.6. */
		float reactor();
	}

	private static final int[] PARTS = { IronManPlates.BODY, IronManPlates.R_ARM, IronManPlates.L_ARM, IronManPlates.R_LEG, IronManPlates.L_LEG };

	/** Draws the frame on {@code model}'s parts ({@code pose} in player-model space). */
	public static void draw(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, State state) {
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		for (int part : PARTS) {
			ModelPart mp = modelPart(model, part);
			int n = bands(part);
			boolean pushed = false;
			for (int row = 0; row < n; row++) {
				float out = state.out(part, row), cover = state.covered(part, row);
				if (out <= 0.01f || cover >= 1f) {
					continue;
				}
				if (!pushed) {
					pose.pushPose();
					mp.translateAndRotate(pose);
					pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
					pushed = true;
				}
				band(pose.last(), vc, light, part, row, n, slim, out, Mth.clamp(cover * 1.8f, 0f, 1f),
						Mth.clamp(state.backCovered(part, row) * 1.8f, 0f, 1f));
			}
			if (pushed) {
				pose.popPose();
			}
		}
		float r = state.reactor();
		if (r > 0.02f && state.out(IronManPlates.BODY, 0) > 0.5f) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
			reactor(pose.last(), buffers, r, state.covered(IronManPlates.BODY, 0));
			pose.popPose();
		}
	}

	private static ModelPart modelPart(PlayerModel<?> m, int part) {
		return switch (part) {
			case IronManPlates.R_ARM -> m.rightArm;
			case IronManPlates.L_ARM -> m.leftArm;
			case IronManPlates.R_LEG -> m.rightLeg;
			case IronManPlates.L_LEG -> m.leftLeg;
			default -> m.body;
		};
	}

	/** One band: a sleeve of the part's box between two of its rows, standing proud of the body. */
	private static void band(PoseStack.Pose p, VertexConsumer vc, int light, int part, int row, int n, boolean slim, float out, float sunk, float sunkBack) {
		float x0, x1, top;
		int u, w;
		boolean mirror = part == IronManPlates.L_ARM || part == IronManPlates.L_LEG;
		switch (part) {
			case IronManPlates.R_ARM, IronManPlates.L_ARM -> {
				x0 = slim ? -2f : -3f;
				x1 = 1f;
				if (mirror) {
					float t = x0;
					x0 = -x1;
					x1 = -t;
				}
				top = -2f;
				u = 40;
				w = 4;
			}
			case IronManPlates.R_LEG, IronManPlates.L_LEG -> {
				x0 = -2f;
				x1 = 2f;
				top = 0f;
				u = 0;
				w = 4;
			}
			default -> {
				x0 = -4f;
				x1 = 4f;
				top = 0f;
				u = 16;
				w = 8;
			}
		}
		float h = 12f / n;
		// it slides down out of the band above it, a size larger, and settles
		float y0 = top + row * h - (1f - out) * h * 0.9f, y1 = y0 + h * (0.25f + 0.75f * out);
		float g = Mth.lerp(sunk, 0.42f + 0.3f * (1f - out), 0.035f);
		x0 -= g;
		x1 += g;
		float z0 = -2f - g, z1 = 2f + Mth.lerp(sunkBack, 0.42f + 0.3f * (1f - out), 0.035f);
		float v0 = (20f + row * h) / 64f, v1 = (20f + (row + 1) * h) / 64f;
		// skin layout, across: right side (4), front (w), left side (4), back (w)
		float a = u / 64f, b = (u + 4) / 64f, c = (u + 4 + w) / 64f, d = (u + 8 + w) / 64f, e = (u + 8 + 2 * w) / 64f;
		float s0 = mirror ? c : a, s1 = mirror ? d : b; // the side texels of the wearer's right (-x) face
		quad(p, vc, light, 0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, mirror ? c : b, mirror ? b : c, v0, v1);
		quad(p, vc, light, 0, 0, 1, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, mirror ? e : d, mirror ? d : e, v0, v1);
		quad(p, vc, light, -1, 0, 0, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, s0, s1, v0, v1);
		quad(p, vc, light, 1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, mirror ? b : c, mirror ? a : d, v0, v1);
		// the ends, so a band sliding along its limb is not a hollow tube
		float tu0 = (u + 4) / 64f, tu1 = (u + 4 + w) / 64f, tv0 = 16f / 64f, tv1 = 20f / 64f;
		quad(p, vc, light, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, tu0, tu1, tv0, tv1);
		quad(p, vc, light, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, tu0, tu1, tv0, tv1);
	}

	/** The frame's texture, for other parts made of the same steel. */
	public static VertexConsumer steel(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
	}

	/** A box wearing the texels {@code u0,v0 .. u1,v1} of the frame's texture on every face (y up: {@code v0} at {@code y1}). */
	public static void box(PoseStack.Pose p, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1, int u0, int v0,
			int u1, int v1) {
		float a = u0 / 64f, b = u1 / 64f, c = v0 / 64f, d = v1 / 64f;
		quad(p, vc, light, 0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, a, b, c, d);
		quad(p, vc, light, 0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, a, b, c, d);
		quad(p, vc, light, 1, 0, 0, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, a, b, c, d);
		quad(p, vc, light, -1, 0, 0, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, a, b, c, d);
		quad(p, vc, light, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, a, b, c, d);
		quad(p, vc, light, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, a, b, c, d);
	}

	/** The arc reactor in the middle of the frame's chest: a bright disc, wider and brighter as it flashes. */
	private static void reactor(PoseStack.Pose p, MultiBufferSource buffers, float r, float covered) {
		VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW));
		float z = -2.75f + 0.5f * covered;
		float s = 1.6f;
		int c = Mth.clamp((int) (255 * Math.min(1f, r)), 0, 255);
		glow(p, vc, s, z, c);
		float halo = Mth.clamp(r - 0.35f, 0f, 1.25f) * (1f - covered);
		if (halo > 0.02f) {
			glow(p, vc, 2.2f + 3.6f * halo, z - 0.12f, (int) (130 * halo));
		}
	}

	private static void glow(PoseStack.Pose p, VertexConsumer vc, float s, float z, int c) {
		c = Mth.clamp(c, 0, 255);
		float cy = 3f;
		float[][] k = { { -s, cy - s, 0, 0 }, { s, cy - s, 1, 0 }, { s, cy + s, 1, 1 }, { -s, cy + s, 0, 1 } };
		for (float[] v : k) {
			vc.addVertex(p, v[0], v[1], z).setColor(c, c, c, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0f, 0f, -1f);
		}
	}

	/** A quad: top-left, top-right, bottom-right, bottom-left as seen from outside. */
	private static void quad(PoseStack.Pose p, VertexConsumer vc, int light, float nx, float ny, float nz, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float u1, float v0, float v1) {
		vertex(p, vc, light, ax, ay, az, u0, v0, nx, ny, nz);
		vertex(p, vc, light, bx, by, bz, u1, v0, nx, ny, nz);
		vertex(p, vc, light, cx, cy, cz, u1, v1, nx, ny, nz);
		vertex(p, vc, light, dx, dy, dz, u0, v1, nx, ny, nz);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int light, float x, float y, float z, float u, float v, float nx,
			float ny, float nz) {
		vc.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(p, nx, ny, nz);
	}
}
