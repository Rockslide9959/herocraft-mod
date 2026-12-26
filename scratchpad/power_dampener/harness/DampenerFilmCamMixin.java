package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.DampenerFilmHarness;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TEMP-HARNESS (not shipped): the v0.18.11 Power Dampener film camera (third person only). */
@Mixin(Camera.class)
public abstract class DampenerFilmCamMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$dampenerFilmCam(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partial, CallbackInfo ci) {
		Vec3 pos = DampenerFilmHarness.camPos, look = DampenerFilmHarness.camLook;
		if (pos == null || look == null || !detached) {
			return;
		}
		if (DampenerFilmHarness.follow) { // both are offsets from the player
			Vec3 at = entity.getPosition(partial);
			pos = pos.add(at);
			look = look.add(at);
		}
		Vec3 d = look.subtract(pos);
		setRotation((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		setPosition(pos);
	}
}
