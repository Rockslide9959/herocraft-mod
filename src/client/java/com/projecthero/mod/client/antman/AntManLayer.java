package com.projecthero.mod.client.antman;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * v0.18.11: the Ant-Man suit on every player wearing one (every viewer: the worn armour is synced), and the afterimage snapshots
 * ({@link AntManAfterimages}) taken from the very pose this frame drew.
 */
public class AntManLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public AntManLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !AntManRender.suited(player)) {
			return;
		}
		AntManRender.render(pose, buffers, light, LivingEntityRenderer.getOverlayCoords(player, 0f), player, getParentModel(), partialTick);
		AntManAfterimages.record(pose, player, getParentModel(), partialTick);
	}
}
