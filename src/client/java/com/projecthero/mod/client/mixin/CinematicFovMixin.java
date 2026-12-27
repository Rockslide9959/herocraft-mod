package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;

/** v0.18.11: how wide the camera of a shared cutscene with its own camera sees; no steps in it. */
@Mixin(value = GameRenderer.class, priority = 1500)
public abstract class CinematicFovMixin {
	@Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
	private void projecthero$sceneFov(Camera camera, float partialTick, boolean useSetting, CallbackInfoReturnable<Double> cir) {
		double fov = CinematicClient.fov(partialTick);
		if (fov > 1) {
			cir.setReturnValue(fov);
		}
	}

	@Inject(method = { "bobView", "bobHurt" }, at = @At("HEAD"), cancellable = true)
	private void projecthero$sceneStill(PoseStack pose, float partialTick, CallbackInfo ci) {
		if (CinematicClient.fov(partialTick) > 1) {
			float roll = "bobHurt".equals(ci.getId()) ? CinematicClient.roll(partialTick) : 0;
			if (roll != 0) {
				pose.mulPose(com.mojang.math.Axis.ZP.rotation(roll));
			}
			ci.cancel();
		}
	}
}
