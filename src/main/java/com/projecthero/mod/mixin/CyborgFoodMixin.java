package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.cyborg.Cyborg;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/**
 * v0.17.7 Cyborg revamp (user: "never eats"): his food bar does nothing -- no drain, no starving and no food healing (his own
 * Self-Repair heals him, out of combat). {@link Cyborg#tick} keeps it full so sprinting always works.
 */
@Mixin(FoodData.class)
public abstract class CyborgFoodMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void projecthero$cyborgNeverEats(Player player, CallbackInfo ci) {
		if (Cyborg.neverEats(player)) {
			ci.cancel();
		}
	}
}
