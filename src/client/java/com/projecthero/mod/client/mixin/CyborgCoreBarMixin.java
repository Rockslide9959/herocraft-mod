package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cyborg.CyborgHud;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 Cyborg revamp (user: "never eats; replace the hunger bar display with the Power Core"): where the food bar would be, a
 * Cyborg sees his Power Core ({@link CyborgHud#renderCoreBar}).
 */
@Mixin(Gui.class)
public abstract class CyborgCoreBarMixin {
	@Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
	private void projecthero$cyborgCoreInsteadOfFood(GuiGraphics g, Player player, int y, int x, CallbackInfo ci) {
		if (CyborgHud.renderCoreBar(g, player, y, x)) {
			ci.cancel();
		}
	}
}
