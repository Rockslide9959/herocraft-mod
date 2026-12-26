package com.projecthero.mod.client.mixin;

import com.projecthero.mod.flight.PhaseFlight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.player.LocalPlayer;

/** v0.18.11 {@link PhaseFlight}: vanilla shoves a player inside blocks back toward open space every tick; not while phased. */
@Mixin(LocalPlayer.class)
public abstract class PhaseFlightShoveMixin {
	@Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
	private void projecthero$phaseFlightNoShove(double x, double z, CallbackInfo ci) {
		if (PhaseFlight.phased((LocalPlayer) (Object) this)) {
			ci.cancel();
		}
	}
}
