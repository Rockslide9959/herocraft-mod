package com.projecthero.mod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ghostrider.PossessedRideRenderer;

import net.minecraft.client.model.ListModel;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.world.entity.vehicle.Boat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** v0.18.11 Possess Ride: a possessed boat is charred. */
@Mixin(BoatRenderer.class)
public abstract class PossessedBoatTintMixin {
	@WrapOperation(method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ListModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void projecthero$charred(ListModel<?> model, PoseStack pose, VertexConsumer vc, int light, int overlay, Operation<Void> original,
			@Local(argsOnly = true) Boat boat) {
		int tint = PossessedRideRenderer.charred(boat, -1);
		if (tint == -1) {
			original.call(model, pose, vc, light, overlay);
		} else {
			model.renderToBuffer(pose, vc, light, overlay, tint);
		}
	}
}
