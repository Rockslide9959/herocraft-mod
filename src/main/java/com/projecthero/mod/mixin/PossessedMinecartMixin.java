package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.world.entity.vehicle.AbstractMinecart;

/** v0.18.11 Possess Ride: how fast a possessed minecart may go. */
@Mixin(AbstractMinecart.class)
public abstract class PossessedMinecartMixin {
	@Inject(method = "getMaxSpeed", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedSpeed(CallbackInfoReturnable<Double> cir) {
		AbstractMinecart self = (AbstractMinecart) (Object) this;
		if (GhostRiderRide.possessed(self)) {
			cir.setReturnValue(GhostRiderRide.onRails(self) ? GhostRiderConfig.POSSESS_CART_SPEED : GhostRiderConfig.POSSESS_CART_SPEED * 2);
		}
	}
}
