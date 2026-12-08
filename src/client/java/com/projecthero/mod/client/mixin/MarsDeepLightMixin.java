package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.space.mars.city.MarsCitiesClient;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.dimension.DimensionType;

/** v0.18.2: down in the deep of Mars the dark is never quite dark, so a Martian city can be seen from end to end. */
@Mixin(LightTexture.class)
public abstract class MarsDeepLightMixin {
	@Inject(method = "getBrightness", at = @At("RETURN"), cancellable = true)
	private static void projecthero$marsDeep(DimensionType type, int light, CallbackInfoReturnable<Float> cir) {
		float now = cir.getReturnValueF(), lit = MarsCitiesClient.brightness(now);
		if (lit != now) {
			cir.setReturnValue(lit);
		}
	}
}
