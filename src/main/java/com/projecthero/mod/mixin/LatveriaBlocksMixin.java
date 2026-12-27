package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.incursion.latveria.LatveriaGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 The Incursion: the one gate for every change to Doom's castle (players, explosions, powers). */
@Mixin(Level.class)
public abstract class LatveriaBlocksMixin {
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$castleStone(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
		if (LatveriaGuard.denies((Level) (Object) this, pos, state) || com.projecthero.mod.incursion.battleworld.Battleworld.denies((Level) (Object) this, pos, state) || com.projecthero.mod.incursion.other.OtherEarth.denies((Level) (Object) this, pos, state)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$noCastleDrops(BlockPos pos, boolean drop, Entity by, int depth, CallbackInfoReturnable<Boolean> cir) {
		if (LatveriaGuard.denies((Level) (Object) this, pos, Blocks.AIR.defaultBlockState()) || com.projecthero.mod.incursion.battleworld.Battleworld.denies((Level) (Object) this, pos, Blocks.AIR.defaultBlockState()) || com.projecthero.mod.incursion.other.OtherEarth.denies((Level) (Object) this, pos, Blocks.AIR.defaultBlockState())) {
			cir.setReturnValue(false);
		}
	}
}
