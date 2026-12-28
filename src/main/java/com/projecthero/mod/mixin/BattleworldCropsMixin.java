package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 The Incursion: food is short in Battleworld; crops take twice as long. */
@Mixin(CropBlock.class)
public abstract class BattleworldCropsMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void projecthero$slowly(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (level.dimension() == ClosedWorld.BATTLEWORLD && random.nextBoolean()) {
			ci.cancel();
		}
	}
}
