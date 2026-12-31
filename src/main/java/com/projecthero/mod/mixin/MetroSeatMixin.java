package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.city.metro.MetroTrainEntity;

import net.minecraft.world.entity.player.Player;

/** v0.18.11: nobody falls out of a moving metro train by sneaking; the train itself lets them out at its open doors. */
@Mixin(Player.class)
public abstract class MetroSeatMixin {
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void projecthero$staysInTheTrain(CallbackInfoReturnable<Boolean> cir) {
		if (((Player) (Object) this).getVehicle() instanceof MetroTrainEntity) {
			cir.setReturnValue(false);
		}
	}
}
