package com.projecthero.mod.mixin;

import java.util.function.BooleanSupplier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * v0.18.11: no more hanging on "Saving world". A stopping server unloads its chunks with no time limit, and one that is still being generated
 * just then goes straight back into the queue it came from -- while the generation waits for its turn on that same server thread, which the
 * game only gives it when a pass took under a millisecond. So it could go round for ever. Seen when logging out while a called suit had land
 * made ahead of it (about one time in six); anything that generates land can do it. Here each pass has a time limit, and the waiting chunk
 * work always gets its turn after it, so the chunk is finished, saved and unloaded.
 */
@Mixin(MinecraftServer.class)
public abstract class ServerStopUnloadMixin {
	@Shadow
	public abstract Iterable<ServerLevel> getAllLevels();

	@ModifyArg(method = "stopServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V"), index = 0)
	private BooleanSupplier projecthero$unloadInTurns(BooleanSupplier always) {
		long until = System.nanoTime() + 50_000_000L;
		return () -> System.nanoTime() < until;
	}

	@Inject(method = "stopServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"))
	private void projecthero$finishChunkWork(CallbackInfo ci) {
		for (ServerLevel level : getAllLevels()) {
			long until = System.nanoTime() + 50_000_000L;
			while (System.nanoTime() < until && level.getChunkSource().pollTask()) {
				// one piece of waiting chunk work each time round
			}
		}
	}
}
