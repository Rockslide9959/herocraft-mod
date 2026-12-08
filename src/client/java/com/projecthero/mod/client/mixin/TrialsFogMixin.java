package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.client.space.mars.trials.TrialsFog;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;

/** v0.18.2 Trials of Ares: the dark of the kidnapping, the arena's clear air and its sandstorm. */
@Mixin(value = FogRenderer.class, priority = 1100)
public abstract class TrialsFogMixin {
	@Shadow
	private static float fogRed;
	@Shadow
	private static float fogGreen;
	@Shadow
	private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void projecthero$trialsFogColour(Camera camera, float partialTick, ClientLevel level, int renderDistanceChunks, float darkenWorldAmount,
			CallbackInfo ci) {
		float[] rgb = {fogRed, fogGreen, fogBlue};
		if (TrialsFog.colour(level, rgb, partialTick)) {
			fogRed = rgb[0];
			fogGreen = rgb[1];
			fogBlue = rgb[2];
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
		}
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void projecthero$trialsFogDistance(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance, boolean shouldCreateFog, float partialTick,
			CallbackInfo ci) {
		TrialsFog.distance(farPlaneDistance, partialTick);
	}
}
