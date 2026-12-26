package com.projecthero.mod.mixin;

import com.projecthero.mod.city.CityDamageTracker;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v0.18.11 City v2: marks a player's own digging, so the City damage tracker can tell a cellar someone dug from a hole a
 * blast or a power made.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class CityHandDigMixin {
	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void projecthero$cityDigStart(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		CityDamageTracker.playerDigging(true);
	}

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void projecthero$cityDigEnd(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		CityDamageTracker.playerDigging(false);
	}
}
