package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterPose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11 Hulkbuster V2: with a leg off, the suit leans on the one it still has. */
@Mixin(PlayerRenderer.class)
public abstract class Hulkbuster2LeanMixin {
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$leanOnOneLeg(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partial, float scale, CallbackInfo ci) {
		HulkbusterPose.lean(player, pose, partial);
	}
}
