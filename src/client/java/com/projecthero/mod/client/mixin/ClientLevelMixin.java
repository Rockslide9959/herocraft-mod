package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.gui.RaidSkyTint;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The upper-sky half of the dark-purple raid sky: after vanilla has computed the sky-dome colour for
 * the frame, blend it toward violet by {@link RaidSkyTint#strength()}. Paired with
 * {@code FogRendererMixin}, which handles the horizon and ambient wash.
 */
@Mixin(ClientLevel.class)
public class ClientLevelMixin {
	@Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
	private void projecthero$raidSky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
		// v0.17.5: the Void nearby swallows the sky (VoidTakeoverClient)
		float v = com.projecthero.mod.client.sentry.VoidTakeoverClient.skyStrength();
		if (v > 0.0f) {
			cir.setReturnValue(cir.getReturnValue().lerp(new Vec3(0.02, 0.01, 0.04), Math.min(0.95f, v)));
		}
		// v0.18.5: a cutscene's sky
		float[] scene = com.projecthero.mod.client.cinematic.CinematicClient.sky();
		if (scene != null) {
			cir.setReturnValue(cir.getReturnValue().lerp(new Vec3(scene[0], scene[1], scene[2]), scene[3]));
		}
		float s = RaidSkyTint.strength();
		if (s <= 0.0f) {
			return;
		}
		// v0.13.18: the raid's own colour (violet for the Zombie Raid, reds for Apokolips), the dome a touch brighter
		Vec3 tint = new Vec3(Math.min(1.0, RaidSkyTint.red() * 1.2), Math.min(1.0, RaidSkyTint.green() * 1.2),
				Math.min(1.0, RaidSkyTint.blue() * 1.2));
		cir.setReturnValue(cir.getReturnValue().lerp(tint, Math.min(1.0f, s)));
	}

	/** v0.18.11: a cutscene that darkens the day darkens the ground too. */
	@Inject(method = "getSkyDarken", at = @At("RETURN"), cancellable = true)
	private void projecthero$sceneDark(float partialTick, CallbackInfoReturnable<Float> cir) {
		float d = com.projecthero.mod.client.cinematic.CinematicClient.dim(partialTick);
		if (d > 0) {
			cir.setReturnValue(Math.max(0.2f, cir.getReturnValueF() * (1 - d)));
		}
	}

	/** v0.18.5: a cutscene's clouds take the sky's light (gold, red, storm grey). */
	@Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
	private void projecthero$sceneClouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
		float[] scene = com.projecthero.mod.client.cinematic.CinematicClient.sky();
		if (scene != null) {
			Vec3 lit = new Vec3(Math.min(1.0, scene[0] * 1.3 + 0.1), Math.min(1.0, scene[1] * 1.3 + 0.1), Math.min(1.0, scene[2] * 1.3 + 0.1));
			cir.setReturnValue(cir.getReturnValue().lerp(lit, scene[3] * 0.85));
		}
	}
}
