package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.space.mars.rover.RoverVehicle;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.2: a rover's crew lean with it on a slope, so their heads stay under its glass. */
@Mixin(LivingEntityRenderer.class)
public abstract class RoverRiderPoseMixin {
	@Inject(method = "setupRotations", at = @At("HEAD"))
	private void projecthero$lean(LivingEntity e, PoseStack pose, float bob, float yaw, float pt, float scale, CallbackInfo ci) {
		if (e.getVehicle() instanceof RoverVehicle r) {
			float y = r.getViewYRot(pt);
			pose.mulPose(Axis.YP.rotationDegrees(-y));
			pose.mulPose(Axis.XP.rotationDegrees(-r.pitch(pt)));
			pose.mulPose(Axis.ZP.rotationDegrees(r.roll(pt)));
			pose.mulPose(Axis.YP.rotationDegrees(y));
		}
	}
}
