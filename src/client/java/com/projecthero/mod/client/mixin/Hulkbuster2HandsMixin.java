package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;

/** v0.18.11 Hulkbuster V2: no floating hands during its suit-up -- first person shows the pilot's real arms and the pieces closing on them. */
@Mixin(ItemInHandRenderer.class)
public abstract class Hulkbuster2HandsMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void projecthero$hulkbuster2Hands(float partial, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light,
			CallbackInfo ci) {
		if (HulkbusterBuildView.active(player)) {
			ci.cancel();
		}
	}
}
