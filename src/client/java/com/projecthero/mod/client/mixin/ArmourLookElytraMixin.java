package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.cosmetic.ArmourLookClient;

import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.8 (user): a worn elytra takes the chest slot, so it follows the Armour page's Chestplate setting (see {@link ArmourLookLayerMixin}). */
@Mixin(ElytraLayer.class)
public abstract class ArmourLookElytraMixin {
	@Unique
	private float projecthero$alpha = 1f;

	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$armourLookElytra(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		projecthero$alpha = ArmourLookClient.covers(entity.getItemBySlot(EquipmentSlot.CHEST)) ? ArmourLookClient.alpha(entity, EquipmentSlot.CHEST) : 1f;
		if (projecthero$alpha <= 0.004f) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;armorCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
	private RenderType projecthero$armourLookElytraType(ResourceLocation texture, Operation<RenderType> original) {
		return projecthero$alpha < 1f ? RenderType.entityTranslucent(texture) : original.call(texture);
	}

	@WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;getArmorFoilBuffer(Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;Z)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
	private VertexConsumer projecthero$armourLookElytraFoil(MultiBufferSource buffers, RenderType type, boolean foil, Operation<VertexConsumer> original) {
		return original.call(buffers, type, foil && projecthero$alpha >= ArmourLookClient.GLINT_MIN);
	}

	@WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ElytraModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void projecthero$armourLookElytraColour(ElytraModel<?> model, PoseStack pose, VertexConsumer buffer, int light, int overlay,
			Operation<Void> original) {
		if (projecthero$alpha < 1f) {
			model.renderToBuffer(pose, buffer, light, overlay, ArmourLookClient.fade(-1, projecthero$alpha));
		} else {
			original.call(model, pose, buffer, light, overlay);
		}
	}
}
