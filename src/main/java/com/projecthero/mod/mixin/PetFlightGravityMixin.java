package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.entity.PetFlight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.11: nothing pulls at a mount flying in a suit; the server's own check on floating vehicles asks this too, so its rider isn't kicked. */
@Mixin(Entity.class)
public abstract class PetFlightGravityMixin {
	@Inject(method = "isNoGravity", at = @At("HEAD"), cancellable = true)
	private void projecthero$petFloats(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof AbstractHorse horse && PetFlight.airborne(horse)) {
			cir.setReturnValue(true);
		}
	}
}
