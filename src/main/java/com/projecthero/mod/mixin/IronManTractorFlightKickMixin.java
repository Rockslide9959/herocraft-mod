package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;

/**
 * v0.17.7 (user) Iron Man Mk IV Tractor Beam: a player held up in the beam has no time limit, so on a server with allow-flight off
 * they would be kicked for flying after vanilla's 4 s. While held (and for the short grace after the drop) the limit is lifted
 * (the {@code TornadoArmsFlightKickMixin} pattern).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class IronManTractorFlightKickMixin {
	@Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
	private void projecthero$tractorHeldNoKick(Entity entity, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof ServerPlayer p && com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorGrace(p)) {
			cir.setReturnValue(Integer.MAX_VALUE / 2);
		}
	}
}
