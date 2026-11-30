package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;

import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 round 2 (user) Iron Man Mk IV Hydro: "player cant swim or anything" -- the full Mk IV never enters the swimming state
 * (no swim pose, no sprint-swim, no swim-up with the look), on either side. Underwater it walks the seabed
 * ({@code LivingEntityHydroWalkMixin}) and flies instead of swimming.
 */
@Mixin(Player.class)
public abstract class PlayerHydroNoSwimMixin {
	@Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
	private void projecthero$hydroNeverSwims(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (EraOneMk4Moves.noSwimming(self)) {
			self.setSwimming(false);
			ci.cancel();
		}
	}
}
