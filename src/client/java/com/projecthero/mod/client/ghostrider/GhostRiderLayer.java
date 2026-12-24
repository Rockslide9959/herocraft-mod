package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** v0.16.5: Ghost Rider on every player who has the Spirit out (every viewer: the state is synced). See {@link GhostRiderRender}. */
public class GhostRiderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public GhostRiderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible()) {
			return;
		}
		GhostRiderChainRenderer.captureHand(pose, player, getParentModel()); // v0.18.11: where the chain starts this frame (any form)
		GhostRiderGun.renderHeld(pose, buffers, player, getParentModel(), partialTick);
		GhostRiderRender.Anim anim = GhostRiderRender.anim(player, partialTick);
		if (!anim.anything()) {
			return;
		}
		GhostRiderRender.render(pose, buffers, light, player, getParentModel(), anim, ageInTicks, partialTick);
		// v0.18.11: the chain across his chest (there from the burst on), until he takes it in his hand
		boolean dressed = anim.settled() ? anim.mask() == GhostRiderRender.WHOLE
				: !anim.back() && anim.age() >= (anim.mask() == GhostRiderRender.WHOLE ? com.projecthero.mod.ghostrider.GhostRiderConfig.BURST_TICK
						: anim.mask() == GhostRiderRender.UNION ? com.projecthero.mod.ghostrider.GhostRiderConfig.RISE_FLARE : Integer.MAX_VALUE);
		if (dressed && anim.wrap() >= 1f && !(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() instanceof net.minecraft.world.item.ArmorItem)
				&& !GhostRiderChainRenderer.out(player, partialTick)) {
			GhostRiderChainRenderer.worn(pose, buffers, getParentModel().body);
		}
		if (anim.wrap() < 1f || anim.melt() <= 0f || anim.mask() != GhostRiderRender.WHOLE) {
			// v0.16.5: the wearer's second layer goes texel by texel with the change, not all at once; v0.18.7: under the Half Spirit
			// it stays everywhere but the skull and the hands
			com.projecthero.mod.client.render.OverlayStrips.render(pose, buffers, light, player, getParentModel(), (u, v) -> !anim.shows(u, v, ageInTicks));
		}
	}
}
