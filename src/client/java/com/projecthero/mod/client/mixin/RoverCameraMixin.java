package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.projecthero.mod.client.space.mars.rover.RoverClient;

import net.minecraft.client.Camera;

/** v0.18.2: in a rover the third-person camera sits far enough back to see it. */
@Mixin(Camera.class)
public abstract class RoverCameraMixin {
	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"), index = 0)
	private float projecthero$roverDistance(float distance) {
		return RoverClient.cameraDistance(distance);
	}
}
