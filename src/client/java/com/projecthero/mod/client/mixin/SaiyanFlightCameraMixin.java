package com.projecthero.mod.client.mixin;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.saiyan.SaiyanFlightView;

import net.minecraft.client.Camera;

/**
 * v0.18.3: a Saiyan's first-person view leans a few degrees into a banking turn ({@link SaiyanFlightView#cameraRoll}: View Bobbing on,
 * never on top of the Physics Flight camera roll). Rolled into the camera's rotation the way {@code PhysicsFlightCameraMixin} does it.
 */
@Mixin(Camera.class)
public abstract class SaiyanFlightCameraMixin {
	@Shadow
	@Final
	private static Vector3f FORWARDS;

	@Shadow
	@Final
	private static Vector3f UP;

	@Shadow
	@Final
	private static Vector3f LEFT;

	@Shadow
	@Final
	private Quaternionf rotation;

	@Shadow
	@Final
	private Vector3f forwards;

	@Shadow
	@Final
	private Vector3f up;

	@Shadow
	@Final
	private Vector3f left;

	@Inject(method = "setRotation", at = @At("TAIL"))
	private void projecthero$saiyanFlightLean(float yRot, float xRot, CallbackInfo ci) {
		float roll = SaiyanFlightView.cameraRoll();
		if (roll == 0f) {
			return;
		}
		this.rotation.rotateZ(-roll * ((float) Math.PI / 180f));
		FORWARDS.rotate(this.rotation, this.forwards);
		UP.rotate(this.rotation, this.up);
		LEFT.rotate(this.rotation, this.left);
	}
}
