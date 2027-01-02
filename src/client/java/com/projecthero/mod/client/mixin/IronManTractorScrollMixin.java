package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.IronManMk4TractorClient;

import net.minecraft.client.MouseHandler;

/**
 * v0.17.7 (user): while the Mk IV Tractor Beam holds something the scroll wheel sets its distance instead of the hotbar slot. v0.18.12: with Left
 * Alt held in an Iron Man suit it changes the targeting preset.
 */
@Mixin(MouseHandler.class)
public abstract class IronManTractorScrollMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void projecthero$tractorDistance(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (window == net.minecraft.client.Minecraft.getInstance().getWindow().getWindow() 
				&& (IronManMk4TractorClient.onScroll(yOffset) || com.projecthero.mod.client.ironman.IronManTargetingClient.onScroll(yOffset))) {
			ci.cancel();
		}
	}
}
