package com.projecthero.mod.mixin;

import com.projecthero.mod.flight.PhaseFlight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** v0.18.11 {@link PhaseFlight}: the server snaps a player back when a move ends inside a block he was not already in ("moved wrongly");
 * while phased that is where he means to be. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PhaseFlightMoveCheckMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "isPlayerCollidingWithAnythingNew", at = @At("HEAD"), cancellable = true)
	private void projecthero$phaseFlightIntoBlocks(CallbackInfoReturnable<Boolean> cir) {
		if (PhaseFlight.phased(this.player)) {
			cir.setReturnValue(false);
		}
	}
}
