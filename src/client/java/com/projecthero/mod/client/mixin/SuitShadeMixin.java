package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.SuitShade;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;

/** v0.18.11 (user): whoever stands behind a cloaked, standing Mk XII is drawn later, without what the suit covers ({@link SuitShade}). */
@Mixin(LevelRenderer.class)
public abstract class SuitShadeMixin {
	@Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdBehindCloakedSuit(Entity entity, double camX, double camY, double camZ, float partialTick, PoseStack pose,
			MultiBufferSource buffers, CallbackInfo ci) {
		if (SuitShade.hold(entity, buffers)) {
			ci.cancel();
		}
	}
}
