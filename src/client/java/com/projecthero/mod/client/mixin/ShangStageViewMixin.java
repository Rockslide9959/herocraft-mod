package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.shangchi.MasterStage;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;

/** v0.18.11 Shang-Chi: how wide the camera of the Temple Master's cutscenes sees, and no steps or hurt wobble in it. */
@Mixin(value = GameRenderer.class, priority = 1500)
public abstract class ShangStageViewMixin {
	@Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
	private void projecthero$stageFov(Camera camera, float partialTick, boolean useSetting, CallbackInfoReturnable<Double> cir) {
		MasterStage.View v = MasterStage.view();
		if (v != null && v.fov() > 1) {
			cir.setReturnValue(v.fov());
		}
	}

	@Inject(method = { "bobView", "bobHurt" }, at = @At("HEAD"), cancellable = true)
	private void projecthero$stageStill(PoseStack pose, float partialTick, CallbackInfo ci) {
		if (MasterStage.active()) {
			ci.cancel();
		}
	}
}
