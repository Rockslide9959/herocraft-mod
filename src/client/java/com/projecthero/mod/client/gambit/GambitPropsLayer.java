package com.projecthero.mod.client.gambit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.data.GambitState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;

/** v0.18.2 what Gambit has in his hands: the bo staff, the card or fan about to fly, the deck, the glow on a charged item, the Royal Flush. */
public class GambitPropsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final int[] ROYAL = { 9, 10, 11, 12, 0 };
	/** The cards of a held fan; the same five every time. */
	private static final int[] FAN = { 39 + 6, 12, 26 + 8, 13 + 10, 39 + 11 };

	public GambitPropsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
			float age, float netHeadYaw, float headPitch) {
		if (p.isInvisible() || !Gambit.hasPower(p)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		inHand(pose, buffers, light, p, m.rightArm, true, partial);
		inHand(pose, buffers, light, p, m.leftArm, false, partial);
		GambitState s = Gambit.peek(p);
		if (s.move == GambitState.ROYAL && !GambitPose.holding(s)) {
			pose.pushPose();
			m.body.translateAndRotate(pose);
			pose.mulPose(Axis.YP.rotation(-m.body.yRot * 0.7f));
			pose.translate(0f, 0.1f, 0f);
			pose.scale(1f, -1f, -1f); // y up, the faces toward him... and the backs toward his target
			royal(pose, buffers, GambitPose.age(p, s, partial), 0.85f, 0.75f);
			pose.popPose();
		}
	}

	/** Called with {@code arm} posed but not yet applied (third person and the first-person hand alike). */
	static void inHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right, float partial) {
		GambitState s = Gambit.peek(p);
		if (s == null || !s.hasPower || !arm.visible) {
			return;
		}
		float t = GambitPose.age(p, s, partial);
		pose.pushPose();
		arm.translateAndRotate(pose);
		pose.translate((right ? -1f : 1f) / 16f, 10f / 16f, 0f); // the palm
		if (right) {
			float out = GambitPose.staffOut(p, partial);
			if (out > 0.02f) {
				float charge = s.move == GambitState.STAFF_3 && t < 12f ? Mth.clamp(t / 4f, 0f, 1f) * Mth.clamp((12f - t) / 4f, 0f, 1f) : 0.15f;
				GambitDraw.staff(pose, buffers, light, out, charge);
			} else if (GambitPose.holding(s)) {
				fan(pose, buffers, Mth.clamp((p.level().getGameTime() - s.holdStart + partial) / GambitConfig.FAN_HOLD, 0f, 1f));
			} else if (s.move == GambitState.FAN && t < GambitConfig.CARD_RELEASE) {
				fan(pose, buffers, 1f);
			} else if (s.move == GambitState.THROW && t < GambitConfig.CARD_RELEASE) {
				fan(pose, buffers, 0f);
			} else if (s.move == GambitState.ROYAL) {
				for (int i = 0; i < 5; i++) { // the one he is about to throw
					float to = GambitConfig.ROYAL_THROW[i] - t;
					if (to > 0f && to <= 3f) {
						finger(pose);
						GambitDraw.card(pose, buffers, ROYAL[i], i == 4 ? 1.5f : 1.2f, 1f, i == 4);
					}
				}
			} else if (s.move == GambitState.PIERCE && t < GambitConfig.PIERCE_RELEASE) { // v0.18.7: one heavier card, glowing hotter
				finger(pose);
				GambitDraw.card(pose, buffers, 38, 1.3f, 0.5f + 0.5f * Mth.clamp(t / 4f, 0f, 1f), false);
				pose.translate(0f, 0.12f, 0f);
				cross(pose, buffers, 0.18f + 0.1f * Mth.clamp(t / 4f, 0f, 1f), 0.7f);
			} else if (s.move == GambitState.VOLLEY && t < GambitConfig.CARD_RELEASE + GambitConfig.VOLLEY_GAP * (GambitConfig.VOLLEY_CARDS - 1)
					&& (t < GambitConfig.CARD_RELEASE || (t - GambitConfig.CARD_RELEASE) % GambitConfig.VOLLEY_GAP > 1f)) {
				fan(pose, buffers, 0f); // the next card of the three
			} else if (s.move == GambitState.ACE && t < GambitConfig.ACE_THROW) { // v0.18.7: the Ace of Spades, growing as it charges
				float c = Mth.clamp(t / 10f, 0f, 1f);
				finger(pose);
				GambitDraw.card(pose, buffers, 39, 1.3f + 0.6f * c, 1f, true);
				pose.translate(0f, 0.18f, 0f);
				cross(pose, buffers, 0.2f + 0.25f * c, 0.5f + 0.4f * c);
			} else if (s.move == GambitState.RING && t < GambitConfig.RING_RELEASE) {
				finger(pose); // the other half of the deck
				GambitDraw.card(pose, buffers, 12, 0.9f, 0.6f, false);
			} else if (s.move == GambitState.CHARGE_ITEM && t < GambitConfig.ITEM_RELEASE) {
				pose.translate(0f, 0.12f, -0.1f);
				cross(pose, buffers, 0.3f + 0.12f * Mth.clamp(t / 6f, 0f, 1f), 0.85f * Mth.clamp(t / 3f, 0f, 1f));
			} else if (s.move == GambitState.CHARGE_BLOCK && t < 12f) {
				cross(pose, buffers, 0.16f, Mth.clamp(t / 3f, 0f, 1f) * Mth.clamp((12f - t) / 5f, 0f, 1f));
			}
		} else if (s.move == GambitState.PICKUP && t < GambitConfig.PICKUP_RELEASE || s.move == GambitState.RING && t < GambitConfig.RING_RELEASE) {
			// the rest of the deck in the left hand, the springing cards arcing up out of it toward the right
			finger(pose);
			GambitDraw.card(pose, buffers, 51, 0.9f, 0.6f, false);
			for (int i = 0; i < 12; i++) {
				float f = (t * 0.17f + i / 12f) % 1f;
				pose.pushPose();
				pose.translate(-0.45f * f, 0.5f * Mth.sin(f * Mth.PI), 0.05f);
				pose.mulPose(Axis.ZP.rotationDegrees(70f - f * 140f));
				pose.mulPose(Axis.YP.rotationDegrees(f * 180f));
				GambitDraw.card(pose, buffers, (i * 7 + 3) % 52, 0.75f, 0.5f, false);
				pose.popPose();
			}
		}
		pose.popPose();
	}

	/** Into the card frame: between the fingers, standing up out of the fist, facing him. */
	private static void finger(PoseStack pose) {
		pose.translate(0f, 0.16f, 0f);
		pose.mulPose(Axis.XP.rotationDegrees(180f));
	}

	private static void fan(PoseStack pose, MultiBufferSource buffers, float open) {
		finger(pose);
		int n = open <= 0f ? 1 : 1 + Math.round(open * 4f);
		for (int i = 0; i < n; i++) {
			float off = i - (n - 1) / 2f;
			pose.pushPose();
			pose.translate(0f, -0.1f, 0f);
			pose.mulPose(Axis.ZP.rotationDegrees(-off * 20f * open));
			pose.translate(0f, 0.1f, -off * 0.012f);
			GambitDraw.card(pose, buffers, FAN[i], 1.0f, 0.35f + 0.65f * open, false);
			pose.popPose();
		}
	}

	private static void cross(PoseStack pose, MultiBufferSource buffers, float size, float alpha) {
		for (int i = 0; i < 3; i++) {
			pose.pushPose();
			pose.mulPose(i == 0 ? Axis.YP.rotationDegrees(0f) : i == 1 ? Axis.YP.rotationDegrees(90f) : Axis.XP.rotationDegrees(90f));
			GambitDraw.glow(pose, buffers, size, Gambit.PINK, alpha);
			pose.popPose();
		}
	}

	/** The five in an arc at {@code dist} ahead (+z here is ahead), each drawn in turn and gone when thrown. */
	static void royal(PoseStack pose, MultiBufferSource buffers, float t, float dist, float spread) {
		for (int i = 0; i < 5; i++) {
			float in = Mth.clamp((t - 3f - i * 3f) / 4f, 0f, 1f);
			if (in <= 0f || t > GambitConfig.ROYAL_THROW[i] - 3f) {
				continue;
			}
			in = 1f - (1f - in) * (1f - in);
			float off = i - 2f;
			pose.pushPose();
			pose.translate(off * spread * 0.45f * in, 0.12f - off * off * 0.035f + Mth.sin(t * 0.2f + i) * 0.015f, dist);
			pose.mulPose(Axis.ZP.rotationDegrees(-off * 9f));
			pose.mulPose(Axis.YP.rotationDegrees(180f + (1f - in) * 360f));
			GambitDraw.card(pose, buffers, ROYAL[i], (i == 4 ? 1.35f : 1.15f) * in, 0.7f + 0.25f * Mth.sin(t * 0.5f + i), i == 4);
			pose.popPose();
		}
	}
}
