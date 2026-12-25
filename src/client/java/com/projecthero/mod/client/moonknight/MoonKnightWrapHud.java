package com.projecthero.mod.client.moonknight;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.moonknight.MoonKnightAlter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: his own view while his head is wrapped: the strips come in from behind him on both sides and lie along the edges of the
 * screen, then draw tight and are gone. The middle always stays clear.
 */
public final class MoonKnightWrapHud {
	private static final ResourceLocation CLOTH = ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "textures/entity/moon_knight_bandage.png");
	/** Each strip: its middle down the screen, its width (both of the screen's height), its tilt in degrees, when it comes (0..1). */
	private static final float[][] STRIPS = { { 0.0f, 0.06f, 2f, 0f }, { 1.0f, 0.065f, 2.5f, 0.1f }, { 0.05f, 0.055f, -2.5f, 0.25f }, { 0.95f, 0.06f, -2f, 0.35f },
			{ 0.1f, 0.05f, 1.5f, 0.5f }, { 0.9f, 0.05f, 2f, 0.65f }, { 0.02f, 0.06f, -1f, 0.8f }, { 0.98f, 0.055f, -1f, 1f } };

	private MoonKnightWrapHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || !mc.options.getCameraType().isFirstPerson() || !MoonKnightReveal.forming(mc.player)
				|| MoonKnightReveal.swapFrom(mc.player) != null) {
			return;
		}
		MoonKnightAlter alter = MoonKnightReveal.wearing(mc.player);
		float scene = MoonKnightReveal.scene(mc.player, delta.getGameTimeDeltaPartialTick(false)), done = MoonKnightWeave.done(alter, MoonKnightWeave.HEAD);
		float from = MoonKnightWeave.leaves(alter, MoonKnightWeave.HEAD, 0f), takes = MoonKnightWeave.takes(alter, MoonKnightWeave.HEAD);
		float tight = Mth.clamp((scene - done) / 3f, 0f, 1f);
		if (scene <= from || tight >= 1f) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		boolean thin = alter == MoonKnightAlter.STEVEN;
		float tone = alter == MoonKnightAlter.JAKE ? 0.3f : 0.86f;
		RenderSystem.enableBlend();
		for (int i = 0; i < STRIPS.length; i++) {
			float[] s = STRIPS[i];
			float laid = Mth.clamp((scene - from - s[3] * Math.max(0f, done - from - takes)) / takes, 0f, 1f);
			if (laid <= 0f) {
				continue;
			}
			laid = 1f - (1f - laid) * (1f - laid);
			boolean top = s[0] < 0.5f;
			float wide = s[1] * h * (thin ? 0.3f : 1f), scale = wide / 8f;
			float out = (1f - laid) * -0.05f + tight * 0.16f; // drawn tight: off past the edge
			float shade = tone * (1f - 0.08f * (i % 3));
			g.setColor(shade, shade, shade * 0.98f, 1f - tight);
			for (int side = -1; side <= 1; side += 2) {
				g.pose().pushPose();
				g.pose().translate(w / 2f, (s[0] + (top ? -out : out)) * h, 0f);
				g.pose().mulPose(Axis.ZP.rotationDegrees(s[2] + side * (1f - laid) * (top ? -14f : 14f)));
				g.pose().scale(scale, scale, 1f);
				float reach = (w * 0.56f) / scale; // from past the edge of the screen in to the middle
				float end = reach * laid, taper = laid < 0.98f ? 28f : 0f;
				for (float at = 0f; at < end; ) {
					boolean tip = at >= end - taper; // the loose end runs out to a point
					int len = Math.max(1, Math.min(tip ? 4 : 32, (int) Math.ceil((tip || taper == 0f ? end : end - taper) - at)));
					float x = side < 0 ? -reach + at : reach - at - len, high = tip ? Math.max(0.12f, (end - at) / taper) : 1f;
					at += len;
					g.pose().pushPose();
					g.pose().translate(x, 0f, 0f);
					g.pose().scale(1f, high, 1f);
					g.pose().translate(0f, -4f, 0f);
					g.blit(CLOTH, 0, 0, tip ? at % 28f : 0f, i % 2 * 8f, len, 8, 32, 16);
					g.pose().popPose();
				}
				g.pose().popPose();
			}
		}
		g.setColor(1f, 1f, 1f, 1f);
	}
}
