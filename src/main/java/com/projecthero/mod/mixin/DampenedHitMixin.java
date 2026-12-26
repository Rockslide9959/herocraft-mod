package com.projecthero.mod.mixin;

import com.projecthero.mod.dampener.DampenedTech;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * v0.18.11 Power Dampener: weakened machines and villains do half damage. On {@code actuallyHurt}, which runs once for a hit however often a
 * power cancelled and re-issued it on the way (players have their own copy of the method and don't call the shared one).
 */
@Mixin({ LivingEntity.class, Player.class })
public abstract class DampenedHitMixin {
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float projecthero$weakened(float amount, DamageSource source) {
		return DampenedTech.scale((LivingEntity) (Object) this, source, amount);
	}
}
