package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.ironman.IronManSentryClient;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11: caught in mid-air by a Sentry Mode suit, its owner goes over with it and comes up straight ({@code SentryCatch#pitch}). */
@Mixin(PlayerRenderer.class)
public abstract class IronManCatchTumbleMixin {
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
			at = @At("TAIL"))
	private void projecthero$catchTumble(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks, float rotationYaw,
			float partialTicks, float scale, CallbackInfo ci) {
		float pitch = IronManSentryClient.catchPitch(player, partialTicks) + IronManSentryClient.stepLean(player, partialTicks);
		if (pitch != 0f) {
			poseStack.translate(0.0f, 0.95f, 0.0f);
			poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
			poseStack.translate(0.0f, -0.95f, 0.0f);
		}
	}
}
