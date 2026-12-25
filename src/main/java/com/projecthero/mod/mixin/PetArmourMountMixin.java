package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.ironman.entity.PetBody;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;

/** v0.18.11: a mount that can't be tamed belongs to whoever rode it last ({@code PetBody}). */
@Mixin(AbstractHorse.class)
public abstract class PetArmourMountMixin {
	@Inject(method = "doPlayerRide", at = @At("HEAD"))
	private void projecthero$rides(Player player, CallbackInfo ci) {
		if (player instanceof ServerPlayer p) {
			PetBody.ridden(p, (AbstractHorse) (Object) this);
		}
	}
}
