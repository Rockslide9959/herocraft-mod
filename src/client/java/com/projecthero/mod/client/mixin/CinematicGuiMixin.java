package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

/** v0.18.5: while a cutscene has the camera the whole HUD is replaced by its letterbox and titles ({@link CinematicClient#hud}). */
@Mixin(Gui.class)
public abstract class CinematicGuiMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void projecthero$cinematicHud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (CinematicClient.active()) {
			CinematicClient.hud(g, delta.getGameTimeDeltaPartialTick(false));
			ci.cancel();
		}
	}
}
