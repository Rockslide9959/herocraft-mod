package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.nano.EndoSymBuster;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;

/** v0.18.11 Mk XVIII, Hulkbuster Form: first person shows its own forearms and fists. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererEndoSymBusterMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void projecthero$endoSymBusterFists(float partial, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, CallbackInfo ci) {
		if (EndoSymBuster.on(player) && !player.isInvisible() && EndoSymBuster.firstPerson(player, partial, pose, buffers, light)) {
			ci.cancel();
		}
	}
}
