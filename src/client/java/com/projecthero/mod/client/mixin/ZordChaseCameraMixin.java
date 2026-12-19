package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.dinocharge.ZordCamera;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8: the Megazord's (and, in F5, the Zords') chase camera -- see {@link ZordCamera}. Replaces vanilla's third-person
 * position (4 blocks back from the rider's eyes, which sit inside the mech) with one hung off the mech itself.
 */
@Mixin(value = Camera.class, priority = 900)
public abstract class ZordChaseCameraMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	public abstract float getYRot();

	@Shadow
	public abstract float getXRot();

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$zordChaseCamera(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
			float partialTick, CallbackInfo ci) {
		Vec3 pos = ZordCamera.position(level, entity, detached, thirdPersonReverse, getYRot(), getXRot(), partialTick);
		if (pos != null) {
			setPosition(pos);
		}
	}
}
