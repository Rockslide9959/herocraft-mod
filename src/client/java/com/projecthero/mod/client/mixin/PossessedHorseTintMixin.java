package com.projecthero.mod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ghostrider.PossessedRideRenderer;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** v0.18.11 Possess Ride: a possessed horse is charred. */
@Mixin(LivingEntityRenderer.class)
public abstract class PossessedHorseTintMixin {
	@WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
	private void projecthero$charred(EntityModel<?> model, PoseStack pose, VertexConsumer vc, int light, int overlay, int tint, Operation<Void> original,
			@Local(argsOnly = true) LivingEntity entity) {
		original.call(model, pose, vc, light, overlay, PossessedRideRenderer.charred(entity, tint));
	}
}
