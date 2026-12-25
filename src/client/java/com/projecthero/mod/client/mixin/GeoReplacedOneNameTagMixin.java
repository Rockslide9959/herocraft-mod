package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

/**
 * v0.18.11 (user's film: two names on the Hulk): GeckoLib 4.9.2's replaced-entity renderer draws the name tag twice. {@code renderFinal}
 * draws it where it belongs; {@code postRender} has already drawn it once inside the model's own scaled pose, so it came out smaller and
 * lower, in the head. That call is all {@code postRender} does, so it goes. This is every body drawn in place of a player: the Hulk, the
 * Symbiote monster, the Hulkbuster, Wildmutt (and the mobs that use the same renderer).
 */
@Mixin(GeoReplacedEntityRenderer.class)
public abstract class GeoReplacedOneNameTagMixin {
	@Inject(method = "postRender", at = @At("HEAD"), cancellable = true)
	private void projecthero$oneNameTag(CallbackInfo ci) {
		ci.cancel();
	}
}
