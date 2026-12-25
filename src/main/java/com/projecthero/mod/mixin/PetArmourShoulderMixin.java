package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.entity.SentryLend;

import net.minecraft.world.entity.animal.ShoulderRidingEntity;

/** v0.18.11: a parrot with a suit on (or on its way) stays off shoulders: up there it is no entity, and the suit would have nobody. */
@Mixin(ShoulderRidingEntity.class)
public abstract class PetArmourShoulderMixin {
	@Inject(method = "canSitOnShoulder", at = @At("HEAD"), cancellable = true)
	private void projecthero$notInArmour(CallbackInfoReturnable<Boolean> cir) {
		if (SentryLend.onPet((ShoulderRidingEntity) (Object) this) != null) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "setEntityOnShoulder", at = @At("HEAD"), cancellable = true)
	private void projecthero$neverInArmour(net.minecraft.server.level.ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
		if (SentryLend.onPet((ShoulderRidingEntity) (Object) this) != null) {
			cir.setReturnValue(false);
		}
	}
}
