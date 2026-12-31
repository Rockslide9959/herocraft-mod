package com.projecthero.mod.mixin;

import com.projecthero.mod.ironman.ability.era1.EndoSymMoves;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Mk XVIII, Tune In: the one kind of energy the suit soaks up. On {@code actuallyHurt}, which runs once for a hit, before armour. */
@Mixin(Player.class)
public abstract class PlayerEndoSymTunedMixin {
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float projecthero$endoSymSoaks(float amount, DamageSource source) {
		return EndoSymMoves.soak((Player) (Object) this, source, amount);
	}
}
