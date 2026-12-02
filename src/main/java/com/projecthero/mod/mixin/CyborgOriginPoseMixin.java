package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.cyborg.CyborgOrigin;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 Cyborg revamp: blown apart by the crude Mother Box (no legs) he crawls -- vanilla's crawl pose and its 0.6 box -- until
 * the legs re-form in the build ({@link CyborgOrigin#maimed}). Both sides read the synced sequence state.
 */
@Mixin(Player.class)
public abstract class CyborgOriginPoseMixin {
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void projecthero$cyborgMaimedCrawl(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (!self.isSpectator() && !self.isPassenger() && CyborgOrigin.maimed(self)) {
			if (self.getPose() != Pose.SWIMMING) {
				self.setPose(Pose.SWIMMING);
			}
			ci.cancel();
		}
	}
}
