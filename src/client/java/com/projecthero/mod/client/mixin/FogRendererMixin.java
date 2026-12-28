package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.gui.RaidSkyTint;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dark-purple raid sky: once the base fog colour has been worked out for the frame, blend it
 * toward a deep violet by how far the local player is into a Zombie Raid area
 * ({@link RaidSkyTint#strength()}). This tints the horizon, the void gradient and the general
 * ambient wash, which is what reads as "the sky has gone purple" -- the same idea a vanilla Pillager
 * raid uses to recolour the world while it is running.
 *
 * <p>v0.9.2: the colour tint alone left the sky purple but the horizon still reading blue, because
 * a bright daytime horizon band shows through a partial blend. Two changes fix that -- the colour
 * blend is pushed much closer to full violet, and {@code setupFog} is also hooked to pull the
 * atmospheric fog distance in, so the raid area gains a genuine purple haze that swallows the blue
 * horizon rather than only recolouring the dome.
 *
 * <p>v0.9.9: there was still a blue band <em>between</em> the (purple) sky dome and the (purple)
 * horizon haze. That band is the raw GL clear colour showing through the gap where the sky-dome mesh
 * ends -- and vanilla's {@code setupColor} sets that clear colour from {@code fogRed/Green/Blue}
 * <em>before</em> this TAIL injection recolours them, so the clear stayed on the daytime blue. The
 * fix is to re-issue {@link RenderSystem#clearColor} with the tinted values at the end of the hook.
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	@Shadow
	private static float fogRed;
	@Shadow
	private static float fogGreen;
	@Shadow
	private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void projecthero$raidSky(Camera camera, float partialTick, ClientLevel level,
			int renderDistanceChunks, float darkenWorldAmount, CallbackInfo ci) {
		// v0.17.5: the Void nearby: the horizon goes black too
		float v = com.projecthero.mod.client.sentry.VoidTakeoverClient.skyStrength();
		if (v > 0.0f) {
			v = Math.min(0.95f, v);
			fogRed = Mth.lerp(v, fogRed, 0.02f);
			fogGreen = Mth.lerp(v, fogGreen, 0.01f);
			fogBlue = Mth.lerp(v, fogBlue, 0.035f);
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
		}
		// v0.18.5: a cutscene's sky (the God ritual's gold and red, the Blue awakening's storm and calm)
		float[] scene = com.projecthero.mod.client.cinematic.CinematicClient.sky();
		if (scene != null) {
			fogRed = Mth.lerp(scene[3], fogRed, scene[0]);
			fogGreen = Mth.lerp(scene[3], fogGreen, scene[1]);
			fogBlue = Mth.lerp(scene[3], fogBlue, scene[2]);
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
		}
		float s = RaidSkyTint.strength();
		if (s <= 0.0f) {
			return;
		}
		s = Math.min(1.0f, s); // at the centre of the raid, no daytime colour is left at all
		fogRed = Mth.lerp(s, fogRed, RaidSkyTint.red());
		fogGreen = Mth.lerp(s, fogGreen, RaidSkyTint.green());
		fogBlue = Mth.lerp(s, fogBlue, RaidSkyTint.blue());
		// Re-issue the GL clear colour: vanilla already set it from the pre-tint fog colour earlier in
		// setupColor, which is the blue band that was showing between the sky dome and the horizon.
		RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0f);
	}

	/**
	 * Pull the atmospheric fog in over the raid area so the (already purple-tinted) fog colour
	 * actually reads as a thick haze on the horizon. Runs after vanilla has set its own fog distance,
	 * and lerps from "no change" at the fade edge to a dense ~90-block murk at the centre.
	 */
	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void projecthero$raidFog(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance,
			boolean shouldCreateFog, float partialTick, CallbackInfo ci) {
		// v0.17.2 Galactus raid v2: no haze in a cutscene or up in the orbit -- the 160-block head on the horizon and the
		// Devourer leaning over the field have to read crisp against the sky
		if (fogMode == FogRenderer.FogMode.FOG_TERRAIN && (com.projecthero.mod.client.galactus.GalactusCinematicClient.clearFog()
				|| camera.getEntity() != null && camera.getEntity().level().dimension() == com.projecthero.mod.galactus.orbit.GalactusOrbit.DIMENSION)) {
			RenderSystem.setShaderFogStart(farPlaneDistance * 4.0f);
			RenderSystem.setShaderFogEnd(farPlaneDistance * 5.0f);
			return;
		}
		// v0.17.7 Black Panther Ancestral Plane: a warm golden haze, so the endless savanna melts into the sunset
		if (fogMode == FogRenderer.FogMode.FOG_TERRAIN && camera.getEntity() != null
				&& camera.getEntity().level().dimension() == com.projecthero.mod.blackpanther.plane.PlaneRealm.DIMENSION) {
			RenderSystem.setShaderFogStart(farPlaneDistance * 0.22f);
			RenderSystem.setShaderFogEnd(farPlaneDistance * 0.98f);
			return;
		}
		// v0.17.7 (user) Iron Man Mk IV Hydro: "perfect underwater vision (no water fog / darkness)" -- the water fog goes out to the
		// render distance itself (its full water vision brightens it too, BeastBoyWaterVisionMixin)
		if (camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER
				&& camera.getEntity() instanceof net.minecraft.world.entity.player.Player hydro
				&& com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.clearWaterVision(hydro)) {
			RenderSystem.setShaderFogStart(farPlaneDistance * 0.85f);
			RenderSystem.setShaderFogEnd(farPlaneDistance);
			return;
		}
		// v0.16.5 (user): Water Manipulation sees clearly underwater -- the murky water fog (96 blocks at best, much less
		// when you have just gone under) is pushed out to most of the render distance
		if (camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER
				&& camera.getEntity() instanceof net.minecraft.world.entity.player.Player viewer
				&& (com.projecthero.mod.hero.power.p25.WaterHandlers.owns(viewer)
						|| com.projecthero.mod.beastboy.BeastBoyForms.waterBody(viewer))) { // v0.17.5: Beast Boy's sea animals too
			float end = Math.max(96.0f, farPlaneDistance * 0.9f);
			RenderSystem.setShaderFogStart(end * 0.35f);
			RenderSystem.setShaderFogEnd(end);
			return;
		}
		// v0.17.7 (user-approved) Mk IX Lava Diving: clear vision inside lava -- the lava fog removed (pushed out to the render
		// distance, like open air; vanilla: 1 block, 5 with Fire Resistance)
		if (camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.LAVA
				&& camera.getEntity() instanceof net.minecraft.world.entity.player.Player lavaViewer
				&& com.projecthero.mod.client.ironman.IronManMk9Client.clearLava(lavaViewer)) {
			RenderSystem.setShaderFogStart(farPlaneDistance * 0.75f);
			RenderSystem.setShaderFogEnd(farPlaneDistance);
			return;
		}
		// v0.17.5: the Void nearby closes a black fog in (rework 2: to 112 blocks, so the destruction 50 below stays in sight)
		float voidSky = com.projecthero.mod.client.sentry.VoidTakeoverClient.skyStrength();
		if (fogMode == FogRenderer.FogMode.FOG_TERRAIN && voidSky > 0.0f) {
			float end = Mth.lerp(Math.min(1.0f, voidSky), farPlaneDistance, Math.min(farPlaneDistance, com.projecthero.mod.client.sentry.VoidTakeoverClient.FOG_END));
			RenderSystem.setShaderFogStart(end * 0.35f);
			RenderSystem.setShaderFogEnd(end);
			return;
		}
		// v0.16.1: the Frost Giant blizzard closes the fog in to ~48 blocks (32 with the Casket open)
		float frost = com.projecthero.mod.client.frostgiant.FrostBlizzardClient.fogEnd();
		if (frost > 0.0f) {
			RenderSystem.setShaderFogStart(frost * 0.3f);
			RenderSystem.setShaderFogEnd(frost);
			return;
		}
		// v0.16.1: Galactus' arena keeps a far, thin haze -- a 60-block colossus 70 blocks away (and the Worldship) must
		// stay in sight, so the raid sky's 90-block murk is not used there
		float galactus = com.projecthero.mod.client.galactus.GalactusSkyClient.strength();
		if (galactus > 0.0f) {
			RenderSystem.setShaderFogStart(farPlaneDistance * Mth.lerp(galactus, 0.9f, 0.45f));
			RenderSystem.setShaderFogEnd(farPlaneDistance);
			return;
		}
		// v0.18.11: the mist in Latveria's valleys; what is near stays clear
		float mist = com.projecthero.mod.client.incursion.LatveriaAir.mist(camera);
		if (mist > 0.0f && fogMode == FogRenderer.FogMode.FOG_TERRAIN && camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE) {
			RenderSystem.setShaderFogStart(Mth.lerp(mist, RenderSystem.getShaderFogStart(), Math.min(200.0f, farPlaneDistance * 0.64f)));
			return;
		}
		float s = RaidSkyTint.strength();
		if (s <= 0.0f) {
			return;
		}
		float end = Mth.lerp(s, 320.0f, 90.0f);
		RenderSystem.setShaderFogStart(end * 0.22f);
		RenderSystem.setShaderFogEnd(end);
	}
}
