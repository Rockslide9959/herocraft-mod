package com.projecthero.mod.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.symbiote.trial.SymbioteTrial;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;

/** v0.18.11: in the Symbiote's mind trial everything fades into the black, a few dozen blocks on. */
@Mixin(FogRenderer.class)
public abstract class SymbioteMindFogMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void projecthero$symbioteMindFog(Camera camera, FogRenderer.FogMode mode, float far, boolean thick, float partial, CallbackInfo ci) {
		if (camera.getEntity() != null && camera.getEntity().level().dimension() == SymbioteTrial.DIMENSION) {
			RenderSystem.setShaderFogStart(14f);
			RenderSystem.setShaderFogEnd(Math.min(far, 84f));
		}
	}
}
