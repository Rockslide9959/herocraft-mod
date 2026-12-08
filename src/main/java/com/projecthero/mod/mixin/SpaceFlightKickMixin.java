package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;

/**
 * v0.17.7 space travel: drifting weightless in space, or floating down slowly in a planet's low gravity, is not cheating -- on a
 * server with allow-flight off vanilla would kick those players for flying after 4 s. In the space dimensions the limit is lifted.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SpaceFlightKickMixin {
	@Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
	private void projecthero$spaceNoKick(Entity entity, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof ServerPlayer p && (SpaceDimensions.isSpaceRelated(p.level().dimension())
				|| p.level().dimension() == com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS)) {
			cir.setReturnValue(Integer.MAX_VALUE / 2);
		}
	}
}
