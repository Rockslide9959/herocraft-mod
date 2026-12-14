package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.asta.AstaPose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** v0.18.7 rework: Asta's sword in first person follows his cuts ({@link AstaPose#renderFirstPerson}) instead of the game's swing. */
@Mixin(ItemInHandRenderer.class)
public abstract class AstaHandsMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$astaSword(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
			float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND || stack.isEmpty() || AstaPose.sword(stack) == null || player.isInvisible()) {
			return;
		}
		if (AstaPose.renderFirstPerson(player, partialTick, swingProgress, equipProgress, pose, buffers, light)) {
			ci.cancel();
		}
	}
}
