package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.stand.TuskFinale;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.3 Tusk Act 4 Infinite Rotation: a player thrown into the air (or the caster, held beside them) is up there for seconds, so on
 * a server with allow-flight off they would be kicked for flying. While the scene holds them the limit is lifted
 * (the {@code IronManTractorFlightKickMixin} pattern).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class TuskFinaleFlightKickMixin {
	@Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskFinaleNoKick(Entity entity, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof ServerPlayer p && TuskFinale.locked(p)) {
			cir.setReturnValue(Integer.MAX_VALUE / 2);
		}
	}
}
