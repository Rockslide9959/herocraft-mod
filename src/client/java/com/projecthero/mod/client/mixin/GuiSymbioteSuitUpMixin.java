package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.symbiote.suitup.SuitUpClient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

/** v0.18.12: the goo closing over the wearer's eyes in a Symbiote suit-up, under the hotbar, hearts and crosshair. */
@Mixin(Gui.class)
public abstract class GuiSymbioteSuitUpMixin {
	@Inject(method = "renderCameraOverlays", at = @At("TAIL"))
	private void projecthero$gooOverTheEyes(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		SuitUpClient.overlay(graphics);
	}
}
