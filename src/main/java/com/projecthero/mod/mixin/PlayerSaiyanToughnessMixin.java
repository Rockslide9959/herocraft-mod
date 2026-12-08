package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.saiyan.SaiyanDamage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: a Saiyan form's toughness. Here and not in ALLOW_DAMAGE, because a hit can be cancelled and re-issued there by several
 * powers' rules, but only reaches {@code actuallyHurt} once. Before armour, as Thor's 80%.
 */
@Mixin(Player.class)
public abstract class PlayerSaiyanToughnessMixin {
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float projecthero$saiyanToughness(float amount, DamageSource source) {
		return SaiyanDamage.toughen((Player) (Object) this, source, amount);
	}
}
