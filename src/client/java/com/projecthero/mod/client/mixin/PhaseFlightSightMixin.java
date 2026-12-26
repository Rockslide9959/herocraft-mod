package com.projecthero.mod.client.mixin;

import com.projecthero.mod.flight.PhaseFlight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.vision.VisionHud;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 {@link PhaseFlight}: no "inside a block" texture over the screen while phased. The culling half is {@code VisionPhaseCullMixin}. */
@Mixin(ScreenEffectRenderer.class)
public abstract class PhaseFlightSightMixin {
	@Inject(method = "getViewBlockingState", at = @At("HEAD"), cancellable = true)
	private static void projecthero$phaseFlightClearView(Player player, CallbackInfoReturnable<BlockState> cir) {
		if (PhaseFlight.phased(player) && !VisionHud.phaseSightOff) {
			cir.setReturnValue(null);
		}
	}
}
