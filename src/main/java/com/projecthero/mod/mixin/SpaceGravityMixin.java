package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceGravity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel: every entity's gravity is scaled by its dimension's ({@link SpaceGravity#factor}) -- players, mobs,
 * items, arrows and thrown things fall slower on the Moon (0.17), Mars (0.38) and the icy moon (0.13) and not at all in space.
 * Outside the four space dimensions this returns at the first check.
 */
@Mixin(Entity.class)
public abstract class SpaceGravityMixin {
	@Inject(method = "getGravity", at = @At("RETURN"), cancellable = true)
	private void projecthero$spaceGravity(CallbackInfoReturnable<Double> cir) {
		Entity self = (Entity) (Object) this;
		Level level = self.level();
		if (level == null || !SpaceDimensions.isSpaceRelated(level.dimension())) {
			return;
		}
		double factor = SpaceGravity.factor(level, self.getX(), self.getY(), self.getZ());
		if (factor < com.projecthero.mod.space.suit.SpaceSuit.MAGNET_GRAVITY && com.projecthero.mod.space.suit.SpaceSuit.magnetised(self)) {
			factor = com.projecthero.mod.space.suit.SpaceSuit.MAGNET_GRAVITY; // v0.18.2: the Space Suit's magnetic boots
		}
		cir.setReturnValue(cir.getReturnValue() * factor);
	}
}
