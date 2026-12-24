package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Possess Ride: a possessed boat is as fast on land as on water, floats on lava, and no fall breaks it. */
@Mixin(Boat.class)
public abstract class PossessedBoatMixin {
	@Shadow
	private boolean inputUp;

	@Inject(method = "getGroundFriction", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedSlides(CallbackInfoReturnable<Float> cir) {
		if (GhostRiderRide.possessed((Boat) (Object) this)) {
			cir.setReturnValue(0.9f); // (what water gives it)
		}
	}

	@Inject(method = "floatBoat", at = @At("TAIL"))
	private void projecthero$possessedFloats(CallbackInfo ci) {
		Boat self = (Boat) (Object) this;
		if (self.isInLava() && GhostRiderRide.possessed(self)) {
			Vec3 v = self.getDeltaMovement();
			self.setDeltaMovement(v.x, Mth.clamp((self.getFluidHeight(FluidTags.LAVA) - 0.15) * 0.4, -0.04, 0.3), v.z);
		}
	}

	@Inject(method = "controlBoat", at = @At("TAIL"))
	private void projecthero$possessedRuns(CallbackInfo ci) {
		Boat self = (Boat) (Object) this;
		if (this.inputUp && self.isVehicle() && GhostRiderRide.possessed(self)) {
			self.setDeltaMovement(self.getDeltaMovement().add(Vec3.directionFromRotation(0f, self.getYRot()).scale(GhostRiderConfig.POSSESS_BOAT_PUSH)));
		}
	}

	@Inject(method = "checkFallDamage", at = @At("HEAD"), cancellable = true)
	private void projecthero$possessedLands(double y, boolean onGround, BlockState state, BlockPos pos, CallbackInfo ci) {
		Boat self = (Boat) (Object) this;
		if (GhostRiderRide.shielded(self)) {
			self.resetFallDistance();
			ci.cancel();
		}
	}
}
