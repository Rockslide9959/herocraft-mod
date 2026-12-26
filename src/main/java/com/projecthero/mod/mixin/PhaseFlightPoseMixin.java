package com.projecthero.mod.mixin;

import com.projecthero.mod.flight.PhaseFlight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 {@link PhaseFlight}: a phased hero stays upright (vanilla would drop him to the crawl inside a wall, or crouch him while Shift
 * sinks him). Every tick on both sides, so it also keeps track of the Shift that started the phase. */
@Mixin(Player.class)
public abstract class PhaseFlightPoseMixin {
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void projecthero$phaseFlightStands(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		PhaseFlight.track(self);
		if (PhaseFlight.phased(self)) {
			if (self.getPose() != Pose.STANDING) {
				self.setPose(Pose.STANDING);
			}
			ci.cancel();
		}
	}
}
