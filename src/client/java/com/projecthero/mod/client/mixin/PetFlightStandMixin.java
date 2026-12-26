package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.ironman.PetFlightClient;

import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.11: seen from its own saddle, a mount in a suit hardly rears, or its neck would fill the screen at every take-off. */
@Mixin(AbstractHorse.class)
public abstract class PetFlightStandMixin {
	@Inject(method = "getStandAnim", at = @At("RETURN"), cancellable = true)
	private void projecthero$calmFromTheSaddle(float partial, CallbackInfoReturnable<Float> cir) {
		if (cir.getReturnValueF() > 0f && PetFlightClient.fromTheSaddle((AbstractHorse) (Object) this)) {
			cir.setReturnValue(cir.getReturnValueF() * 0.12f);
		}
	}
}
