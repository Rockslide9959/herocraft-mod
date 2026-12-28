package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;

/** v0.18.11 The Incursion: while the old world is closed nobody leaves Battleworld, and whoever falls wakes in the camp. */
@Mixin(ServerPlayer.class)
public abstract class ClosedWorldPlayerMixin {
	@Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
	private void projecthero$noWayOut(DimensionTransition to, CallbackInfoReturnable<Entity> cir) {
		if (ClosedWorld.refuses((ServerPlayer) (Object) this, to.newLevel())) {
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
	private void projecthero$wakeInCamp(boolean alive, DimensionTransition.PostDimensionTransition after, CallbackInfoReturnable<DimensionTransition> cir) {
		DimensionTransition t = ClosedWorld.respawn((ServerPlayer) (Object) this, after);
		if (t != null) {
			cir.setReturnValue(t);
		}
	}
}
