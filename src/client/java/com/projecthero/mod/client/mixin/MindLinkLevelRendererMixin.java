package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.client.ironman.IronManDroneClient;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;

/** v0.18.11 Mind Link: the land is drawn round the suit he looks out of, not round his body. ({@code require = 0}: Sodium draws the land its own way, round the camera; after it, for a mixin into a method Sodium put there with the same priority stops the game.) */
@Mixin(value = LevelRenderer.class, priority = 1500)
public abstract class MindLinkLevelRendererMixin {
	@WrapOperation(method = "setupRender", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"))
	private double projecthero$getX(LocalPlayer player, Operation<Double> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getX() : original.call(player);
	}

	@WrapOperation(method = "setupRender", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"))
	private double projecthero$getY(LocalPlayer player, Operation<Double> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getY() : original.call(player);
	}

	@WrapOperation(method = "setupRender", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"))
	private double projecthero$getZ(LocalPlayer player, Operation<Double> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getZ() : original.call(player);
	}
}
