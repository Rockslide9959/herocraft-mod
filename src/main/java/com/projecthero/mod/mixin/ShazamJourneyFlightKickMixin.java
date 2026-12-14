package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.shazam.journey.ShazamJourney;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.7: the Shazam journey's cutscenes hold the player in place server-side. The descent holds them wherever they met the
 * illusion (mid-jump, on a ledge) until the Rock of Eternity has loaded, which can take longer than vanilla's 4 s floating limit,
 * so on a server with allow-flight off they could be kicked for flying. While a journey runs the limit is lifted
 * (the {@code BifrostFlightKickMixin} pattern).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ShazamJourneyFlightKickMixin {
	@Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
	private void projecthero$shazamJourneyNoKick(Entity entity, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof ServerPlayer p && ShazamJourney.inJourney(p)) {
			cir.setReturnValue(Integer.MAX_VALUE / 2);
		}
	}
}
