package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ShangFilmHarness;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped): the v0.18.7 Superman film camera (an offset from the player, or a fixed world spot). */
@Mixin(value = Camera.class, priority = 2000)
public abstract class ShangFilmCamMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$grCam(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partialTick, CallbackInfo ci) {
		ShangFilmHarness.frame(partialTick);
		Vec3 pos = ShangFilmHarness.camPos, look = ShangFilmHarness.camLook;
		if (pos == null || look == null) {
			Vec3 rel = ShangFilmHarness.camRel;
			if (!detached || rel == null) {
				return;
			}
			look = entity.getPosition(partialTick).add(0, ShangFilmHarness.camY, 0);
			pos = look.add(rel);
		} else if (!detached) {
			return;
		}
		Vec3 d = look.subtract(pos);
		setRotation((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		setPosition(pos);
	}
}
