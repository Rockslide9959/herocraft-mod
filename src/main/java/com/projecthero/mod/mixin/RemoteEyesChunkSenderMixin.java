package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.drone.RemoteEyes;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.ChunkPos;

/** v0.18.11 Mind Link ({@link RemoteEyes}): the nearest to the suit first. */
@Mixin(PlayerChunkSender.class)
public abstract class RemoteEyesChunkSenderMixin {
	@WrapOperation(method = "sendNextChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
	private ChunkPos projecthero$fromTheSuit(ServerPlayer player, Operation<ChunkPos> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.chunkPosition() : original.call(player);
	}
}
