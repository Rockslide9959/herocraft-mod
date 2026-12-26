package com.projecthero.mod.greenlantern;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Green Lantern's incoming-damage handling: Directional Shield/Protective Dome absorption (the
 * cancel-and-reapply-smaller pattern every Hero-Tier power in this mod uses, since Fabric's
 * {@code ALLOW_DAMAGE} is a boolean veto with no "reduce amount"), Ring Charge fall-damage immunity,
 * and battery-channel interruption on any hit taken.
 */
public final class GreenLanternDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private GreenLanternDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(GreenLanternDamage::onAllowDamage);
		// v0.17.1: right after this one, so the Z bubble / Dome soak first and the Death Save sees what would really land
		GreenLanternAutoProtect.initialize();
	}

	private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		// v0.14.3: whoever a Launch Pad threw (its owner and their squad) lands without a scratch
		if (source.is(DamageTypeTags.IS_FALL) && GreenLanternConstructAttacks.consumeFallSafe(entity)) {
			entity.resetFallDistance();
			return false;
		}
		if (REENTRANT.get() || !(entity instanceof ServerPlayer player) || !GreenLantern.hasPower(player)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			return true;
		}

		if (amount > 0f) {
			GreenLanternBattery.onDamaged(player); // v0.15.15: any real hit cancels a Power Battery charge
		}

		// v0.11.6: explicit user request -- "player cant take fall damage as long as the ring has
		// charge". Free, unconditional and not suit-gated (the ring's powers work unsuited too), unlike
		// the old cost-and-cooldown-gated Emergency Catch this replaces. v0.17.1: it belongs to Ring Auto-Protection's Fall
		// Cushion switch now (on by default) -- switched off in the suit screen, the Lantern takes his falls again.
		if (source.is(DamageTypeTags.IS_FALL) && GreenLanternEnergy.get(player) > 0f && GreenLanternAutoProtect.fallCushionOn(player)) {
			player.resetFallDistance();
			return false;
		}

		if (!GreenLanternShield.isActive(player) || com.projecthero.mod.combat.AntiMagic.pierces(source)) {
			return true; // v0.18.7: anti-magic (Asta's swords) cuts straight through the construct shield
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypeTags.IS_EXPLOSION)) {
			return true;
		}
		// v0.15.15: Z is the hard-light bubble now -- every projectile and blow struck in person is stopped outright
		// (no HP), everything else goes through; only the Dome still soaks hits into its HP.
		if (!GreenLanternShield.isDome(player)) {
			if (!com.projecthero.mod.shield.ForceBubble.blocks(source)) {
				return true;
			}
			com.projecthero.mod.shield.ForceBubble.absorb(player, source,
					com.projecthero.mod.shield.ForceBubble.Style.GREEN_LANTERN, com.projecthero.mod.titanshifter.TitanCombat::isBoss);
			// v0.15.16: the bubble has its own HP now -- the blow chips it; only what a breaking bubble can't soak gets through
			float through = GreenLanternShield.absorbBubble(player, amount);
			if (through >= 0.5f) {
				REENTRANT.set(true);
				try {
					player.hurt(source, through);
				} finally {
					REENTRANT.set(false);
				}
			}
			return false;
		}

		REENTRANT.set(true);
		try {
			float overflow = GreenLanternShield.absorb(player, amount);
			if (overflow >= 0.5f) {
				player.hurt(source, overflow);
			}
		} finally {
			REENTRANT.set(false);
		}
		return false;
	}

	private static boolean inFrontalArc(ServerPlayer player, DamageSource source) {
		Vec3 origin = sourcePosition(source);
		if (origin == null) {
			return false;
		}
		Vec3 toSource = origin.subtract(player.position()).normalize();
		Vec3 look = player.getLookAngle();
		double dot = toSource.dot(look);
		// 120 degrees total = 60 degrees each side of centre; cos(60deg) = 0.5.
		return dot >= 0.5;
	}

	private static Vec3 sourcePosition(DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct != null) {
			return direct.position();
		}
		return source.getSourcePosition();
	}
}
