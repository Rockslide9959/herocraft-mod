package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.mars.trials.TrialsWorld;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2 Trials of Ares: the one gate for every block change in the Trials' dimension (players, mobs, explosions, 70 powers). */
@Mixin(Level.class)
public abstract class TrialsSetBlockMixin {
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$trialsStone(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
		Level self = (Level) (Object) this;
		if (self.dimension() == TrialsPlan.TRIALS && !self.isClientSide() && !TrialsWorld.allows(self, pos, state)) {
			cir.setReturnValue(false);
		}
	}
}
