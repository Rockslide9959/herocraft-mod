package com.projecthero.mod.hero.power;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * The one damage path every mutation hit goes through, on to {@link AbilityHelpers} (the shared floor: squads, pets, PvP config).
 *
 * <p>v0.18.11 (user: "the powers that were nerfed into power tiers should go back to their old strengths please"): the v0.17.7
 * limit of 30 on every mutation hit and melee swing is gone, so hits land in full. Boss per-hit caps live in the bosses' own hurt code.
 */
public final class MutationDamage {
	private MutationDamage() {
	}

	public static boolean hurt(ServerPlayer source, LivingEntity target, float amount) {
		return AbilityHelpers.hurt(source, target, amount);
	}

	public static boolean hurt(ServerPlayer source, LivingEntity target, DamageSource damageSource, float amount) {
		return AbilityHelpers.hurt(source, target, damageSource, amount);
	}

	public static boolean hurtBurst(ServerPlayer source, LivingEntity target, float amount) {
		return AbilityHelpers.hurtBurst(source, target, amount);
	}

	public static boolean hurtBurst(ServerPlayer source, LivingEntity target, DamageSource damageSource, float amount) {
		return AbilityHelpers.hurtBurst(source, target, damageSource, amount);
	}

	public static boolean hurtLands(ServerPlayer source, LivingEntity target, float amount) {
		return AbilityHelpers.hurtLands(source, target, amount);
	}
}
