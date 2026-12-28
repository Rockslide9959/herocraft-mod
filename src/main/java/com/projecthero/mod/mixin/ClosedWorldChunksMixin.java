package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.TickRateManager;

/** v0.18.11 The Incursion: no crops, no fire, no animals and no monsters in the closed world. */
@Mixin(ServerChunkCache.class)
public abstract class ClosedWorldChunksMixin {
	@Shadow
	@Final
	ServerLevel level;

	@WrapOperation(method = "tickChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/TickRateManager;runsNormally()Z"))
	private boolean projecthero$stands(TickRateManager rate, Operation<Boolean> run) {
		return run.call(rate) && !ClosedWorld.frozen(level);
	}
}
