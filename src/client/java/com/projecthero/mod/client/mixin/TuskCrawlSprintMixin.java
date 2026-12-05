package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.player.LocalPlayer;

/**
 * v0.18.2 Tusk (user: "he can run but hes still not very fast"): vanilla treats a crawler like a sneaker (the input is cut to the
 * sneak speed and sprinting is blocked). For a Tusk crawler it is not -- his speed comes from the server's attribute modifiers
 * instead (a slow crawl, a run that is still slow), so he can sprint-crawl.
 */
@Mixin(LocalPlayer.class)
public abstract class TuskCrawlSprintMixin {
	@Inject(method = "isMovingSlowly", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskNotSlow(CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (Tusk.crawls(self) && !self.isCrouching()) {
			cir.setReturnValue(false);
		}
	}
}
