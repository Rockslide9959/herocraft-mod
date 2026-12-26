package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.SuitShade;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** v0.18.11: no name over somebody hidden behind a cloaked suit ({@link SuitShade}). */
@Mixin(EntityRenderer.class)
public abstract class SuitShadeNameMixin {
	@Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
	private void projecthero$noNameBehindCloakedSuit(Entity entity, Component name, PoseStack pose, MultiBufferSource buffers, int light, float partialTick,
			CallbackInfo ci) {
		if (SuitShade.noName()) {
			ci.cancel();
		}
	}
}
