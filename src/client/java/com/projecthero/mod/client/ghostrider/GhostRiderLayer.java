package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderChainWear;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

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
		chain(pose, buffers, player, anim, ageInTicks, partialTick);
		if (!anim.anything()) {
			return;
		}
		GhostRiderRender.render(pose, buffers, light, player, getParentModel(), anim, ageInTicks, partialTick);
		if (anim.wrap() < 1f || anim.melt() <= 0f || anim.mask() != GhostRiderRender.WHOLE) {
			// v0.16.5: the wearer's second layer goes texel by texel with the change, not all at once; v0.18.7: under the Half Spirit
			// it stays everywhere but the skull and the hands
			com.projecthero.mod.client.render.OverlayStrips.render(pose, buffers, light, player, getParentModel(), (u, v) -> !anim.shows(u, v, ageInTicks));
		}
	}

	/**
	 * v0.18.11 (user): the chain round the Spirit's torso. A human has none: {@link GhostRiderChainWear#there} forges it as he changes and burns
	 * it away as he changes back.
	 */
	private void chain(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, GhostRiderRender.Anim anim, float ageInTicks, float partial) {
		GhostRiderState s = GhostRiderMotion.state(player);
		if (s == null || player.isInvisible() || player.isSpectator() || s.pillarUntil > 0L) {
			return;
		}
		double now = player.level().getGameTime() + (double) partial;
		float there = GhostRiderChainWear.there(s, now);
		if (there <= 0f) {
			return;
		}
		// what it lies on: the leather is skin tight, his own jacket (the Half Spirit) stands off a little
		float cloth = anim.wrap() >= 1f ? 0.06f : 0.25f;
		GhostRiderWornChain.worn(pose, buffers, player, getParentModel(), GhostRiderChainWear.out(s, now), there, GhostRider.blue(player),
				ageInTicks, partial, cloth);
	}
}
