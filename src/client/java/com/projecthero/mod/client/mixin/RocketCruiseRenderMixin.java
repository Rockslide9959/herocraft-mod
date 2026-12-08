package com.projecthero.mod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.projecthero.mod.client.space.rocket.RocketCamera;
import com.projecthero.mod.space.rocket.RocketEntity;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;

/** v0.18.2: the game skips entities in chunk sections it hasn't built yet, and a rocket in flight outruns them: our own one kept blinking out. */
@Mixin(LevelRenderer.class)
public abstract class RocketCruiseRenderMixin {
	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiled(Lnet/minecraft/core/BlockPos;)Z"), require = 0)
	private boolean projecthero$rocketInFlight(LevelRenderer self, BlockPos pos, Operation<Boolean> original) {
		if (original.call(self, pos)) {
			return true;
		}
		RocketEntity r = RocketCamera.mine();
		return r != null && r.flying() && pos.equals(r.blockPosition());
	}
}
