package com.projecthero.mod.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.city.CityBuilderArms;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.11 City v2: a Repair Worker's tool is in its hand ({@link CityBuilderArms}), not in front of folded arms. */
@Mixin(CrossedArmsItemLayer.class)
public abstract class CityBuilderItemMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$inHand(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float a, float b, float c, float d,
			float e, float f, CallbackInfo ci) {
		if (CityBuilderArms.looseArms(entity)) {
			ci.cancel();
		}
	}
}
