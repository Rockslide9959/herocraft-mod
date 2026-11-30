package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;

import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluid;

/**
 * v0.17.7 (user) Iron Man Mk IV Hydro: "in water: moves as if on land -- no swim drag, normal walking on the seabed (doesn't float
 * up), normal jumping off the seabed". While {@link EraOneMk4Moves#walksUnderwater} (the full Mk IV, in water, not sprint-swimming,
 * not flying) {@code travel} takes its LAND branch in water (land gravity, ground friction, walking speed) instead of the water
 * one, and holding jump makes a normal jump off the seabed instead of swimming up. Both sides: the local player's physics run on
 * the client, the gametests drive {@code travel} on the server. Sprint-swimming keeps vanilla's water physics (made faster by
 * {@code IronManPassives}).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHydroWalkMixin {
	@Shadow
	private int noJumpDelay;

	@Shadow
	public abstract void jumpFromGround();

	@WrapOperation(method = "travel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isAffectedByFluids()Z", ordinal = 0))
	private boolean projecthero$hydroWalksOnTheSeabed(LivingEntity self, Operation<Boolean> original) {
		if (self instanceof Player p && EraOneMk4Moves.walksUnderwater(p)) {
			return false; // the land branch
		}
		return original.call(self);
	}

	@Inject(method = "jumpInLiquid", at = @At("HEAD"), cancellable = true)
	private void projecthero$hydroSeabedJump(TagKey<Fluid> fluid, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (fluid == FluidTags.WATER && self instanceof Player p && EraOneMk4Moves.walksUnderwater(p)) {
			ci.cancel();
			if (self.onGround() && noJumpDelay == 0) {
				jumpFromGround();
				noJumpDelay = 10;
			}
		}
	}
}
