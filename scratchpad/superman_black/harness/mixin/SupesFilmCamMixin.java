package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.SupesFilmHarness;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped): a camera at an offset from the actors, looking at them. */
@Mixin(value = Camera.class, priority = 2000)
public abstract class SupesFilmCamMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$cam(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partialTick, CallbackInfo ci) {
		Vec3 rel = SupesFilmHarness.cam;
		if (!detached || rel == null) {
			return;
		}
		setRotation((float) Math.toDegrees(Math.atan2(rel.x, -rel.z)), (float) Math.toDegrees(Math.atan2(rel.y, Math.hypot(rel.x, rel.z))));
		setPosition(SupesFilmHarness.look(partialTick).add(rel));
	}
}
