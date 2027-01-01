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
		return kind == NaniteForm.GLOVES || kind == NaniteForm.GATLING || kind == NaniteForm.SAWS || kind == NaniteForm.TASERS || kind == NaniteForm.GRAB || kind == NaniteForm.TWIN_CANNONS || kind == NaniteForm.BUSTER_FISTS || kind == NaniteForm.PULSE_HANDS || kind == NaniteForm.TRI_BEAM;
	}

	/** The Hulkbuster form: thick plates over the whole suit, on every part of the body. */
	static void buster(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.client.model.PlayerModel<?> model, Look l) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		pose.pushPose();
		model.body.translateAndRotate(pose);
		box(pose, vc, -5.6f, -0.6f, -4.2f, 5.6f, 7.4f, 4.4f, l.plate(), light);
		box(pose, vc, -4.8f, 7.4f, -3.4f, 4.8f, 11.6f, 3.4f, l.dark(), light);
		box(pose, vc, -5.8f, 1.2f, -4.4f, -2.6f, 5.8f, -4.1f, l.dark(), light);
		box(pose, vc, 2.6f, 1.2f, -4.4f, 5.8f, 5.8f, -4.1f, l.dark(), light);
		box(pose, vc, -1.5f, 2f, -4.6f, 1.5f, 5f, -4.1f, l.glow(), FULL);
		for (int s = -1; s <= 1; s += 2) { // the big shoulders and the jets behind them
			side(pose, vc, s, 4.6f, -2.6f, -3.8f, 9.8f, 2.6f, 3.8f, l.plate(), light);
			side(pose, vc, s, 5.2f, -3.2f, -2.6f, 9.2f, -2.6f, 2.6f, l.dark(), light);
			side(pose, vc, s, 9.8f, -1f, -1.2f, 10f, 1.4f, 1.2f, l.glow(), FULL);
			side(pose, vc, s, 1.4f, 0.4f, 4.4f, 4.6f, 6.6f, 6.4f, l.dark(), light);
			side(pose, vc, s, 2f, 6.6f, 4.8f, 4f, 7f, 6f, l.glow(), FULL);
		}
		pose.popPose();
		for (int s = -1; s <= 1; s += 2) {
			pose.pushPose();
			(s > 0 ? model.rightLeg : model.leftLeg).translateAndRotate(pose);
			box(pose, vc, -3f, 0.5f, -3f, 3f, 5.4f, 3f, l.dark(), light);
			box(pose, vc, -3.5f, 5.4f, -3.5f, 3.5f, 10.6f, 3.3f, l.plate(), light);
			box(pose, vc, -3.8f, 10.2f, -4.4f, 3.8f, 12.1f, 3.6f, l.plate(), light);
			box(pose, vc, -1f, 6.4f, -3.7f, 1f, 8.4f, -3.4f, l.glow(), FULL);
			pose.popPose();
			pose.pushPose();
			(s > 0 ? model.rightArm : model.leftArm).translateAndRotate(pose);
			pose.translate(s > 0 ? 0 : 2 * PX, 0, 0);
			busterArm(pose, buffers, light, l, s);
			pose.popPose();
		}
	}

	/** Arm space. */
	static void busterArm(PoseStack pose, MultiBufferSource buffers, int light, Look l, int s) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		box(pose, vc, -3.8f, 1.6f, -2.9f, 1.8f, 5f, 2.9f, l.dark(), light);
		box(pose, vc, -4.8f, 5f, -3.8f, 2.8f, 10.4f, 3.8f, l.plate(), light);
		box(pose, vc, -5f, 6.6f, -1f, 3f, 7.6f, 1f, l.glow(), FULL);
		box(pose, vc, -4.2f, 10.4f, -3.2f, 2.2f, 13.6f, 3.2f, l.dark(), light);
		for (int i = 0; i < 4; i++) {
			box(pose, vc, -4.3f, 13f, -3f + i * 1.55f, 1.4f, 14.4f, -1.75f + i * 1.55f, l.plate(), light);
		}
		box(pose, vc, s * 2.6f - 1.8f, 10.8f, -4.6f, s * 2.6f - 0.2f, 13.6f, -3.2f, l.plate(), light);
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
			case NaniteForm.BUSTER_FISTS -> {
				float w = 3f + 5f * k, end = 10f + 11f * k;
				box(pose, vc, -1f - w * 0.7f, 1f, -w * 0.7f, -1f + w * 0.7f, 6f, w * 0.7f, l.dark(), light);
				box(pose, vc, -1f - w * 0.85f, 5f, -w * 0.85f, -1f + w * 0.85f, 11f, w * 0.85f, l.plate(), light);
				for (int i = -1; i <= 1; i += 2) { // pistons down both sides
					box(pose, vc, -1f + i * w * 0.95f - 0.7f, 3f, -0.9f, -1f + i * w * 0.95f + 0.7f, 12f, 0.9f, 0xB8BEC8, light);
				}
				box(pose, vc, -1f - w, 11f, -w, -1f + w, end, w, l.dark(), light);
				for (int i = 0; i < 4; i++) {
					float z = -w + w * 0.5f * i;
					box(pose, vc, -1f - w * 0.95f, end - 0.5f, z + 0.25f, -1f + w * 0.6f, end + 2.6f * k, z + w * 0.5f - 0.25f, l.plate(), light);
				}
				box(pose, vc, -1f - w - 0.15f, 12.5f, -w * 0.35f, -1f + w + 0.15f, end - 2f, w * 0.35f, l.glow(), FULL);
				box(pose, vc, -1f - w * 0.35f, 12.5f, -w - 0.15f, -1f + w * 0.35f, end - 2f, w + 0.15f, l.glow(), FULL);
			}
			case NaniteForm.GUN_ARM -> { // square and heavy, with a slide that jumps back at every shot
				float end = 10f + 12f * k, kick = age < 6 ? 0f : (float) Math.max(0.0, 1.0 - (age - 6) % com.projecthero.mod.ironman.ability.era1.ModelPrimeArsenal.GUN_EVERY / 2.5) * 2.4f;
				box(pose, vc, -4.4f, 2.5f, -3.4f, 2.4f, 10f, 3.4f, l.plate(), light);
				box(pose, vc, -4.6f, 4f, -1.2f, 2.6f, 8.4f, 1.2f, l.glow(), FULL);
				box(pose, vc, -3.6f, 10f, -2.6f, 1.6f, end - 3f, 2.6f, l.dark(), light);
				box(pose, vc, -4.1f, 11f - kick, 0.4f, 2.1f, end - 2f - kick, 3.4f, l.plate(), light);
				box(pose, vc, -2.6f, end - 3f, -1.6f, 0.6f, end + 1.5f, 1.6f, l.dark(), light);
				box(pose, vc, -1.9f, end + 1.5f, -0.9f, -0.1f, end + 1.8f, 0.9f, l.glow(), FULL);
			}
			case NaniteForm.PULSE_HANDS -> {
				tube(pose, vc, 4f, 9.4f, 3f, l.dark(), light, 0);
				for (int i = 0; i < 3; i++) { // three open rings before the palm, small to large
					float r = (1.8f + i * 1.1f) * k, y = 10.6f + i * 2.2f * k;
					for (int j = 0; j < 8; j++) {
						float a = j * Mth.PI / 4 + (float) age * 0.15f * (i % 2 == 0 ? 1 : -1), x = -1f + r * Mth.cos(a), z = r * Mth.sin(a);
						box(pose, vc, x - 0.45f, y, z - 0.45f, x + 0.45f, y + 0.6f, z + 0.45f, l.glow(), FULL);
					}
				}
			}
			case NaniteForm.LIGHT_LANCE -> {
				box(pose, vc, -3.6f, 5f, -2.6f, 1.6f, 10f, 2.6f, l.plate(), light);
				for (int i = 0; i < 4; i++) { // the guard: four plates that spread like petals
					pose.pushPose();
					pose.translate(-PX, 10f * PX, 0);
					pose.mulPose(Axis.YP.rotationDegrees(90f * i));
					pose.mulPose(Axis.XP.rotationDegrees(50f * k));
					box(pose, vc, -1.4f, 0f, 1.2f, 1.4f, 6f * k, 1.9f, l.plate(), light);
					pose.popPose();
				}
				float len = 36f * k;
				for (int i = 0; i < 4; i++) {
					float h = 1.5f - i * 0.36f;
					box(pose, vc, -1f - h, 10f + len * i / 4f, -h, -1f + h, 10f + len * (i + 1) / 4f, h, l.glow(), FULL);
				}
				box(pose, vc, -1.22f, 10f, -0.22f, -0.78f, 13f + len, 0.22f, 0xFFFFFF, FULL);
			}
			case NaniteForm.BOW -> { // it stands across the fist; the string goes back with the draw
				float pull = Mth.clamp((float) age / com.projecthero.mod.ironman.ability.era1.ModelPrimeArsenal.BOW_FULL_TICKS, 0f, 1f) * 7f * k;
				box(pose, vc, -3.3f, 6f, -2.4f, 1.3f, 9.6f, 2.4f, l.dark(), light);
				box(pose, vc, -1.8f, 9.6f, -2f, -0.2f, 13.4f, 2f, l.plate(), light);
				for (int i = -1; i <= 1; i += 2) {
					float ly = 12.5f, lz = i * 2f;
					for (int j = 0; j < 5; j++) {
						float z0 = i * (2f + j * 3f * k), z1 = i * (2f + (j + 1) * 3f * k), y = 12.8f - j * j * 0.45f * k - pull * 0.08f * j;
						box(pose, vc, -1.6f, y - 1f, Math.min(z0, z1), -0.4f, y + 0.6f, Math.max(z0, z1), j == 0 ? l.plate() : l.glow(), j == 0 ? light : FULL);
						ly = y;
						lz = z1;
					}
					for (int j = 0; j < 6; j++) { // half the string
						float t = j / 6f, y = Mth.lerp(t, ly, 5.6f - pull), z = Mth.lerp(t, lz, 0f), y1 = Mth.lerp((j + 1) / 6f, ly, 5.6f - pull), z1 = Mth.lerp((j + 1) / 6f, lz, 0f);
						box(pose, vc, -1.12f, Math.min(y, y1) - 0.12f, Math.min(z, z1), -0.88f, Math.max(y, y1) + 0.12f, Math.max(z, z1), 0xFFFFFF, FULL);
					}
				}
				box(pose, vc, -1.25f, 5.6f - pull, -0.25f, -0.75f, 16f, 0.25f, 0xFFFFFF, FULL); // the arrow
				box(pose, vc, -1.6f, 16f, -0.6f, -0.4f, 17.4f, 0.6f, l.glow(), FULL);
			}
			case NaniteForm.STAR_LANCE -> { // held back over the shoulder, ready to throw
				box(pose, vc, -3.4f, 5f, -2.5f, 1.4f, 9.6f, 2.5f, l.plate(), light);
				for (int i = 0; i < 9; i++) {
					float z = (-22f + i * 5f) * k, h = i == 8 ? 0.6f : i == 7 ? 1.3f : i == 6 ? 2f : 0.8f;
					box(pose, vc, -1f - h, 11f - h, z, -1f + h, 11f + h, z + 5f * k, l.glow(), FULL);
					box(pose, vc, -1f - h * 0.45f, 11f - h * 0.45f, z - 0.1f, -1f + h * 0.45f, 11f + h * 0.45f, z + 5.1f * k, 0xFFFFFF, FULL);
				}
			}
			case NaniteForm.DISH -> { // eight plates round the fist that open like a flower, and a pin of light in the middle
				tube(pose, vc, 4f, 9.6f, 2.8f, l.plate(), light, 0);
				for (int i = 0; i < 8; i++) {
					pose.pushPose();
					pose.translate(-PX, 9.6f * PX, 0);
					pose.mulPose(Axis.YP.rotationDegrees(45f * i));
					pose.mulPose(Axis.XP.rotationDegrees(12f + 56f * k));
					box(pose, vc, -1.9f, 0f, 1.6f, 1.9f, 5.2f, 2.2f, i % 2 == 0 ? l.plate() : l.dark(), light);
					box(pose, vc, -2.5f, 5.2f, 1.6f, 2.5f, 9f, 2.2f, i % 2 == 0 ? l.plate() : l.dark(), light);
					box(pose, vc, -2.6f, 8.8f, 1.5f, 2.6f, 9.4f, 2.3f, l.glow(), FULL);
					pose.popPose();
				}
				box(pose, vc, -1.5f, 10f, -0.5f, -0.5f, 10f + 5f * k, 0.5f, l.dark(), light);
				box(pose, vc, -2f, 10f + 5f * k, -1f, 0f, 12f + 5f * k, 1f, l.glow(), FULL);
			}
			case NaniteForm.TRI_BEAM -> {
				float beat = 0.3f * Mth.sin((float) age * 1.4f);
				tube(pose, vc, 5f, 9.8f, 2.9f, l.plate(), light, 0);
				tube(pose, vc, 9.8f, 10.8f, 3.4f * k, l.dark(), light, 0);
				tube(pose, vc, 10.8f, 11.2f, (2.4f + beat) * k, l.glow(), FULL, 0);
			}
			default -> {
			}
		}
	}

	/** Body space: neck y 0, waist y 12, front z -2. */
	static void back(PoseStack pose, MultiBufferSource buffers, int light, int kind, Look l, float k, double age) {
		if (kind != NaniteForm.RACKS && kind != NaniteForm.REACTORS && kind != NaniteForm.JAWS) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		if (kind == NaniteForm.JAWS) { // the chest stands open like a flower of plates, and something lives in there
			box(pose, vc, -3.4f * k, 4.4f - 3.6f * k, -2.7f, 3.4f * k, 4.4f + 4f * k, -2.2f, l.dark(), light);
			box(pose, vc, -2.4f * k, 4.4f - 2.5f * k, -2.95f, 2.4f * k, 4.4f + 2.8f * k, -2.6f, l.glow(), FULL);
			float beat = 1 + 0.06f * Mth.sin((float) age * 1.3f), wide = 70f * k * beat;
			for (int i = 0; i < 4; i++) { // a plate each way, hinged at the rim
				pose.pushPose();
				pose.translate(0, 4.6f * PX, -2.4f * PX);
				pose.mulPose(Axis.ZP.rotationDegrees(i * 90));
				pose.translate(0, -3.5f * k * PX, 0);
				pose.mulPose(Axis.XP.rotationDegrees(-90 + wide));
				box(pose, vc, -2.7f * k, -0.4f, 0f, 2.7f * k, 0.4f, 2.6f * k, l.plate(), light);
				box(pose, vc, -1.7f * k, -0.35f, 2.4f * k, 1.7f * k, 0.35f, 4.2f * k, l.dark(), light);
				box(pose, vc, -0.7f * k, -0.3f, 4f * k, 0.7f * k, 0.3f, 5.4f * k, l.plate(), light);
				pose.popPose();
			}
			return;
		}
		if (kind == NaniteForm.REACTORS) { // a wheel of eight reactors behind his shoulders; the one that fires jumps forward
			int now = (int) Math.floor((age - com.projecthero.mod.ironman.ability.era1.GodkillerArsenal.REACTORS_CHARGE) / com.projecthero.mod.ironman.ability.era1.GodkillerArsenal.REACTORS_EVERY);
			float r = 17f * k, lit = Mth.clamp((float) age / com.projecthero.mod.ironman.ability.era1.GodkillerArsenal.REACTORS_CHARGE, 0f, 1f);
			for (int i = 0; i < 8; i++) {
				double a = Math.PI * 2 * i / 8;
				float x = (float) (-Math.sin(a) * r), y = (float) (2.4 - Math.cos(a) * r), z = i == now ? 2.4f : 5.4f, w = 2.7f * k;
				box(pose, vc, x - w, y - w * 0.6f, z, x + w, y + w * 0.6f, z + 1.6f, l.plate(), light);
				box(pose, vc, x - w * 0.6f, y - w, z + 0.05f, x + w * 0.6f, y + w, z + 1.55f, l.plate(), light);
				float g = w * 0.62f * (0.4f + 0.6f * lit);
				box(pose, vc, x - g, y - g, z - 0.25f, x + g, y + g, z + 1.9f, i < now ? 0x5A4A20 : l.glow(), i < now ? light : FULL);
				if (i >= now) {
					box(pose, vc, x - g * 0.5f, y - g * 0.5f, z - 0.4f, x + g * 0.5f, y + g * 0.5f, z + 2.05f, 0xFFFFFF, FULL);
				}
				float mx = x * 0.55f, my = 2.4f + (y - 2.4f) * 0.55f; // its arm
				box(pose, vc, Math.min(mx, x * 0.8f) - 0.5f, Math.min(my, 2.4f + (y - 2.4f) * 0.8f) - 0.5f, 5.6f, Math.max(mx, x * 0.8f) + 0.5f, Math.max(my, 2.4f + (y - 2.4f) * 0.8f) + 0.5f, 6.6f, l.dark(), light);
			}
			box(pose, vc, -3f, -0.6f, 2.4f, 3f, 5.4f, 6.4f, l.dark(), light);
			return;
		}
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
