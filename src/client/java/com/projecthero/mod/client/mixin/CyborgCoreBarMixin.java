package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cyborg.CyborgHud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 Cyborg revamp (user: "never eats; replace the hunger bar display with the Power Core"): where the food bar would be, a
 * Cyborg sees nothing: he never eats, so the food bar is hidden (v0.17.7: the Power Core is only in his visor HUD).
 */
@Mixin(Gui.class)
public abstract class CyborgCoreBarMixin {
	@Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
	private void projecthero$cyborgCoreInsteadOfFood(GuiGraphics g, Player player, int y, int x, CallbackInfo ci) {
		if (CyborgHud.renderCoreBar(g, player, y, x)) {
			ci.cancel();
		}
	}

	/** v0.17.7: the crude Mother Box's dark, blurred sight -- the first HUD layer, so only the world blurs (the HUD stays sharp). */
	@Inject(method = "renderCameraOverlays", at = @At("HEAD"))
	private void projecthero$cyborgMaimedVision(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		com.projecthero.mod.client.cyborg.CyborgOriginRender.renderVision(g, delta);
	}
}
