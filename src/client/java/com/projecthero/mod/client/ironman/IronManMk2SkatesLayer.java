package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk II Golden Avenger: the Jet Skates on the boots -- while they are out (the skates' speed modifier, synced on
 * the speed attribute, so every viewer sees them) each boot gets a thin gold sole plate with three dark wheels under it, a gold
 * blade rail down its middle between them and a small heel jet nozzle with a warm glow. Drawn in each leg's own space so it
 * follows every stride and pose; it folds out of the sole (the wheels drop and the rail slides out over
 * {@link EraOneMk2Moves#SKATES_FOLD_TICKS}) and folds back the same way when the skates go away. The wheels spin with the speed.
 */
public class IronManMk2SkatesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final float PX = 1f / 16f;
	private static final int GOLD = 0xE8B640, GOLD_DARK = 0xA07320, WHEEL = 0x2A2A30, HUB = 0xC9CFD8, RAIL = 0xF4D27A, JET = 0xFFB050;
	/** Per player: the fold 0..1 last frame and the game time it was sampled (so it folds out and back smoothly). */
	private static final Map<Integer, float[]> FOLD = new HashMap<>();

	public IronManMk2SkatesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new IronManMk2SkatesLayer(playerRenderer));
			}
		});
	}

	/** How far out the skates are for {@code player} this frame (0 = folded away). */
	static float fold(AbstractClientPlayer player, float ageInTicks) {
		boolean out = !player.isInvisible() && EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player)) && EraOneMk2Moves.skatesOn(player);
		float[] st = FOLD.computeIfAbsent(player.getId(), k -> new float[] { 0f, ageInTicks });
		float dt = Mth.clamp(ageInTicks - st[1], 0f, 5f);
		st[1] = ageInTicks;
		float step = dt / EraOneMk2Moves.SKATES_FOLD_TICKS;
		st[0] = Mth.clamp(st[0] + (out ? step : -step), 0f, 1f);
		if (st[0] <= 0f && !out && FOLD.size() > 64) {
			FOLD.remove(player.getId());
		}
		return st[0];
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		float k = fold(player, ageInTicks);
		if (k <= 0.01f) {
			return;
		}
		float e = 1f - (1f - k) * (1f - k);
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		float spin = limbSwing * 2.6f;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		drawSkate(pose, vc, light, model.rightLeg, e, spin);
		drawSkate(pose, vc, light, model.leftLeg, e, spin + 0.7f);
		VertexConsumer glow = buffers.getBuffer(RenderType.eyes(WHITE));
		drawJet(pose, glow, model.rightLeg, e, ageInTicks);
		drawJet(pose, glow, model.leftLeg, e, ageInTicks + 3f);
	}

	/** One skate in the leg's own space (the leg box: x -2..2, y 0..12 down from the hip, z -2..2; the sole at y 12). */
	private static void drawSkate(PoseStack pose, VertexConsumer vc, int light, ModelPart leg, float e, float spin) {
		if (!leg.visible) {
			return;
		}
		pose.pushPose();
		leg.translateAndRotate(pose);
		float sole = 12f;
		// the sole plate (a hair wider than the boot) and its gold trim
		box(pose, vc, -2.25f, sole - 0.1f, -2.6f, 2.25f, sole + 0.55f, 2.6f, GOLD, light);
		box(pose, vc, -2.3f, sole - 0.3f, 2.2f, 2.3f, sole + 0.2f, 2.7f, GOLD_DARK, light);
		// the wheels drop out of the sole, three in a row, the rail between them
		float drop = 1.6f * e;
		float r = 0.8f * e;
		for (int i = -1; i <= 1; i++) {
			float z = i * 1.75f;
			float wob = Mth.sin(spin + i) * 0.08f * e; // a wheel turning (the tread catching the light)
			box(pose, vc, -0.65f, sole + 0.55f + drop - 2f * r, z - r - wob, 0.65f, sole + 0.55f + drop, z + r + wob, WHEEL, light);
			box(pose, vc, -0.7f, sole + 0.55f + drop - r - 0.3f, z - 0.3f, 0.7f, sole + 0.55f + drop - r + 0.3f, z + 0.3f, HUB, light);
		}
		box(pose, vc, -0.2f, sole + 0.55f, -2.4f * e, 0.2f, sole + 0.55f + drop * 0.55f, 2.4f * e, RAIL, light);
		// the heel jet housing
		box(pose, vc, -0.9f, sole - 1.6f, 2.0f, 0.9f, sole - 0.2f, 2.0f + 0.9f * e, GOLD_DARK, light);
		pose.popPose();
	}

	/** The heel jet's glow: a small flickering fullbright square at the mouth of the nozzle. */
	private static void drawJet(PoseStack pose, VertexConsumer vc, ModelPart leg, float e, float age) {
		if (!leg.visible || e < 0.5f) {
			return;
		}
		pose.pushPose();
		leg.translateAndRotate(pose);
		float flick = 0.75f + 0.25f * Mth.sin(age * 1.7f);
		float s = 0.55f * flick;
		box(pose, vc, -s, 12f - 0.9f - s, 2.95f, s, 12f - 0.9f + s, 3.05f, JET, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	private static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
		PoseStack.Pose p = pose.last();
		float ax = x0 * PX, bx = x1 * PX, ay = y0 * PX, by = y1 * PX, az = z0 * PX, bz = z1 * PX;
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		quad(vc, p, ax, ay, az, bx, ay, az, bx, by, az, ax, by, az, r, g, b, light, 0, 0, -1, 0.85f);
		quad(vc, p, ax, ay, bz, ax, by, bz, bx, by, bz, bx, ay, bz, r, g, b, light, 0, 0, 1, 0.85f);
		quad(vc, p, ax, ay, az, ax, by, az, ax, by, bz, ax, ay, bz, r, g, b, light, -1, 0, 0, 0.95f);
		quad(vc, p, bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az, r, g, b, light, 1, 0, 0, 0.95f);
		quad(vc, p, ax, ay, az, ax, ay, bz, bx, ay, bz, bx, ay, az, r, g, b, light, 0, -1, 0, 0.6f);
		quad(vc, p, ax, by, az, bx, by, az, bx, by, bz, ax, by, bz, r, g, b, light, 0, 1, 0, 1.0f);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose p, float x1, float y1, float z1, float x2, float y2, float z2,
			float x3, float y3, float z3, float x4, float y4, float z4, int r, int g, int b, int light, float nx, float ny, float nz,
			float shade) {
		int sr = Math.round(r * shade), sg = Math.round(g * shade), sb = Math.round(b * shade);
		vc.addVertex(p, x1, y1, z1).setColor(sr, sg, sb, 255).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x2, y2, z2).setColor(sr, sg, sb, 255).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x3, y3, z3).setColor(sr, sg, sb, 255).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, x4, y4, z4).setColor(sr, sg, sb, 255).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
