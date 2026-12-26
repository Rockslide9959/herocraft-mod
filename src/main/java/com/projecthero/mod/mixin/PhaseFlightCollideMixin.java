package com.projecthero.mod.mixin;

import com.projecthero.mod.flight.PhaseFlight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 {@link PhaseFlight}: phased movement passes through blocks. Runs on both sides (the owner's client simulates, the server replays). */
@Mixin(Entity.class)
public abstract class PhaseFlightCollideMixin {
	@Shadow
	private Vec3 collide(Vec3 movement) {
		throw new AssertionError();
	}

	@Inject(method = "collide", at = @At("HEAD"), cancellable = true)
	private void projecthero$phaseFlight(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
		if ((Object) this instanceof Player player) {
			Vec3 moved = PhaseFlight.move(player, movement, this::collide);
			if (moved != null) {
				cir.setReturnValue(moved);
			}
		}
	}

	/** Nothing is under the lowest block: whichever way the move was worked out, a phased hero stops there. */
	@Inject(method = "collide", at = @At("RETURN"), cancellable = true)
	private void projecthero$phaseNeverIntoTheVoid(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
		Vec3 moved = cir.getReturnValue();
		if (moved.y < 0.0 && (Object) this instanceof Player player && player.getY() + moved.y < player.level().getMinBuildHeight()
				&& PhaseFlight.active(player)) {
			cir.setReturnValue(PhaseFlight.aboveTheVoid(player, moved));
		}
	}
}
