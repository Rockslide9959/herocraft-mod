package com.projecthero.mod.client.wolverine.chamber;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.wolverine.chamber.AdamantiumChamberBlock;
import com.projecthero.mod.wolverine.chamber.AdamantiumChamberBlockEntity;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;
import com.projecthero.mod.wolverine.data.WolverineState;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * What moves in the tank, in the model's own pixels (32 x 48 x 32, front -z): the needles going into his hands, then his body, then his
 * skull; the liquid rising and turning to silver; bubbles; the three stage lights; and the glass, its front rolling down out of the cap.
 * After a burst the glass is gone until the tank has mended.
 */
public class AdamantiumChamberRenderer implements BlockEntityRenderer<AdamantiumChamberBlockEntity> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/adamantium_chamber.png");
	private static final ResourceLocation GLASS = ProjectHeroMod.id("textures/entity/adamantium_chamber_glass.png");
	private static final float FLOOR = 6.0f;
	private static final float TOP = 40.0f;
	/** {stage, from x, y, z, to x, y, z}: where a needle rests and where it ends up. The other side is mirrored. */
	private static final float[][] NEEDLES = {
			{0, 2.5f, 19.0f, 16.0f, 5.6f}, {0, 2.5f, 21.5f, 15.0f, 7.2f}, {0, 2.5f, 23.5f, 17.0f, 8.6f},
			{1, 2.5f, 26.0f, 16.0f, 10.6f}, {1, 2.5f, 14.0f, 16.0f, 12.4f}, {1, 2.5f, 10.0f, 16.0f, 12.4f},
			{2, 7.0f, 34.5f, 16.0f, 12.4f}, {2, 7.0f, 32.0f, 17.5f, 12.4f}};

	public AdamantiumChamberRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public boolean shouldRenderOffScreen(AdamantiumChamberBlockEntity be) {
		return true; // the tank is much bigger than its master block
	}

	private static void v(VertexConsumer c, PoseStack.Pose p, float x, float y, float z, float u, float w, int argb, int light, float nx, float ny, float nz) {
		c.addVertex(p, x, y, z).setColor(argb).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}

	/** An upright pane from (x0, z0) to (x1, z1). */
	private static void pane(VertexConsumer c, PoseStack.Pose p, float x0, float z0, float x1, float z1, float y0, float y1, int argb, int light) {
		float nx = x0 == x1 ? Math.signum(x0 - 16) : 0;
		float nz = z0 == z1 ? Math.signum(z0 - 16) : 0;
		float w = (y1 - y0) / (TOP - FLOOR);
		v(c, p, x0, y0, z0, 0, w, argb, light, nx, 0, nz);
		v(c, p, x1, y0, z1, 1, w, argb, light, nx, 0, nz);
		v(c, p, x1, y1, z1, 1, 0, argb, light, nx, 0, nz);
		v(c, p, x0, y1, z0, 0, 0, argb, light, nx, 0, nz);
	}

	private static void box(VertexConsumer c, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
		pane(c, p, x0, z0, x1, z0, y0, y1, argb, light);
		pane(c, p, x0, z1, x1, z1, y0, y1, argb, light);
		pane(c, p, x0, z0, x0, z1, y0, y1, argb, light);
		pane(c, p, x1, z0, x1, z1, y0, y1, argb, light);
		for (int s = 0; s < 2; s++) {
			float y = s == 0 ? y0 : y1;
			float n = s == 0 ? -1 : 1;
			v(c, p, x0, y, z0, 0, 0, argb, light, 0, n, 0);
			v(c, p, x1, y, z0, 1, 0, argb, light, 0, n, 0);
			v(c, p, x1, y, z1, 1, 1, argb, light, 0, n, 0);
			v(c, p, x0, y, z1, 0, 1, argb, light, 0, n, 0);
		}
	}

	private static int mix(int a, int b, float f) {
		int r = 0;
		for (int s = 0; s < 32; s += 8) {
			r |= Math.round(Mth.lerp(f, a >>> s & 255, b >>> s & 255)) << s;
		}
		return r;
	}

	@Override
	public void render(AdamantiumChamberBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (be.getLevel() == null) {
			return;
		}
		float lid = Mth.lerp(partial, be.lidO, be.lid);
		float fill = Mth.lerp(partial, be.fillO, be.fill);
		float time = be.getLevel().getGameTime() % 24000L + partial;
		Player in = be.occupant() == null ? null : be.getLevel().getPlayerByUUID(be.occupant());
		WolverineState s = in == null ? null : in.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		// how far the run is: 0 .. 1, and 1 while the metal sets
		float run = s == null ? 0.0f : s.revamp.chamber().active() ? Mth.clamp(s.revamp.chamber().ms() / (float) ChamberTrial.END_MS, 0.0f, 1.0f) : 1.0f;

		pose.pushPose();
		pose.translate(0.5f, 0.0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(180.0f - be.getBlockState().getValue(AdamantiumChamberBlock.FACING).toYRot()));
		pose.translate(-0.5f, -1.0f, -0.5f);
		pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
		PoseStack.Pose p = pose.last();

		VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (float[] n : NEEDLES) {
			float out = lid >= 1.0f && s != null ? Mth.clamp(n[0] == 0 ? fill * 1.5f : (run * 3.0f - n[0]) * 5.0f, 0.0f, 1.0f) : 0.0f;
			float tip = Mth.lerp(out * out * (3 - 2 * out), n[1] + 1.6f, n[4]);
			for (int m = 0; m < 2; m++) {
				needle(solid, p, m == 1, n[1], tip, n[2], n[3], light);
			}
		}
		for (int m = 0; m < 2; m++) { // the arms the skull needles sit on
			float x = m == 0 ? 7.4f : 23.4f;
			box(solid, p, x, 31.0f, 15.4f, x + 1.2f, 37.0f, 18.0f, 0xFF4A5056, light);
		}
		for (int i = 0; i < 3; i++) { // one light over the door for each stage
			boolean lit = s != null && run * 3.0f >= i + 1.0f;
			boolean on = s != null && lid >= 1.0f && !lit && run * 3.0f >= i && Mth.sin(time * 0.6f) > -0.3f;
			int c = lit ? 0xFFD8F0FF : on ? 0xFFFF5A2A : s != null ? 0xFF4A1C14 : 0xFF2A6A3A;
			box(solid, p, 12.0f + i * 3.0f, 43.4f, 1.5f, 14.0f + i * 3.0f, 44.8f, 2.1f, c, lit || on ? LightTexture.FULL_BRIGHT : light);
		}
		boolean broken = be.glassBroken();
		float low = Mth.lerp(lid, TOP - 1.2f, FLOOR);
		if (!broken) {
			box(solid, p, 5.4f, low, 2.2f, 26.6f, low + 1.2f, 3.0f, 0xFF8A949C, light); // the rail of the front glass
		}
		if (fill > 0.01f) {
			float top = Mth.lerp(fill, FLOOR, TOP - 1.0f) + 0.15f * Mth.sin(time * 0.2f);
			for (int i = 0; i < 34; i++) { // bubbles, thickest round him
				float speed = 0.25f + 0.2f * Mth.frac(i * 0.37f) + run * 0.35f;
				float y = FLOOR + Mth.frac(i * 0.618f + time * speed / (TOP - FLOOR)) * (TOP - FLOOR);
				if (y > top - 0.6f) {
					continue;
				}
				float a = i * 2.4f + Mth.sin(time * 0.1f + i) * 0.25f;
				float r = 6.5f + 4.5f * Mth.frac(i * 0.73f);
				float q = 0.22f + 0.3f * Mth.frac(i * 0.91f);
				float bx = 16 + Mth.cos(a) * r;
				float bz = 16 + Mth.sin(a) * r;
				box(solid, p, bx - q, y - q, bz - q, bx + q, y + q, bz + q, mix(0xFFCFF4E8, 0xFFF2F8FF, run), LightTexture.FULL_BRIGHT);
			}
			int colour = mix(0x385CC8A8, 0x62D4E0EA, run);
			VertexConsumer wet = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
			box(wet, p, 3.4f, FLOOR, 3.4f, 28.6f, top, 28.6f, colour, LightTexture.FULL_BRIGHT);
		}
		if (!broken) {
			VertexConsumer glass = buffers.getBuffer(RenderType.entityTranslucent(GLASS));
			pane(glass, p, 2.6f, 4.0f, 2.6f, 28.0f, FLOOR, TOP, -1, light);
			pane(glass, p, 29.4f, 4.0f, 29.4f, 28.0f, FLOOR, TOP, -1, light);
			pane(glass, p, 5.4f, 29.4f, 26.6f, 29.4f, FLOOR, TOP, -1, light);
			if (lid > 0.01f) {
				pane(glass, p, 5.4f, 2.6f, 26.6f, 2.6f, low, TOP, -1, light);
			}
		}
		pose.popPose();
	}

	/** One syringe along x: a dark barrel on the wall and the steel running in to {@code tip}. */
	private static void needle(VertexConsumer c, PoseStack.Pose p, boolean mirror, float x, float tip, float y, float z, int light) {
		float a0 = mirror ? 32 - x - 1.6f : x;
		float n0 = mirror ? 32 - tip : x + 1.6f;
		float n1 = mirror ? 32 - x - 1.6f : tip;
		box(c, p, a0, y - 0.6f, z - 0.6f, a0 + 1.6f, y + 0.6f, z + 0.6f, 0xFF5A6268, light);
		if (n1 - n0 > 0.02f) {
			box(c, p, n0, y - 0.16f, z - 0.16f, n1, y + 0.16f, z + 0.16f, 0xFFDDE6EC, light);
		}
	}
}
