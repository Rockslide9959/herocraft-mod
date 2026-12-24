package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.world.entity.ai.goal.RunAroundLikeCrazyGoal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.11 Possess Ride: a wild horse does not buck him off (nor is it tamed by the ride). */
@Mixin(RunAroundLikeCrazyGoal.class)
public abstract class PossessedBuckMixin {
	@Shadow
	@Final
	private AbstractHorse horse;

	@Inject(method = { "canUse", "canContinueToUse" }, at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedStays(CallbackInfoReturnable<Boolean> cir) {
		if (GhostRiderRide.possessed(this.horse)) {
			cir.setReturnValue(false);
		}
	}
}
