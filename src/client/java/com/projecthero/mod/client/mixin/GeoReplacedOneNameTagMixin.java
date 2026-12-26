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
 *
 * <p>Newer GeckoLib (4.9.6, the one players download) has no such {@code postRender} any more and draws the name once by itself. So this hook
 * must be allowed to find nothing: with the default {@code require = 1} the renderer class failed to load and the game did not start.
 */
@Mixin(GeoReplacedEntityRenderer.class)
public abstract class GeoReplacedOneNameTagMixin {
	@Inject(method = "postRender", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
	private void projecthero$oneNameTag(CallbackInfo ci) {
		ci.cancel();
	}
}
