package com.projecthero.mod.adamwarlock;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.2 Adam Warlock: the hits he takes.
 * <ul>
 *   <li>70% off every hit (v0.18.7: the user's call, was 75%); no fall damage; <b>nothing</b> lands while he's sealed in the cocoon (except {@code /kill} and the
 *   void).</li>
 *   <li><b>Cosmic energy absorption</b>: a quarter of every hit (before his resistance) refills the Cosmic Energy bar; fire,
 *   lightning, magic and explosions are cut by another half and refill half the hit.</li>
 *   <li><b>The death save</b>: a lethal hit seals him in the cocoon instead, when it's ready ({@link AdamWarlock#cheatDeath}).</li>
 * </ul>
 * A changed hit is cancelled and re-issued behind a re-entrancy guard, vanilla's difficulty scaling undone once first
 * ({@code HeroToughness.preDifficulty}, v0.18.7; it was its own copy of the same switch). He is not on {@code HeroToughness.registerTier}:
 * this one listener already gives one base cut a hit, and also feeds the Cosmic Energy bar and runs the cocoon rules.
 */
public final class AdamWarlockDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private AdamWarlockDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(AdamWarlockDamage::allowDamage);
		com.projecthero.mod.dampener.PowerHooks.DEATH.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p) || adminKill(source) || !AdamWarlock.cheatDeath(p, source));
	}

	static boolean adminKill(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	/** Cosmic energy: fire, lightning, magic, explosions, the Warden's boom. Public for the tests. */
	public static boolean energyHit(DamageSource source) {
		return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.IS_EXPLOSION)
				|| source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.SONIC_BOOM);
	}

	/** What's left of {@code amount} after his resistances. Public for the tests. */
	public static float reduced(DamageSource source, float amount) {
		float k = 1f - AdamWarlockConfig.DAMAGE_RESIST;
		if (energyHit(source)) {
			k *= 1f - AdamWarlockConfig.ENERGY_HIT_RESIST;
		}
		return amount * k;
	}

	/** Cosmic Energy a hit gives him. Public for the tests. */
	public static float absorbed(DamageSource source, float amount) {
		return amount * (AdamWarlockConfig.ABSORB_SHARE + (energyHit(source) ? AdamWarlockConfig.ENERGY_HIT_ABSORB : 0f));
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || amount <= 0f) {
			return true;
		}
		if (!(entity instanceof ServerPlayer victim) || !AdamWarlock.hasPower(victim)) {
			return true;
		}
		if (adminKill(source)) {
			return true;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			victim.resetFallDistance();
			return false;
		}
		if (AdamWarlock.cocooned(victim)) {
			return false;
		}
		if (victim.invulnerableTime > 10) {
			return true; // vanilla will ignore this hit anyway
		}
		AdamWarlock.absorb(victim, absorbed(source, amount));
		reissue(victim, source, reduced(source, amount));
		return false;
	}

	private static void reissue(LivingEntity target, DamageSource source, float amount) {
		amount = com.projecthero.mod.combat.HeroToughness.preDifficulty(target, source, amount);
		REENTRANT.set(true);
		try {
			target.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
