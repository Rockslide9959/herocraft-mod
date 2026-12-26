package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.shangchi.ShangFp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** v0.18.11 Shang-Chi: his own two forearms with the Ten Rings in first person ({@link ShangFp}). */
@Mixin(ItemInHandRenderer.class)
public abstract class ShangFirstPersonMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$shangArms(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
			float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player || !ShangFp.active(player)) {
			return;
		}
		if (hand == InteractionHand.MAIN_HAND) {
			ShangFp.render(pose, buffers, light, player, partialTick, swingProgress, equipProgress);
			ci.cancel();
		} else if (com.projecthero.mod.client.shangchi.ShangFp.hidesOffHand(player)) {
			ci.cancel();
		}
	}
}
