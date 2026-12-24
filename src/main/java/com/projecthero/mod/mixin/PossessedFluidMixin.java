package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.material.FluidState;

/** v0.18.11 Possess Ride: a possessed horse runs over water and lava. */
@Mixin(LivingEntity.class)
public abstract class PossessedFluidMixin {
	@Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedSkims(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof AbstractHorse h && !fluid.isEmpty() && GhostRiderRide.possessed(h)) {
			cir.setReturnValue(true);
		}
	}
}
