package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.city.big.BigCityGuard;

import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

/** v0.18.11 City v2: no coal in the pavement -- ore, gravel and dirt pockets stay below a big City's metro. */
@Mixin(OreFeature.class)
public abstract class BigCityOreMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void projecthero$notInTheStreets(FeaturePlaceContext<OreConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
		if (BigCityGuard.blocksOre(context.level(), context.origin())) {
			cir.setReturnValue(false);
		}
	}
}
