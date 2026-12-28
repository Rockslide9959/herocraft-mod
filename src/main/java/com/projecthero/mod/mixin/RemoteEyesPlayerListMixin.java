package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.drone.RemoteEyes;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** v0.18.11 Mind Link ({@link RemoteEyes}): the pilot hears what is round the suit. */
@Mixin(PlayerList.class)
public abstract class RemoteEyesPlayerListMixin {
	@WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getX()D"))
	private double projecthero$heardX(ServerPlayer player, Operation<Double> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.getX() : original.call(player);
	}

	@WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getY()D"))
	private double projecthero$heardY(ServerPlayer player, Operation<Double> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.getY() : original.call(player);
	}

	@WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getZ()D"))
	private double projecthero$heardZ(ServerPlayer player, Operation<Double> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.getZ() : original.call(player);
	}
}
