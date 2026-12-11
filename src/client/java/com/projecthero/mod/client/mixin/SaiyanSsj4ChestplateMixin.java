package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.saiyan.SaiyanSsj4Fur;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.5 SSJ4 fur: a Super Saiyan 4's chestplate isn't drawn, so the fur shows (visual only: it still protects). */
@Mixin(HumanoidArmorLayer.class)
public abstract class SaiyanSsj4ChestplateMixin {
	@Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$ssj4NoChestplate(PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light,
			HumanoidModel<?> model, CallbackInfo ci) {
		if (slot == EquipmentSlot.CHEST && SaiyanSsj4Fur.hidesChest(entity)) {
			ci.cancel();
		}
	}
}
