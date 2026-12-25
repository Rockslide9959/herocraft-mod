package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.PetFlightClient;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.11: a mount flying in a suit tilts as it climbs and turns, and its rider with it. */
@Mixin(LivingEntityRenderer.class)
public abstract class PetFlightTiltMixin {
	@Inject(method = "setupRotations", at = @At("TAIL"))
	private void projecthero$petFlightTilt(LivingEntity entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale, CallbackInfo ci) {
		PetFlightClient.tilt(entity, pose, partialTick);
	}
}
