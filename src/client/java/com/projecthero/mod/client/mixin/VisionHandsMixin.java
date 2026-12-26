package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.vision.VisionPose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: the density moves in first person: the hand goes with the clip ({@link VisionPose#firstPerson}). */
@Mixin(ItemInHandRenderer.class)
public abstract class VisionHandsMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void projecthero$visionPush(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (hand == InteractionHand.MAIN_HAND) {
			VisionPose.firstPerson(player, partialTick, pose, player.getMainArm() == HumanoidArm.RIGHT); // the caller's pose is per hand
		}
	}
}
