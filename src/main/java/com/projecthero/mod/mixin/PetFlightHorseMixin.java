package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.entity.PetClimbs;
import com.projecthero.mod.ironman.entity.PetFlight;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.11: a mount flying in an Iron Man suit ({@link PetFlight}). */
@Mixin(AbstractHorse.class)
public abstract class PetFlightHorseMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$petFlightTick(CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (!self.level().isClientSide()) {
			PetFlight.tick(self);
		}
	}

	@Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
	private void projecthero$petFlightLands(float distance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (PetFlight.softLanding((AbstractHorse) (Object) this, distance, multiplier, source)) {
			cir.setReturnValue(false);
		}
	}

	/** In the air jump climbs: no jump to charge; nor while a suit climbs off it. */
	@Inject(method = "canJump", at = @At("HEAD"), cancellable = true)
	private void projecthero$petFlightClimbs(CallbackInfoReturnable<Boolean> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (PetFlight.airborne(self) || PetClimbs.holds(self)) {
			cir.setReturnValue(false);
		}
	}
}
