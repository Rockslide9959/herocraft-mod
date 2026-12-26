package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.city.big.BigCityGuard;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** v0.18.11 City v2: a big City's chunks don't start out with herds of wild cows on the lawns. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BigCityAnimalsMixin {
	@Inject(method = "spawnOriginalMobs", at = @At("HEAD"), cancellable = true)
	private void projecthero$noHerds(WorldGenRegion region, CallbackInfo ci) {
		if (BigCityGuard.covers(region.getLevel(), region.getCenter())) {
			ci.cancel();
		}
	}
}
