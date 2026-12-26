package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.shangchi.RingFit;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11 Shang-Chi: the armour sleeves really drawn on somebody, for the rings that go over them ({@link RingFit}). */
@Mixin(HumanoidArmorLayer.class)
public abstract class RingFitArmourMixin {
	@Inject(method = "renderModel", at = @At("HEAD"))
	private void projecthero$ringFit(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> model, int colour, ResourceLocation texture, CallbackInfo ci) {
		RingFit.note(texture, model);
	}
}
