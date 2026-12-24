package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Possess Ride: a possessed horse obeys him without saddle or taming, and jumps for him. */
@Mixin(AbstractHorse.class)
public abstract class PossessedHorseMixin {
	@Inject(method = "getControllingPassenger", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedObeys(CallbackInfoReturnable<LivingEntity> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (self.getFirstPassenger() instanceof Player p && GhostRiderRide.possessed(self)) {
			cir.setReturnValue(p);
		}
	}

	@Inject(method = "canJump", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedJumps(CallbackInfoReturnable<Boolean> cir) {
		if (GhostRiderRide.possessed((AbstractHorse) (Object) this)) {
			cir.setReturnValue(true);
		}
	}

	/** Possessed in the water already: it comes up out of it, and from then on runs on top. */
	@Inject(method = "tickRidden", at = @At("TAIL"))
	private void projecthero$possessedSurfaces(Player rider, Vec3 input, CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if ((self.isInWater() || self.isInLava()) && GhostRiderRide.possessed(self)) {
			Vec3 v = self.getDeltaMovement();
			self.setDeltaMovement(v.x, Math.max(v.y, 0.25), v.z);
		}
	}
}
