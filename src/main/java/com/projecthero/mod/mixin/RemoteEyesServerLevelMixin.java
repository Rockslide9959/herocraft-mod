package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.drone.RemoteEyes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 Mind Link ({@link RemoteEyes}): the pilot sees sparks and explosions round the suit. */
@Mixin(ServerLevel.class)
public abstract class RemoteEyesServerLevelMixin {
	@WrapOperation(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;blockPosition()Lnet/minecraft/core/BlockPos;"))
	private BlockPos projecthero$sparks(ServerPlayer player, Operation<BlockPos> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.blockPosition() : original.call(player);
	}

	@WrapOperation(method = "explode", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;distanceToSqr(DDD)D"))
	private double projecthero$explosion(ServerPlayer player, double x, double y, double z, Operation<Double> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.distanceToSqr(x, y, z) : original.call(player, x, y, z);
	}
}
