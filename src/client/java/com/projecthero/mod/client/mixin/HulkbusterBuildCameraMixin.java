package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.HulkbusterBuildClient;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Veronica build: in first person the view rises with the pilot as the pod lifts them into the Hulkbuster's torso
 * ({@link HulkbusterBuildClient#pilotLift}), so you watch your arms and legs build on from about where the suit's head will be
 * instead of from down in its hips (and the view no longer jumps up when the finished suit takes over).
 */
@Mixin(Camera.class)
public abstract class HulkbusterBuildCameraMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	public abstract Vec3 getPosition();

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$hulkbusterBuildLift(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
			float partialTick, CallbackInfo ci) {
		if (detached || !(entity instanceof Player p)) {
			return;
		}
		float lift = HulkbusterBuildClient.pilotLift(p, partialTick);
		if (lift > 0.001f) {
			// v0.17.7: the eyes rise with the bigger pilot too
			float eyes = p.getEyeHeight() * (HulkbusterBuildClient.pilotScale(p, partialTick) - 1f);
			setPosition(getPosition().add(0, lift + eyes, 0));
		}
	}
}
