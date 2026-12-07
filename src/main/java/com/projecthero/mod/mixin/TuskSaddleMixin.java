package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Tusk round 3: in the saddle Shift is also the Shift+key modifier (Golden Spin, Herbal Tea), so it only gets a Tusk user down
 * when it was not used for a move ({@link Tusk#dismounts}).
 */
@Mixin(Player.class)
public abstract class TuskSaddleMixin {
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void projecthero$tuskSaddle(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer p && p.getVehicle() instanceof AbstractHorse && Tusk.crippled(p)) {
			cir.setReturnValue(Tusk.dismounts(p));
		}
	}
}
