package com.projecthero.mod.gambit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.2 Gambit: the hits he takes. On the move he dodges 45% of the attacks and shots that come from a distance and 20% of those from
 * someone within 4 blocks; standing still he dodges nothing. Nothing hits him mid-vault. What lands is cut 30%, falls too (v0.18.7: Super Soldier's). Explosions,
 * fire, magic and the like can't be dodged. (A changed hit is cancelled and re-issued, vanilla's difficulty scaling undone first.)
 */
public final class GambitDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private GambitDamage() {
	}

	static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(GambitDamage::allowDamage);
		// v0.18.7: Super Soldier's combat timer, for the out-of-combat healing
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((entity, source, base, dealt, blocked) -> {
			if (entity instanceof ServerPlayer victim && Gambit.hasPower(victim)) {
				Gambit.markCombat(victim);
			}
			if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity && Gambit.hasPower(attacker)) {
				Gambit.markCombat(attacker);
			}
		});
	}

	/** An attack somebody makes at him (a blow, an arrow), not a blast, a burn or a spell on the air. Public for the tests. */
	public static boolean dodgeable(DamageSource source) {
		return source.getEntity() != null && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.IS_FIRE)
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.THORNS) && !source.is(DamageTypes.SONIC_BOOM)
				&& !source.is(DamageTypes.MAGIC) && !source.is(DamageTypes.INDIRECT_MAGIC);
	}

	/** The chance he slips this attack if he is {@code moving}. Public for the tests. */
	public static float dodgeChance(ServerPlayer p, DamageSource source, boolean moving) {
		if (!moving || !dodgeable(source)) {
			return 0f;
		}
		Entity from = source.getEntity();
		return from.distanceToSqr(p) <= GambitConfig.DODGE_CLOSE_RANGE * GambitConfig.DODGE_CLOSE_RANGE ? GambitConfig.DODGE_CLOSE : GambitConfig.DODGE_FAR;
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || amount <= 0f || !(entity instanceof ServerPlayer p) || !Gambit.hasPower(p) || p.isInvulnerableTo(source)
				|| source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			if (GambitMoves.softLanding(p)) {
				return false;
			}
			reissue(p, source, amount * GambitConfig.DAMAGE_TAKEN); // v0.18.7: Super Soldier's (30% less, 3 more safe blocks); was 75% less
			return false;
		}
		if (p.invulnerableTime > 10) {
			return true; // vanilla ignores it or takes the difference
		}
		if (dodgeable(source) && !com.projecthero.mod.space.mars.trials.TrialsGuard.collared(p)
				&& (GambitMoves.vaulting(p) || p.getRandom().nextFloat() < dodgeChance(p, source, GambitMoves.moving(p)))) {
			GambitMoves.dodged(p, source.getEntity());
			return false;
		}
		reissue(p, source, amount * GambitConfig.DAMAGE_TAKEN); // v0.18.7: Super Soldier's 30% less (was 10%)
		return false;
	}

	private static void reissue(LivingEntity target, DamageSource source, float amount) {
		if (source.scalesWithDifficulty()) {
			amount = switch (target.level().getDifficulty()) {
				case HARD -> amount / 1.5f;
				case EASY -> amount >= 2f ? 2f * (amount - 1f) : amount;
				default -> amount;
			};
		}
		REENTRANT.set(true);
		try {
			target.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
