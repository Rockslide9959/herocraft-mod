package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/** v0.18.2 Trials of Ares: the arena's chunks are never written to disk. A crash in the middle of a match leaves nothing broken. */
@Mixin(ChunkMap.class)
public abstract class TrialsChunkSaveMixin {
	@Shadow
	@Final
	ServerLevel level;

	@Inject(method = "save(Lnet/minecraft/world/level/chunk/ChunkAccess;)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$trialsNotSaved(ChunkAccess chunk, CallbackInfoReturnable<Boolean> cir) {
		if (this.level.dimension() == TrialsPlan.TRIALS) {
			chunk.setUnsaved(false);
			cir.setReturnValue(false);
		}
	}
}
