package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.JointedLimbs;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.16.2: bent limbs ({@link JointedLimbs}) only ever apply inside one player's render. v0.18.8: wraps the whole render, so the
 * joints end even when another mixin cancels it at its head (a body drawn by its own renderer) or it throws; HEAD / RETURN injects
 * missed that and left the bends on for the first-person arms.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererJointMixin {
	@WrapMethod(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
	private void projecthero$joints(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
			Operation<Void> original) {
		JointedLimbs.begin();
		if (com.projecthero.mod.shangchi.ShangChi.hasRings(player)) { // v0.18.11
			com.projecthero.mod.client.shangchi.RingFit.begin(player);
		}
		try {
			original.call(player, yaw, partialTick, pose, buffers, light);
		} finally {
			JointedLimbs.end();
			com.projecthero.mod.client.shangchi.RingFit.end();
		}
	}
}
