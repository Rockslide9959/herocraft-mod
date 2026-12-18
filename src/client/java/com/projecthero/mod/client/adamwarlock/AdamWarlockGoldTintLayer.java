package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Adam Warlock (user: "make the players skin slightly yellow/gold similar to how beast boys powers make the players skin kinda
 * green"): his skin drawn again, translucent, multiplied by gold (the {@code BeastTintLayer} trick, which keeps the skin's shading but
 * can only warm it), then a thin plain-gold glaze over the inner parts so a dark skin turns gold too. The outer layers (hat, jacket,
 * sleeves, trousers) only get the multiply (a glaze would fill their empty pixels).
 * <p>v0.18.7 (user: "make the gold tint apply to his entire body including the players outer layer of their skin and also make the gold
 * tint a bit less bright or bold"): every part that shows, not only the head, and softer ({@link #strength} 0.5 of the old look, so the
 * skin's own colours still read). It sits under the suit pieces (they're drawn a little bigger) and on bare skin where none is worn.
 * Someone wearing only the Soul Gem Circlet, without the power, still gets only the gold head. Registered before the suit layer.
 */
public final class AdamWarlockGoldTintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** The warm gold the skin is multiplied by at full strength. */
	private static final int GOLD_R = 255, GOLD_G = 200, GOLD_B = 30;
	/** How much of the multiply shows (the old look: 0xD8). */
	private static final int TINT_ALPHA = 0xD8;
	/** The plain glaze's alpha at full strength (the old look: about 40%). */
	private static final float GLAZE_ALPHA = 0.40f;
	private static final int GLAZE_RGB = 0xFFC23A;
	/** Plain white, tinted to the glaze. */
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/adam_warlock/gold_glaze.png");
	/** 0 = no tint, 1 = the v0.18.2 look. v0.18.7: 0.5 (the middle of the three compared in the stills). Only the film harness changes it. */
	public static float strength = 0.5f;

	public AdamWarlockGoldTintLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** The multiply colour (ARGB) at {@link #strength}. */
	static int tint() {
		float s = strength;
		int r = Math.round(255 + (GOLD_R - 255) * s), g = Math.round(255 + (GOLD_G - 255) * s), b = Math.round(255 + (GOLD_B - 255) * s);
		return (TINT_ALPHA << 24) | (r << 16) | (g << 8) | b;
	}

	/** The glaze colour (ARGB) at {@link #strength}. */
	static int glaze() {
		return (Math.round(255 * GLAZE_ALPHA * strength) << 24) | GLAZE_RGB;
	}

	/** v0.18.7: the whole body is tinted only while he holds the power. */
	public static boolean wholeBody(Player player) {
		return !player.isInvisible() && AdamWarlock.hasPower(player);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!AdamWarlockSuitLayer.suitShows(player)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		ModelPart[] inner, outer;
		if (wholeBody(player)) {
			inner = new ModelPart[] { m.head, m.body, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg };
			outer = new ModelPart[] { m.hat, m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants };
		} else {
			inner = new ModelPart[] { m.head };
			outer = new ModelPart[] { m.hat };
		}
		paint(pose, buffers, light, player.getSkin().texture(), inner, outer);
	}

	/** Multiplies every visible part by gold, then glazes the inner ones. */
	static void paint(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation skin, ModelPart[] inner, ModelPart[] outer) {
		int tint = tint(), glaze = glaze();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(skin));
		for (ModelPart p : inner) {
			if (p.visible) {
				p.render(pose, vc, light, OverlayTexture.NO_OVERLAY, tint);
			}
		}
		for (ModelPart p : outer) {
			if (p.visible) {
				p.render(pose, vc, light, OverlayTexture.NO_OVERLAY, tint);
			}
		}
		VertexConsumer gl = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
		for (ModelPart p : inner) {
			if (p.visible) {
				p.render(pose, gl, light, OverlayTexture.NO_OVERLAY, glaze);
			}
		}
	}

	/** First person (from {@code AdamWarlockFirstPersonArmMixin}): his own arm and sleeve, tinted like the body. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve) {
		if (!wholeBody(player)) {
			return;
		}
		paint(pose, buffers, light, player.getSkin().texture(), new ModelPart[] { arm }, new ModelPart[] { sleeve });
	}
}
