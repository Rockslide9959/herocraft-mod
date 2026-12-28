package com.projecthero.mod.mixin;

import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 The Incursion: no animal, suit or item crosses between Battleworld and the closed world by itself. */
@Mixin(Entity.class)
public abstract class ClosedWorldEntityMixin {
	@Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
	private void projecthero$staysHere(DimensionTransition to, CallbackInfoReturnable<Entity> cir) {
		if (ClosedWorld.refuses((Entity) (Object) this, to.newLevel())) {
			cir.setReturnValue(null);
		}
	}
}
