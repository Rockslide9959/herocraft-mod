package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.ghostrider.GhostRiderVictims;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: whoever Ghost Rider holds by the throat or drags down in chains ({@link GhostRiderVictims}). Drawing only. */
@Mixin(LivingEntityRenderer.class)
public abstract class GhostRiderVictimMixin<T extends LivingEntity, M extends EntityModel<T>> {
	@Shadow
	protected M model;

	// (the caller pops the stack straight after, so a shift here ends with this entity)
	@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"))
	private void projecthero$judgedPlace(T entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!GhostRiderVictims.any()) {
			return;
		}
		Vec3 grip = GhostRiderVictims.gripOffset(entity, partial);
		if (grip != null) {
			pose.translate(grip.x, grip.y, grip.z);
		}
		float sunk = GhostRiderVictims.sunk(entity, partial);
		if (sunk != 0f) {
			pose.translate(0f, -sunk, 0f);
		}
	}

	@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
	private void projecthero$judgedPose(T entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (GhostRiderVictims.any()) {
			GhostRiderVictims.pose(entity, this.model, partial);
		}
	}
}
