package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.IronManVisorOverlay;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

/**
 * v0.17.7 (user): the Mk I / Mk II helmet frame is drawn with the camera overlays (vignette, pumpkin, portal) -- over the
 * world, under the crosshair, hotbar and the Iron Man HUD ({@link IronManVisorOverlay}).
 */
@Mixin(Gui.class)
public abstract class IronManVisorOverlayMixin {
	@Inject(method = "renderCameraOverlays", at = @At("TAIL"))
	private void projecthero$ironManVisor(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		IronManVisorOverlay.render(graphics, delta.getGameTimeDeltaPartialTick(false));
	}
}
