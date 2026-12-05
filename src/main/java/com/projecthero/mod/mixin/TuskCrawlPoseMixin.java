package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Tusk (user: "hes also basically 1 block tall since hes crawling"): a Tusk user on foot is held in the crawl pose (the
 * vanilla 0.6-block swim/crawl box). Both sides read the synced {@code TUSK_CRIPPLED}, so the server's box and every client's model
 * agree. On a horse, flying, gliding, swimming or asleep the normal pose rules apply.
 */
@Mixin(Player.class)
public abstract class TuskCrawlPoseMixin {
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskCrawl(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Tusk.crawls(self)) {
			if (self.getPose() != Pose.SWIMMING) {
				self.setPose(Pose.SWIMMING);
			}
			ci.cancel();
		}
	}

	/** (user: "he can still jump 1 block gaps"): a crawler's jump carries him forward too. */
	@Inject(method = "jumpFromGround", at = @At("TAIL"))
	private void projecthero$tuskHop(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Tusk.crawls(self)) {
			float yaw = self.getYRot() * ((float) Math.PI / 180f);
			double push = self.isSprinting() ? Tusk.HOP_PUSH_RUN : Tusk.HOP_PUSH;
			self.setDeltaMovement(self.getDeltaMovement().add(-Math.sin(yaw) * push, 0, Math.cos(yaw) * push));
		}
	}
}
