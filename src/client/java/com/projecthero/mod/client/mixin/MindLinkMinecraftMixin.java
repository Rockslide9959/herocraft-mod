package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.client.ironman.IronManDroneClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** v0.18.11 Mind Link: torches, water and the like are alive round the suit he looks out of. */
@Mixin(value = Minecraft.class, priority = 1500)
public abstract class MindLinkMinecraftMixin {
	@WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getBlockX()I"))
	private int projecthero$getBlockX(LocalPlayer player, Operation<Integer> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getBlockX() : original.call(player);
	}

	@WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getBlockY()I"))
	private int projecthero$getBlockY(LocalPlayer player, Operation<Integer> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getBlockY() : original.call(player);
	}

	@WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getBlockZ()I"))
	private int projecthero$getBlockZ(LocalPlayer player, Operation<Integer> original) {
		var suit = IronManDroneClient.eyes();
		return suit != null ? suit.getBlockZ() : original.call(player);
	}
}
