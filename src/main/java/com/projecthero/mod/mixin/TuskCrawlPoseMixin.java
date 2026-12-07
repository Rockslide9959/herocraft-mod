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

	/**
	 * (user: "make it so that tusk players cant jump, they need to use the leap ability to jump") until Act 4 ("this act should be able to
	 * jump"). Swimming up, ladders, the
	 * horse's jump and creative flight don't come through here.
	 */
	@Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskNoJump(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Tusk.crippled(self) && (!Tusk.walks(self) || Tusk.rooted(self))) {
			ci.cancel();
		}
	}

	/** Wormhole Travel: inside the hole, and coming out of it (perhaps under a ceiling), he hangs where he is. */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskInTheHole(net.minecraft.world.phys.Vec3 input, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Tusk.travelAge(self, 0f) >= com.projecthero.mod.stand.TuskTravel.IN) {
			self.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			ci.cancel();
		}
	}
}
