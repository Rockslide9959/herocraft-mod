package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.symbiote.trial.TrialClient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

/** v0.18.11: no hotbar, hearts, level or effect icons in the Symbiote's mind trial. */
@Mixin(Gui.class)
public abstract class GuiSymbioteMindMixin {
	@Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
	private void projecthero$noHotbarInTheMind(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		if (TrialClient.viewTaken()) {
			ci.cancel();
		}
	}

	@Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
	private void projecthero$noLevelInTheMind(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		if (TrialClient.viewTaken()) {
			ci.cancel();
		}
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void projecthero$noEffectsInTheMind(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		if (TrialClient.viewTaken()) {
			ci.cancel();
		}
	}
}
