package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.ironman.SneakCEraOnePose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.18.11 (user): the Mk II's Golden Spin turns the whole body, suit and all, and the Mk V's Shock Trap kneel lowers it. The limbs are
 * posed by {@link SneakCEraOnePose}; the first-person camera is untouched.
 */
@Mixin(PlayerRenderer.class)
public abstract class SneakCEraOneBodyMixin {
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
			at = @At("TAIL"))
	private void projecthero$sneakCBody(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks, float rotationYaw,
			float partialTicks, float scale, CallbackInfo ci) {
		float turn = SneakCEraOnePose.turnDegrees(player);
		if (turn != 0f) {
			poseStack.mulPose(Axis.YP.rotationDegrees(-turn)); // a growing yaw turns the other way about Y
		}
		float down = SneakCEraOnePose.kneel(player);
		if (down != 0f) {
			poseStack.translate(0f, -down, 0f);
		}
	}
}
