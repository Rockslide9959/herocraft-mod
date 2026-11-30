package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.util.Mth;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * v0.17.7 space travel: the planets keep their own day length ({@link SpaceDimensions#dayFactor}: the Moon 4 overworld days, the
 * icy moon 2, Mars 1). Every dimension shares the overworld's clock, so the sun angle is worked out from a slowed copy of it --
 * the sky, the light level and mob burning all follow, on both sides.
 */
@Mixin(DimensionType.class)
public abstract class SpaceDayLengthMixin {
	@Inject(method = "timeOfDay", at = @At("HEAD"), cancellable = true)
	private void projecthero$planetDay(long dayTime, CallbackInfoReturnable<Float> cir) {
		DimensionType self = (DimensionType) (Object) this;
		double f = SpaceDimensions.dayFactor(self.effectsLocation());
		if (f == 1.0 || self.hasFixedTime()) {
			return;
		}
		double d = Mth.frac(dayTime / (24000.0 * f) - 0.25);
		double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
		cir.setReturnValue((float) (d * 2.0 + e) / 3.0f);
	}
}
