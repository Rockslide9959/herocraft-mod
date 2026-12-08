package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.rogue.RoguePose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2: Rogue's whole body turns in Meteor Slam and Power Dive. The camera is untouched. */
@Mixin(PlayerRenderer.class)
public abstract class RogueTurnMixin {
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$rogueTurn(AbstractClientPlayer player, PoseStack pose, float ageInTicks, float yaw, float partialTick, float scale,
			CallbackInfo ci) {
		RoguePose.turn(player, pose, partialTick);
	}
}
