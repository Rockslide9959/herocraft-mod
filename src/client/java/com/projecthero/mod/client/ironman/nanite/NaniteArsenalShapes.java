package com.projecthero.mod.client.ironman.nanite;

import static com.projecthero.mod.client.ironman.nanite.NaniteFormLayer.box;
import static com.projecthero.mod.client.ironman.nanite.NaniteFormLayer.side;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.NaniteLooks.Look;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the shapes of the weapons the Mk XVII to XX got later ({@link NaniteForm} kinds from {@link NaniteForm#GLOVES} up), drawn by
 * {@link NaniteFormLayer} on the body and on the first-person arm. Arm space as there: x -3..1, the fist ends at y 10, forward is +y.
 */
final class NaniteArsenalShapes {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final float PX = 1f / 16f;
	private static final int FULL = LightTexture.FULL_BRIGHT;

	private NaniteArsenalShapes() {
	}

	static boolean twoArms(int kind) {
		return kind == NaniteForm.GLOVES || kind == NaniteForm.GATLING || kind == NaniteForm.SAWS || kind == NaniteForm.CLAWS || kind == NaniteForm.TASERS || kind == NaniteForm.GRAB || kind == NaniteForm.TWIN_CANNONS;
	}

	/** A round bar along the arm: three boxes turned against each other. */
	private static void tube(PoseStack pose, VertexConsumer vc, float y0, float y1, float r, int rgb, int light, float turn) {
		pose.pushPose();
		pose.translate(-PX, 0, 0);
		pose.mulPose(Axis.YP.rotationDegrees(turn));
		for (int i = 0; i < 3; i++) {
			box(pose, vc, -r * 0.96f, y0, -r * 0.42f, r * 0.96f, y1, r * 0.42f, rgb, light);
			pose.mulPose(Axis.YP.rotationDegrees(60));
		}
		pose.popPose();
	}

	static void arm(PoseStack pose, MultiBufferSource buffers, int light, int kind, Look l, float k, double age, int s) {
		if (kind < NaniteForm.GLOVES) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		switch (kind) {
			case NaniteForm.GLOVES -> {
				float w = 2.6f + 3.6f * k, end = 9f + 9f * k;
				box(pose, vc, -1f - w * 0.72f, 3.5f, -w * 0.72f, -1f + w * 0.72f, 7.5f, w * 0.72f, l.dark(), light);
				box(pose, vc, -1f - w * 0.8f, 5f, -w * 0.8f, -1f + w * 0.8f, 5.8f, w * 0.8f, l.glow(), FULL);
				box(pose, vc, -1f - w, 7.5f, -w, -1f + w, end, w, l.plate(), light);
				box(pose, vc, -1f - w * 1.04f, 9f, -w * 0.3f, -1f + w * 1.04f, end - 2f, w * 0.3f, l.dark(), light);
				for (int i = 0; i < 4; i++) { // the knuckles
					float z = -w + w * 0.5f * i;
					box(pose, vc, -1f - w * 0.9f, end, z + 0.2f, -1f + w * 0.6f, end + 2.2f * k, z + w * 0.5f - 0.2f, l.plate(), light);
				}
				box(pose, vc, -1f + s * w * 0.4f, 9.5f, -w - 2f * k, -1f + s * w * 0.4f + s * 2.4f * k, end - 1f, -w, l.dark(), light); // the thumb
				for (int i = -1; i <= 1; i += 2) { // jets behind the fist push it on
					box(pose, vc, -1f + i * w * 0.55f - 0.8f, 1.5f, w * 0.5f, -1f + i * w * 0.55f + 0.8f, 7f, w * 0.5f + 1.6f, l.dark(), light);
					box(pose, vc, -1f + i * w * 0.55f - 0.5f, 0.4f - 1.6f * k, w * 0.5f + 0.3f, -1f + i * w * 0.55f + 0.5f, 1.5f, w * 0.5f + 1.3f, l.glow(), FULL);
				}
			}
			case NaniteForm.ARM_CANNON -> {
				float full = Mth.clamp((float) age / com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal.CANNON_FULL_TICKS, 0f, 1f), end = 10f + 13f * k;
				tube(pose, vc, 3f, 8f, 3.4f, l.dark(), light, 0);
				tube(pose, vc, 8f, end, 3.2f + 0.8f * k, l.plate(), light, 0);
				tube(pose, vc, end, end + 2.2f, 4.6f * k, l.dark(), light, 0);
				tube(pose, vc, end + 2f, end + 2.35f, 3.2f * k, l.glow(), FULL, 0);
				for (int i = 0; i < 3; i++) { // rings of light fill up towards the muzzle while it charges
					float y = 10.5f + i * 3.6f * k;
					tube(pose, vc, y, y + 0.9f, 4.3f * k, full * 3f > i ? l.glow() : 0x2A3038, full * 3f > i ? FULL : light, 0);
				}
				float r = (0.6f + 1.9f * full) * k * (1f + 0.08f * Mth.sin((float) age * 1.7f));
				tube(pose, vc, end + 2.4f, end + 2.4f + r, r, 0xFFFFFF, FULL, (float) age * 20f);
			}
			case NaniteForm.GATLING -> {
				float turn = (float) (age * Math.min(38.0, age * 5.0)) * s, end = 10f + 13f * k;
				tube(pose, vc, 3f, 10f, 3.3f, l.plate(), light, 0);
				tube(pose, vc, 8.6f, 10.6f, 3.7f * k, l.dark(), light, 0);
				box(pose, vc, -3.4f, 4f, 2.4f, 1.4f, 9f, 5.2f * k, l.dark(), light); // the drum
				pose.pushPose();
				pose.translate(-PX, 0, 0);
				pose.mulPose(Axis.YP.rotationDegrees(turn));
				for (int i = 0; i < 6; i++) {
					pose.pushPose();
					pose.mulPose(Axis.YP.rotationDegrees(60f * i));
					box(pose, vc, 1.2f, 10f, -0.55f, 2.3f, end, 0.55f, i % 2 == 0 ? 0x6E727C : l.dark(), light);
					box(pose, vc, 1.45f, end, -0.3f, 2.05f, end + 0.25f, 0.3f, 0xFFC870, FULL);
					pose.popPose();
				}
				pose.popPose();
				tube(pose, vc, 15f * k, 16.4f * k, 2.9f, l.plate(), light, 0);
				tube(pose, vc, end - 1.8f, end - 0.6f, 2.8f, l.plate(), light, 0);
			}
			case NaniteForm.SWORD -> {
				box(pose, vc, -3.5f, 5f, -2.5f, 1.5f, 9.4f, 2.5f, l.dark(), light);
				box(pose, vc, -1.9f, 9.4f, -3.2f, -0.1f, 11f, 3.2f, l.plate(), light);
				float len = 27f * k;
				for (int i = 0; i < 6; i++) { // a plate spine, bending back, with a wide edge of light in front of it
					float a = 11f + len * i / 6f, b = 11f + len * (i + 1) / 6f, bend = i * i * 0.13f, wide = i == 5 ? 1.4f : 3.0f - i * 0.12f;
					box(pose, vc, -1.5f, a, bend + 0.4f, -0.5f, b, bend + 1.7f - i * 0.12f, l.plate(), light);
					box(pose, vc, -1.25f, a, bend - wide + 0.4f, -0.75f, b, bend + 0.4f, l.glow(), FULL);
					box(pose, vc, -1.12f, a, bend - wide + 0.1f, -0.88f, b, bend - wide + 0.7f, 0xFFFFFF, FULL);
				}
			}
			case NaniteForm.TASER -> {
				box(pose, vc, -3.5f, 5f, -2.6f, 1.5f, 10.4f, 2.6f, l.dark(), light);
				box(pose, vc, -3.7f, 7f, -1f, 1.7f, 8.2f, 1f, l.plate(), light);
				for (int i = -1; i <= 1; i += 2) {
					box(pose, vc, -1f + i * 1.5f - 0.35f, 10.4f, -0.35f, -1f + i * 1.5f + 0.35f, 10.4f + 6f * k, 0.35f, 0xC8CCD4, light);
					box(pose, vc, -1f + i * 1.5f - 0.6f, 10.4f + 6f * k, -0.6f, -1f + i * 1.5f + 0.6f, 11.6f + 6f * k, 0.6f, l.glow(), FULL);
				}
				float z = 0.5f * Mth.sin((float) age * 3.1f);
				box(pose, vc, -2.4f, 11.1f + 5.6f * k, z - 0.12f, 0.4f, 11.4f + 5.6f * k, z + 0.12f, 0xFFFFFF, FULL); // it arcs between the prongs
			}
			case NaniteForm.SAWS -> { // the open fork the disc flew out of
				box(pose, vc, -3.4f, 5f, -2.5f, 1.4f, 10f, 2.5f, l.dark(), light);
				for (int i = -1; i <= 1; i += 2) {
					box(pose, vc, -1.6f, 9.5f, i * 2.6f - 0.6f, -0.4f, 9.5f + 6f * k, i * 2.6f + 0.6f, l.plate(), light);
					box(pose, vc, -1.4f, 9.5f + 6f * k, i * 2.1f - 0.7f, -0.6f, 10.6f + 6f * k, i * 2.1f + 0.7f, l.glow(), FULL);
				}
				box(pose, vc, -2f, 10f, -0.9f, 0f, 11.6f, 0.9f, l.glow(), FULL);
			}
			case NaniteForm.RAIL -> {
				float len = 32f * k, hot = Mth.clamp((float) age / com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal.RAIL_AIM_TICKS, 0f, 1f);
				box(pose, vc, -3.9f, 3.5f, -3f, 1.9f, 11f, 3f, l.dark(), light);
				for (int i = -1; i <= 1; i += 2) {
					box(pose, vc, -1.9f, 9f, i * 2f - 0.8f, -0.1f, 11f + len, i * 2f + 0.8f, l.plate(), light);
					box(pose, vc, -1.3f, 11f, i * 1.15f - 0.12f, -0.7f, 10.6f + len, i * 1.15f + 0.12f, l.glow(), FULL);
				}
				for (int i = 0; i < 4; i++) { // coils light up one after the other
					float y = 13f + len * i / 4.4f;
					boolean on = hot * 4f > i;
					box(pose, vc, -2.4f, y, -3.1f, 0.4f, y + 1.5f, 3.1f, on ? l.glow() : l.dark(), on ? FULL : light);
				}
				box(pose, vc, -1.25f, 11f, -0.3f, -0.75f, 11f + len * hot, 0.3f, 0xFFFFFF, FULL);
			}
			case NaniteForm.SONIC_ARM -> {
				tube(pose, vc, 4f, 9.5f, 3.1f, l.dark(), light, 0);
				for (int i = 0; i < 5; i++) { // a horn, wider and wider
					tube(pose, vc, 9.5f + i * 2.1f * k, 11.6f + i * 2.1f * k, 2.2f + i * 1.15f * k, i % 2 == 0 ? l.plate() : l.dark(), light, 30f * i);
				}
				float end = 11.6f + 8.4f * k, beat = (float) (age * 0.45 % 1.0);
				tube(pose, vc, end, end + 0.3f, 5.4f * k, l.glow(), FULL, 0);
				tube(pose, vc, end + 0.2f, end + 0.5f, 5.2f * k * beat, 0xFFFFFF, FULL, 0);
			}
			case NaniteForm.CLAWS -> { // the hand runs out into four hooked claws
				float wob = 0.25f * Mth.sin((float) age * 1.1f);
				box(pose, vc, -3.7f, 5f, -2.8f, 1.7f, 10.6f, 2.8f, l.plate(), light);
				for (int i = 0; i < 4; i++) {
					float z = -2.7f + i * 1.8f;
					for (int j = 0; j < 5; j++) {
						float a = 10.4f + j * 2.7f * k, h = 0.62f - j * 0.1f, hook = -s * (j * j * 0.22f) + wob * j * 0.3f, spread = (i - 1.5f) * j * 0.22f;
						box(pose, vc, -1f - h * 1.5f + hook, a, z - h + spread, -1f + h * 1.5f + hook, a + 2.9f * k, z + h + spread, j % 2 == 0 ? l.plate() : l.dark(), light);
						box(pose, vc, -1f - h * 1.5f + hook - s * 0.12f, a, z - h * 0.35f + spread, -1f + h * 1.5f + hook - s * 0.12f, a + 2.8f * k, z + h * 0.35f + spread, l.glow(), FULL);
					}
				}
			}
			case NaniteForm.TASERS -> { // three prongs grow out over the fist, sparks jumping between them
				box(pose, vc, -3.6f, 4.5f, -2.7f, 1.6f, 10.4f, 2.7f, l.plate(), light);
				for (int i = -1; i <= 1; i++) {
					float x = -1f + i * 1.7f, y = 10.4f + (i == 0 ? 7f : 5.4f) * k;
					box(pose, vc, x - 0.45f, 10f, -0.45f, x + 0.45f, y, 0.45f, l.dark(), light);
					box(pose, vc, x - 0.7f, y, -0.7f, x + 0.7f, y + 1.3f, 0.7f, 0x89CFFF, FULL);
				}
				float z = 0.6f * Mth.sin((float) age * 3.1f), y = 12f + (float) (age * 1.3 % 4.0) * k;
				box(pose, vc, -2.7f, y, z - 0.12f, 0.7f, y + 0.3f, z + 0.12f, 0xFFFFFF, FULL);
			}
			case NaniteForm.GRAB -> { // the root of the tendril: its length is in the world
				for (int i = 0; i < 5; i++) {
					float r = 3f - i * 0.35f, x = 0.5f * Mth.sin((float) age * 0.8f + i);
					box(pose, vc, -1f - r + x, 5f + i * 2.2f * k, -r, -1f + r + x, 7.4f + i * 2.2f * k, r, i % 2 == 0 ? l.plate() : l.dark(), light);
				}
				box(pose, vc, -1.7f, 15f * k, -0.7f, -0.3f, 16.5f * k, 0.7f, l.glow(), FULL);
			}
			case NaniteForm.ELBOW -> { // a jet opens behind the elbow, a ram over the fist
				tube(pose, vc, 1.5f, 6f, 3.1f, l.plate(), light, 0);
				tube(pose, vc, 1.5f - 3f * k, 1.6f, 2.5f, l.dark(), light, 0);
				float jet = (4f + 2f * Mth.sin((float) age * 2.7f)) * k * Mth.clamp((9f - (float) age) / 4f, 0f, 1f);
				if (jet > 0.1f) {
					tube(pose, vc, 1.4f - 3f * k - jet, 1.5f - 3f * k, 1.7f, 0xFF7A3A, FULL, (float) age * 25f);
					tube(pose, vc, 1.4f - 3f * k - jet * 0.6f, 1.6f - 3f * k, 1.0f, 0xFFF0D0, FULL, (float) age * -25f);
				}
				box(pose, vc, -1f - 3.1f * k, 8f, -3.1f * k, -1f + 3.1f * k, 10.5f + 3f * k, 3.1f * k, l.plate(), light);
				box(pose, vc, -1f - 3.2f * k, 10f, -1f, -1f + 3.2f * k, 10.8f + 3f * k, 1f, l.dark(), light);
			}
			case NaniteForm.BIG_HAMMER -> {
				float w = 9f * k, h = 5.5f * k, y = 9f + 16f * k;
				tube(pose, vc, 5f, y + 1f, 1.7f, l.dark(), light, 0);
				for (int i = 0; i < 3; i++) {
					box(pose, vc, -3f, 10f + i * 4.6f * k, -2f, 1f, 11.4f + i * 4.6f * k, 2f, l.plate(), light);
				}
				box(pose, vc, -1f - h, y, -w, -1f + h, y + 2 * h, w, l.plate(), light);
				for (int i = -1; i <= 1; i += 2) { // its two faces
					box(pose, vc, -1f - h * 1.15f, y - h * 0.15f, i * w - 1.4f, -1f + h * 1.15f, y + h * 2.15f, i * w + 1.4f, l.dark(), light);
					box(pose, vc, -1f - h * 0.5f, y + h * 0.5f, i * (w + 1.45f) - 0.1f, -1f + h * 0.5f, y + h * 1.5f, i * (w + 1.45f) + 0.1f, l.glow(), FULL);
				}
				box(pose, vc, -1f - h - 0.12f, y + h * 0.8f, -w * 0.7f, -1f + h + 0.12f, y + h * 1.2f, w * 0.7f, l.glow(), FULL);
			}
			case NaniteForm.TWIN_CANNONS -> { // the whole forearm is a barrel; it kicks back when it is its turn
				float end = 10f + 11f * k, turn = (float) (age / com.projecthero.mod.ironman.ability.era1.EndoSymMoves.CANNONS_EVERY % 2.0) - (s < 0 ? 1f : 0f);
				float kick = age > com.projecthero.mod.ironman.ability.era1.EndoSymMoves.CANNONS_SPIN && turn >= 0f && turn < 1f ? (1f - turn) * 1.6f : 0f;
				tube(pose, vc, 3f, 9f, 3.5f, l.plate(), light, 0);
				tube(pose, vc, 9f - kick, end - kick, 2.6f, l.dark(), light, 0);
				for (int i = 0; i < 3; i++) {
					tube(pose, vc, 10.5f + i * 3.2f * k - kick, 11.7f + i * 3.2f * k - kick, 3.3f, l.plate(), light, 0);
				}
				tube(pose, vc, end - 1.4f - kick, end + 0.8f - kick, 3.8f * k, l.plate(), light, 0);
				tube(pose, vc, end + 0.7f - kick, end + 1f - kick, 2.4f * k, 0xFF4A34, FULL, 0);
			}
			default -> {
			}
		}
	}

	/** Body space: neck y 0, waist y 12, front z -2. */
	static void back(PoseStack pose, MultiBufferSource buffers, int light, int kind, Look l, float k, double age) {
		if (kind != NaniteForm.RACKS) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		int gone = Mth.clamp((int) ((age - 6) / 2) + 1, 0, 10);
		for (int s = -1; s <= 1; s += 2) {
			side(pose, vc, s, 3.6f, -2f * k, 2f, 5.6f, 5f, 3.8f, l.dark(), light); // the post on his back
			float y = -7.5f * k;
			side(pose, vc, s, 3.2f, y, -2.6f, 9.6f, y + 5.4f * k, 3.4f, l.plate(), light);
			side(pose, vc, s, 3.0f, y - 0.4f, -1.6f, 9.8f, y + 0.4f, 2.4f, l.dark(), light);
			for (int i = 0; i < 5; i++) { // five tubes each; a fired one is dark
				float x = 3.8f + (i % 3) * 1.95f + (i > 2 ? 0.95f : 0), ty = y + 0.8f * k + (i / 3) * 2.3f * k;
				boolean full = i * 2 + (s > 0 ? 1 : 0) >= gone;
				side(pose, vc, s, x, ty, -3f, x + 1.4f, ty + 1.6f * k, -2.5f, 0x15171C, light);
				if (full) {
					side(pose, vc, s, x + 0.3f, ty + 0.35f * k, -3.9f, x + 1.1f, ty + 1.2f * k, -2.9f, 0xFF7A3A, FULL);
				}
			}
			side(pose, vc, s, 9.6f, y + 1f * k, -2f, 9.9f, y + 1.7f * k, 2.8f, l.glow(), FULL);
		}
	}
}
