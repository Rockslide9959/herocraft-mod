package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.drone.RemoteEyes;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Mind Link ({@link RemoteEyes}): the creatures the pilot is sent are those round the suit, and the suit itself always. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class RemoteEyesTrackedMixin {
	@Shadow
	@Final
	Entity entity;

	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 projecthero$fromTheSuit(ServerPlayer player, Operation<Vec3> original) {
		var suit = RemoteEyes.of(player);
		return suit != null ? suit.position() : original.call(player);
	}

	/** (Its land may still be on the way.) */
	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;isChunkTracked(Lnet/minecraft/server/level/ServerPlayer;II)Z"))
	private boolean projecthero$theSuitItself(ChunkMap map, ServerPlayer player, int x, int z, Operation<Boolean> original) {
		return RemoteEyes.of(player) == entity || original.call(map, player, x, z);
	}
}
