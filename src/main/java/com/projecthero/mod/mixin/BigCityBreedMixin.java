package com.projecthero.mod.mixin;

import com.projecthero.mod.city.big.BigCities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 City v2: a big City has many more beds than villagers; it does not fill them all with children. */
@Mixin(Villager.class)
public abstract class BigCityBreedMixin {
	@Inject(method = "canBreed", at = @At("RETURN"), cancellable = true)
	private void projecthero$fullCity(CallbackInfoReturnable<Boolean> cir) {
		Villager self = (Villager) (Object) this;
		if (cir.getReturnValueZ() && self.level() instanceof ServerLevel level && BigCities.crowded(level, self.blockPosition())) {
			cir.setReturnValue(false);
		}
	}
}
