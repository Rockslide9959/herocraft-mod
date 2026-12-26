package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.SentryFlyOnClient;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11: where a player stands before their own turns go on, for the suit that is flying on to them ({@link SentryFlyOnClient}). */
@Mixin(PlayerRenderer.class)
public abstract class IronManFlyOnMixin {
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("HEAD"))
	private void projecthero$flyOnBase(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partialTick, float scale, CallbackInfo ci) {
		SentryFlyOnClient.base(player, pose);
	}
}
