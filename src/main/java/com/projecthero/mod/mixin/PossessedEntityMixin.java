package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;

/** v0.18.11 Possess Ride: nothing hurts a possessed ride (nor one just let go), and boats and minecarts climb a block. */
@Mixin(Entity.class)
public abstract class PossessedEntityMixin {
	@Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedUnhurt(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if ((self instanceof AbstractHorse || self instanceof Boat || self instanceof AbstractMinecart) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& GhostRiderRide.shielded(self)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "maxUpStep", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedStep(CallbackInfoReturnable<Float> cir) {
		Entity self = (Entity) (Object) this;
		if ((self instanceof Boat || self instanceof AbstractMinecart) && GhostRiderRide.possessed(self)) {
			cir.setReturnValue(1.1f);
		}
	}
}
