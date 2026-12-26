package com.projecthero.mod.rogue;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.2 Rogue: the hits she takes (cancelled and re-issued weaker, the mod's usual pattern) and what her bare hands drain. */
public final class RogueDamage {
	private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

	private RogueDamage() {
	}

	static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(RogueDamage::allow);
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((victim, source, base, taken, blocked) -> {
			if (!blocked && source.getDirectEntity() instanceof ServerPlayer p && source.is(DamageTypes.PLAYER_ATTACK) && Rogue.bare(p) && !BUSY.get()
					&& (p.getMainHandItem().isEmpty() || RogueMoves.punching(p))) {
				bareTouch(p, victim);
			}
		});
	}

	/** Every bare-handed punch takes a little more, and gives it to her. */
	private static void bareTouch(ServerPlayer p, LivingEntity victim) {
		BUSY.set(true);
		try {
			if (victim.isAlive()) {
				Rogue.hit(p, victim, RogueConfig.BARE_DRAIN, p.damageSources().indirectMagic(p, p));
			}
		} finally {
			BUSY.set(false);
		}
		p.heal(RogueConfig.BARE_HEAL);
		RogueMoves.drainStream(p, victim, 4);
		if (RogueMoves.move(p).isEmpty()) { // her moves fill the meter themselves
			RogueAbsorb.touch(p, victim, RogueConfig.FILL_PUNCH);
		}
	}

	static float reduced(ServerPlayer p, DamageSource source, float amount) {
		int i = Rogue.step(p);
		return amount * (1f - (source.is(DamageTypeTags.IS_FALL) ? RogueConfig.FALL_RESIST[i] : RogueConfig.RESIST[i]));
	}

	private static boolean allow(LivingEntity entity, DamageSource source, float amount) {
		if (BUSY.get() || amount <= 0f || !(entity instanceof ServerPlayer p) || !Rogue.hasPower(p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (source.getEntity() != null && RogueMoves.holding(p) == source.getEntity() && !(source.getEntity() instanceof ServerPlayer)) {
			return false; // a mob in her grip can't hit back
		}
		if (RogueMoves.untouchable(p)) {
			return false; // mid Brawler Roll
		}
		float left = reduced(p, source, amount);
		RogueMoves.struck(p, left);
		if (left <= 0f) {
			p.resetFallDistance();
			return false;
		}
		if (source.scalesWithDifficulty()) { // hurt() scales again
			left = switch (p.level().getDifficulty()) {
				case HARD -> left / 1.5f;
				case EASY -> left >= 2f ? 2f * (left - 1f) : left;
				default -> left;
			};
		}
		BUSY.set(true);
		try {
			p.hurt(source, left);
		} finally {
			BUSY.set(false);
		}
		return false;
	}
}
