package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMath;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel: the fog as you climb. Above Y 320 the overworld's fog colour sinks to navy then black with the sky, and the
 * haze thins out, so the horizon never shows a blue band under a black sky. In space and on the airless moons the fog is pushed
 * right back (no air, no haze); Mars keeps a dusty haze. Below Y 320 in the overworld nothing changes.
 */
@Mixin(FogRenderer.class)
public abstract class SpaceFogMixin {
	@Shadow
	private static float fogRed;
	@Shadow
	private static float fogGreen;
	@Shadow
	private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void projecthero$spaceFogColour(Camera camera, float partialTick, ClientLevel level, int renderDistanceChunks,
			float darkenWorldAmount, CallbackInfo ci) {
		if (level.dimension() == SpaceDimensions.MARS) {
			// phase 2: a dust storm browns the haze; v0.18.2: every region has its own haze
			float[] rgb = { fogRed, fogGreen, fogBlue };
			float day = Mth.clamp(fogRed / 0.78f, 0f, 1f);
			com.projecthero.mod.client.space.MarsRegionClient.fog(rgb, Mth.clamp((day - 0.12f) / 0.88f, 0f, 1f));
			com.projecthero.mod.client.space.MarsWeatherClient.fogColour(rgb, day);
			com.projecthero.mod.client.space.mars.city.MarsCitiesClient.fog(rgb); // v0.18.2: the deep's own haze
			fogRed = rgb[0];
			fogGreen = rgb[1];
			fogBlue = rgb[2];
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
			return;
		}
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		double y = camera.getPosition().y;
		if (y <= SpaceMath.SKY_START_Y) {
			return;
		}
		float navy = SpaceMath.navyFade(y), black = SpaceMath.blackFade(y);
		float k = Mth.clamp(navy * 0.8f + black * 0.2f, 0f, 1f);
		float r = Mth.lerp(black, 0.03f, 0f), g = Mth.lerp(black, 0.06f, 0f), b = Mth.lerp(black, 0.19f, 0.004f);
		fogRed = Mth.lerp(k, fogRed, r);
		fogGreen = Mth.lerp(k, fogGreen, g);
		fogBlue = Mth.lerp(k, fogBlue, b);
		RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void projecthero$spaceFogDistance(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance, boolean shouldCreateFog,
			float partialTick, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || fogMode != FogRenderer.FogMode.FOG_TERRAIN || camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
			return;
		}
		var dim = mc.level.dimension();
		float thin;
		if (dim == Level.OVERWORLD) {
			thin = SpaceMath.fogThin(camera.getPosition().y);
		} else if (dim == SpaceDimensions.MARS) {
			// the dust: a closer haze than Earth's
			// phase 2: a dust storm closes it in to ~28 blocks
			float storm = com.projecthero.mod.client.space.MarsWeatherClient.storm();
			float far = farPlaneDistance * com.projecthero.mod.client.space.MarsRegionClient.far();
			float end = Mth.lerp(storm, far, Math.min(far, com.projecthero.mod.client.space.MarsRegionClient.stormFog()));
			float deep = com.projecthero.mod.client.space.mars.city.MarsCitiesClient.deep(); // v0.18.2: clear across a city
			RenderSystem.setShaderFogStart(Mth.lerp(deep, Mth.lerp(storm, farPlaneDistance * 0.15f, 0f), farPlaneDistance * 0.6f));
			RenderSystem.setShaderFogEnd(Mth.lerp(deep, end, farPlaneDistance));
			return;
		} else if (dim == SpaceDimensions.VILTRUM) {
			// v0.18.7: Viltrum's thick orange haze
			RenderSystem.setShaderFogStart(farPlaneDistance * 0.18f);
			RenderSystem.setShaderFogEnd(farPlaneDistance * 0.95f);
			return;
		} else if (SpaceDimensions.isSpaceRelated(dim)) {
			thin = 1f;
		} else {
			return;
		}
		if (thin <= 0f) {
			return;
		}
		RenderSystem.setShaderFogStart(Mth.lerp(thin, RenderSystem.getShaderFogStart(), farPlaneDistance * 0.9f));
		RenderSystem.setShaderFogEnd(Mth.lerp(thin, RenderSystem.getShaderFogEnd(), farPlaneDistance * 1.6f));
	}
}
