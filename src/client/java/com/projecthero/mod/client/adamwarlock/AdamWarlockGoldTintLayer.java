package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * v0.18.2 Adam Warlock (user: "make the players skin slightly yellow/gold similar to how beast boys powers make the players skin kinda
 * green"): his own head and hair (the suit leaves them showing) drawn again translucent, his skin multiplied by gold -- the same overlay
 * trick as {@code BeastTintLayer}. The suit covers the rest of him, so only the head needs it. Registered before the suit layer.
 */
public final class AdamWarlockGoldTintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** ARGB: warm gold at about two-thirds strength (multiplied, so the skin keeps its shading and reads slightly gold). */
	private static final int TINT = 0xB4FFC81E;

	public AdamWarlockGoldTintLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!AdamWarlockSuitLayer.suitShows(player)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
		if (m.head.visible) {
			m.head.render(pose, vc, light, OverlayTexture.NO_OVERLAY, TINT);
		}
		if (m.hat.visible) {
			m.hat.render(pose, vc, light, OverlayTexture.NO_OVERLAY, TINT);
		}
	}
}
