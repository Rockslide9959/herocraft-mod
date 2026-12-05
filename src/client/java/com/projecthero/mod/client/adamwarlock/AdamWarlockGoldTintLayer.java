package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2 Adam Warlock (user: "make the players skin slightly yellow/gold similar to how beast boys powers make the players skin kinda
 * green", then "make it stronger"): his own head and hair (the suit leaves them showing) drawn again twice. First translucent with his
 * skin multiplied by gold (the {@code BeastTintLayer} trick, which keeps the skin's shading but can only warm it), then a plain gold glaze
 * over the head itself, so a dark skin turns gold too. The hat layer only gets the multiply (a glaze would fill its empty pixels).
 * The suit covers the rest of him. Registered before the suit layer.
 */
public final class AdamWarlockGoldTintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** ARGB: the skin multiplied by warm gold, strong. */
	private static final int TINT = 0xD8FFC81E;
	/** ARGB: the gold glaze laid over the head, about 40%. */
	private static final int GLAZE = 0x66FFC23A;
	/** Plain white, tinted to {@link #GLAZE}. */
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/adam_warlock/gold_glaze.png");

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
		if (m.head.visible) {
			m.head.render(pose, buffers.getBuffer(RenderType.entityTranslucent(WHITE)), light, OverlayTexture.NO_OVERLAY, GLAZE);
		}
	}
}
