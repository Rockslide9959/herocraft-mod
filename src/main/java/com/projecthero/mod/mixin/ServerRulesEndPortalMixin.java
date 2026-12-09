package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.server.DimensionLocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;

/** v0.18.2 (user): a locked End - the portal refuses before it builds the obsidian platform. The way home is never locked. */
@Mixin(EndPortalBlock.class)
public abstract class ServerRulesEndPortalMixin {
	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void projecthero$locked(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<DimensionTransition> cir) {
		if (level.dimension() != Level.END && DimensionLocks.refuse(entity, Level.END)) {
			cir.setReturnValue(null);
		}
	}
}
