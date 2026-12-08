package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.space.rocket.RocketCamera;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the rocket crew's view ({@link RocketCamera}). Presentation only. */
@Mixin(Camera.class)
public abstract class RocketCameraMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$rocket(BlockGetter level, Entity entity, boolean isDetached, boolean reverse, float partialTick, CallbackInfo ci) {
		double[] cam = entity instanceof Player p && entity == Minecraft.getInstance().player ? RocketCamera.camera(p, partialTick) : null;
		if (cam != null) {
			setRotation((float) cam[3], (float) cam[4]);
			setPosition(new Vec3(cam[0], cam[1], cam[2]));
		}
	}
}
