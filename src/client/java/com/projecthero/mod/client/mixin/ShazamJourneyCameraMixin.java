package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.shazam.journey.JourneyClient;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Shazam acquisition: the journey's cutscene camera ({@link JourneyClient#camera}) -- the view leaves your eyes and
 * follows the scene's shot; your body is drawn unless the shot is first person. Presentation only, and it lets go the moment
 * no scene is playing.
 */
@Mixin(Camera.class)
public abstract class ShazamJourneyCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$shazamJourney(BlockGetter level, Entity entity, boolean isDetached, boolean reverse, float partialTick, CallbackInfo ci) {
		if (!(entity instanceof Player player) || entity != Minecraft.getInstance().player) {
			return;
		}
		double[] cam = JourneyClient.camera(player, partialTick);
		boolean pov = JourneyClient.pov();
		if (cam == null) {
			// v0.17.7: the Black Panther Ancestral Plane's cutscenes share this camera hook
			cam = com.projecthero.mod.client.blackpanther.plane.AncestralPlaneClient.camera(player, partialTick);
			pov = com.projecthero.mod.client.blackpanther.plane.AncestralPlaneClient.pov();
		}
		if (cam == null) {
			// v0.18.2: Tusk's awakening
			cam = com.projecthero.mod.client.stand.TuskAwakening.camera(player, partialTick);
			pov = cam != null && cam[5] > 0;
		}
		if (cam == null) {
			// v0.18.2: Tusk's Wormhole Travel
			cam = com.projecthero.mod.client.stand.TuskWormhole.camera(player, partialTick);
			pov = com.projecthero.mod.client.stand.TuskWormhole.pov();
		}
		if (cam == null) {
			// v0.18.2: dragged off to the Trials of Ares
			cam = com.projecthero.mod.client.space.mars.trials.TrialsScene.camera(player, partialTick);
			pov = true;
		}
		if (cam == null) {
			return;
		}
		this.detached = !pov;
		setRotation((float) cam[3], (float) cam[4]);
		setPosition(new Vec3(cam[0], cam[1], cam[2]));
	}
}
