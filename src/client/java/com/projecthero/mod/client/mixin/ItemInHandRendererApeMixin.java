package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.saiyan.ape.ApeRenderer;
import com.projecthero.mod.saiyan.ape.ApeState;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;

/** v0.18.2: first person as a Great Ape shows the ape's own forearms and fists. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererApeMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void projecthero$apeArms(float partial, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light,
			CallbackInfo ci) {
		ApeState s = SaiyanApe.state(player);
		if (s != null && ApeRenderer.get() != null && ApeRenderer.shown(player, s, partial)) {
			ci.cancel();
			if (!player.isInvisible()) {
				ApeRenderer.get().renderArms(player, s, partial, pose, buffers, light);
			}
		}
	}
}
