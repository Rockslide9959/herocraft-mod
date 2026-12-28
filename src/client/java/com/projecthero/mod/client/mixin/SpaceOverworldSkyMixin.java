package com.projecthero.mod.client.mixin;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.space.SpaceClient;
import com.projecthero.mod.space.SpaceMath;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel (SPACE_DESIGN section 1): the overworld sky darkens with height. Above Y 320 the space layers are drawn over
 * vanilla's sky at their fades ({@link SpaceMath}); above Y 6500 vanilla's sky is skipped and the space sky drawn whole, the same
 * one {@code projecthero:space} draws, so the hand-off at Y 3,000 shows no seam. Clouds stop above Y 1000 (they are far below).
 * At or below Y 320 nothing here runs.
 */
@Mixin(LevelRenderer.class)
public abstract class SpaceOverworldSkyMixin {
	private static boolean projecthero$overworldHigh(Camera camera, double minY) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.dimension() == Level.OVERWORLD && camera.getPosition().y > minY;
	}

	@Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
	private void projecthero$spaceSkyFull(Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTick, Camera camera, boolean isFoggy,
			Runnable skyFogSetup, CallbackInfo ci) {
		if (com.projecthero.mod.client.cinematic.CinematicClient.vacuum()) { // v0.18.11: a scene out in space draws its own stars
			ci.cancel();
			return;
		}
		if (projecthero$overworldHigh(camera, SpaceMath.SKY_START_Y) && SpaceMath.fullSpaceSky(camera.getPosition().y)) {
			SpaceClient.renderOverworld(frustumMatrix, projectionMatrix, partialTick, camera, true);
			ci.cancel();
		}
	}

	@Inject(method = "renderSky", at = @At("TAIL"))
	private void projecthero$spaceSkyOverlay(Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTick, Camera camera, boolean isFoggy,
			Runnable skyFogSetup, CallbackInfo ci) {
		if (projecthero$overworldHigh(camera, SpaceMath.SKY_START_Y)) {
			SpaceClient.renderOverworld(frustumMatrix, projectionMatrix, partialTick, camera, false);
		}
	}

	@Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
	private void projecthero$noCloudsUpHigh(PoseStack poseStack, Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTick, double camX,
			double camY, double camZ, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null && mc.level.dimension() == Level.OVERWORLD && camY > 1000 || com.projecthero.mod.client.cinematic.CinematicClient.vacuum()) {
			ci.cancel();
		}
	}

	/** v0.18.11: no rain or snow in a scene that is out in space. */
	@Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
	private void projecthero$noWeatherInSpace(net.minecraft.client.renderer.LightTexture lightTexture, float partialTick, double camX, double camY, double camZ,
			CallbackInfo ci) {
		if (com.projecthero.mod.client.cinematic.CinematicClient.vacuum()) {
			ci.cancel();
		}
	}
}
