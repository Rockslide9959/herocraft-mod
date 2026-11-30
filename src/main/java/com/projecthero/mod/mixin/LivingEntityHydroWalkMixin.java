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
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Iron Man Mk IV Hydro: "in water: moves as if on land -- no swim drag, normal walking on the seabed (doesn't float
 * up), normal jumping off the seabed". Round 2 (user): "player cant swim or anything, player just walks underwater and jumps and
 * stuff as if theyre above ground, player jumps higher and falls down slower underwater tho". While
 * {@link EraOneMk4Moves#walksUnderwater} (the full Mk IV, in water, not flying) {@code travel} takes its LAND branch in water (ground
 * friction, walking speed) instead of the water one, with gravity x {@link EraOneMk4Moves#UNDERWATER_GRAVITY_FACTOR} and the fall
 * speed capped at {@link EraOneMk4Moves#UNDERWATER_MAX_FALL_SPEED}; holding jump makes a land jump off the seabed (x
 * {@link EraOneMk4Moves#UNDERWATER_JUMP_MULTIPLIER}) instead of swimming up -- the low gravity carries it ~2.5 blocks. Both sides:
 * the local player's physics run on the client, the gametests drive {@code travel} on the server. Swimming itself is switched off
 * in {@code PlayerHydroNoSwimMixin}; flying underwater is the client's directional flight ({@link EraOneMk4Moves#waterFlightTune}).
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

	/** Round 2: lower gravity walking underwater (the land branch reads this once per travel step). */
	@WrapOperation(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getGravity()D"))
	private double projecthero$hydroUnderwaterGravity(LivingEntity self, Operation<Double> original) {
		double g = original.call(self);
		return self instanceof Player p ? EraOneMk4Moves.underwaterGravity(p, g) : g;
	}

	/** Round 2: the slow underwater fall -- the speed down is capped. */
	@Inject(method = "travel", at = @At("TAIL"))
	private void projecthero$hydroSlowFall(Vec3 input, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self instanceof Player p && EraOneMk4Moves.walksUnderwater(p)) {
			Vec3 v = self.getDeltaMovement();
			if (v.y < -EraOneMk4Moves.UNDERWATER_MAX_FALL_SPEED) {
				self.setDeltaMovement(v.x, -EraOneMk4Moves.UNDERWATER_MAX_FALL_SPEED, v.z);
			}
		}
	}

	@Inject(method = "jumpInLiquid", at = @At("HEAD"), cancellable = true)
	private void projecthero$hydroSeabedJump(TagKey<Fluid> fluid, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (fluid == FluidTags.WATER && self instanceof Player p && EraOneMk4Moves.walksUnderwater(p)) {
			ci.cancel();
			if (self.onGround() && noJumpDelay == 0) {
				jumpFromGround();
				if (EraOneMk4Moves.UNDERWATER_JUMP_MULTIPLIER != 1.0) {
					Vec3 v = self.getDeltaMovement();
					self.setDeltaMovement(v.x, v.y * EraOneMk4Moves.UNDERWATER_JUMP_MULTIPLIER, v.z);
				}
				noJumpDelay = 10;
			}
		}
	}
}
