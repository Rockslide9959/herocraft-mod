package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.MouseHandler;

/** v0.18.5: the mouse can't turn the player during a cutscene (the scene sets where they face). */
@Mixin(MouseHandler.class)
public abstract class CinematicMouseMixin {
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true, require = 0)
	private void projecthero$cinematicMouse(double movementTime, CallbackInfo ci) {
		if (CinematicClient.active()) {
			ci.cancel();
		}
	}
}
