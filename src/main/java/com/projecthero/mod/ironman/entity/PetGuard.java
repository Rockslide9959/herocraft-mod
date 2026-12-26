package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/**
 * v0.18.11 (user: "they shouldnt take damage at all all damaage gets done to the armour integrity"): a pet in a suit is never hurt. Whatever
 * would hurt it, falls, drowning, poison and the rest included, comes off the suit's integrity one for one; the hit that breaks the suit
 * ends there too, and for a moment after it has come off nothing touches the pet, so that it can get out of the fire. Only {@code /kill} and
 * falling out of the world still do what they do.
 */
public final class PetGuard {
	/** Out of a broken suit, this long before anything hurts it again. */
	public static final int GRACE_TICKS = 60;

	/** Pet -> the game time its grace is over. Ids and numbers only; cleared in {@code ServerStateReset} through {@link SentryLend}. */
	private static final Map<UUID, Long> GRACE = new HashMap<>();

	private PetGuard() {
	}

	static void clearSessionState() {
		GRACE.clear();
	}

	/** Nothing stops these. */
	static boolean absolute(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD);
	}

	/** Is {@code e} a pet that a suit is on, or being fitted to? For the few attacks that take health directly instead of dealing a hit. */
	public static boolean inSuit(LivingEntity e) {
		IronManSentryEntity s = SentryLend.onPet(e);
		return s != null && s.lendStage() != IronManSentryEntity.LEND_FLY && s.lendStage() != IronManSentryEntity.LEND_PARTS;
	}

	/** Its broken suit has just come off. */
	static void release(LivingEntity pet) {
		if (pet != null) {
			GRACE.put(pet.getUUID(), pet.level().getGameTime() + GRACE_TICKS);
			pet.clearFire();
			pet.setTicksFrozen(0);
			pet.resetFallDistance();
		}
	}

	/** From {@code IronManDamage}, for one with no suit on: is it still getting away? */
	public static boolean spares(LivingEntity e, DamageSource source) {
		Long until = GRACE.isEmpty() ? null : GRACE.get(e.getUUID());
		if (until == null || absolute(source)) {
			return false;
		}
		long left = until - e.level().getGameTime();
		if (left <= 0 || left > GRACE_TICKS) { // (another dimension's clock is the same one; a changed one is over)
			GRACE.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Now and then: forget the ones it is over for. */
	static void tick(long now) {
		if (!GRACE.isEmpty() && now % 100 == 0) {
			GRACE.values().removeIf(until -> until < now);
		}
	}

	/** Whoever hit it is still somebody to bite back, though the hit went to the suit. */
	static void remember(IronManSentryEntity suit, LivingEntity pet, DamageSource source) {
		ServerPlayer owner = suit.ownerInWorld();
		if (source.getEntity() instanceof LivingEntity by && by != pet && by != owner && (owner == null || com.projecthero.mod.combat.HeroTargets.canHarm(owner, by))
				&& !(by instanceof ServerPlayer p && owner != null && com.projecthero.mod.squad.Squads.areAllies(owner, p))) {
			pet.setLastHurtByMob(by);
		}
	}

	/** A mount in a suit comes down: vanilla would hurt the riders as well, this is the suit's alone. True when it was ours to answer. */
	static boolean fall(AbstractHorse h, float distance, float multiplier, DamageSource source) {
		if (!inSuit(h)) {
			return false;
		}
		int hurt = Mth.ceil((distance * 0.5f - 3f) * multiplier); // AbstractHorse's own sum
		if (hurt > 0) {
			h.hurt(source, hurt);
		}
		return true;
	}
}
