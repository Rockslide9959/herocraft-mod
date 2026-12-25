package com.projecthero.mod.client.ironman.hulkbuster2;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** v0.18.11 Hulkbuster V2: the repair, hung on the worn suit's own body, so the pod walks, turns and ducks with it. */
final class HulkbusterRepairLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	HulkbusterRepairLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial, float age,
			float headYaw, float headPitch) {
		if (!p.isInvisible() && HulkbusterSwapView.mending(p) >= 0) {
			HulkbusterSwapView.hang(p, getParentModel(), partial, pose, buffers, light);
		}
	}
}
