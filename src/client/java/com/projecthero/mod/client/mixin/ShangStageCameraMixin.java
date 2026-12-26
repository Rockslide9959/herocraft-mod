package com.projecthero.mod.client.mixin;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.shangchi.MasterStage;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the camera of the cutscenes in the Temple Master's fight, which also tilts. */
@Mixin(value = Camera.class, priority = 1500)
public abstract class ShangStageCameraMixin {
	@Shadow
	private boolean detached;
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;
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

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$stage(BlockGetter level, Entity entity, boolean isDetached, boolean reverse, float partialTick, CallbackInfo ci) {
		MasterStage.frame(partialTick);
		MasterStage.View v = MasterStage.view();
		if (v == null) {
			return;
		}
		detached = true;
		rotation.set(v.rotation());
		forwards.set(0, 0, -1).rotate(rotation);
		up.set(0, 1, 0).rotate(rotation);
		left.set(-1, 0, 0).rotate(rotation);
		yRot = (float) Math.toDegrees(Math.atan2(-forwards.x, forwards.z));
		xRot = (float) -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, forwards.y))));
		setPosition(v.eye());
	}
}
