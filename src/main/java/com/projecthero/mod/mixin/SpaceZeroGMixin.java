package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceGravity;
import com.projecthero.mod.space.SpaceMath;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: weightless movement in {@code projecthero:space} for anything that isn't flying ({@link SpaceGravity#zeroG}
 * / {@link SpaceGravity#travel}: drift with momentum, push off nearby blocks), and on the low-gravity planets a landing that hurts
 * like its speed rather than its height ({@link SpaceMath#cappedFallDistance}).
 */
@Mixin(LivingEntity.class)
public abstract class SpaceZeroGMixin {
	@Shadow
	protected boolean jumping;

	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void projecthero$zeroG(Vec3 input, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (SpaceGravity.zeroG(self)) {
			SpaceGravity.travel(self, input, jumping);
			ci.cancel();
		}
	}

	@Inject(method = "travel", at = @At("TAIL"))
	private void projecthero$lowGravityFall(Vec3 input, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.fallDistance > 0f && SpaceDimensions.isSpaceRelated(self.level().dimension())) {
			double g = SpaceGravity.factor(self.level(), self.getX(), self.getY(), self.getZ());
			self.fallDistance = SpaceMath.cappedFallDistance(self.fallDistance, -self.getDeltaMovement().y, g);
		}
	}
}
