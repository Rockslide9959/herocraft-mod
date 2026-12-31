package com.projecthero.mod.ironman;

import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * Iron Man suit damage rules + suit integrity.
 *
 * <p><b>v0.17.7 (user): one armour system for every suit</b> ({@link IronManSuit#mirrorsDamage()}). The suit absorbs
 * nothing: the wearer takes every hit normally, after the suit's armour / toughness and its Resistance ({@code SuitDefence}),
 * and integrity drops by the final damage the wearer took times the suit's wear ({@link #wearHull}). At 0 integrity the suit is disabled
 * ({@link IronManIntegrity}) until repaired. Ultron's hits still wear the hull 10% harder ({@code UltronCombat.drainSuit}).
 * The exceptions are the two Hulkbusters: {@link HulkbusterShield} gives the suit every hit and the pilot takes none. (The
 * v0.16.1 per-suit absorb shares -- Mk I 20% ... Hulkbuster 60% -- are gone.)
 *
 * <p>Outgoing (also here, one cancel-and-reissue): the Hulkbuster's x1.5 (v0.17.7 (user): the Mk IV Hydro's old x1.5
 * underwater is gone -- its moves deal the user's own numbers) on bosses and the Hulk, plus the comic kit's own marks (JARVIS-scanned targets, the Stealth Marked
 * Shot) -- {@link IronManComicState#outgoingMultiplier}.
 *
 * <p>Special rules kept: no fall damage in any Iron Man piece, bulletproof against the mod's guns (chestplate on),
 * immunity while a suit is assembling / during a Sentry step-in / Protocol Phoenix. New: the Space armour ignores fire,
 * lava and freezing; the comic Energy Shields and the Hulkbuster's Hydraulic Brace reduce hits
 * ({@link IronManComicState#incomingFactor}).
 */
public final class IronManDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	/** v0.16.1: the Hulkbuster boss / Hulk damage multiplier (v0.17.7: the Hydro's underwater x1.5 is gone). */
	public static final float HULKBUSTER_BOSS_MULT = 1.5f;

	private IronManDamage() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(IronManDamage::onAllowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer player && !blocked) {
				onDamageTaken(player, source, base);
			}
			// v0.16.1: the combat clock (Mark 6 / 7 self-repair waits for 10 s without taking or dealing damage)
			if (!blocked && source.getEntity() instanceof ServerPlayer attacker && attacker != entity) {
				IronManIntegrity.markCombat(attacker);
			}
		});
		IronManCombo.initialize(); // v0.14.29 agent F: repulsor -> melee combo
		IronManComicState.initialize(); // v0.16.1: the comic kit's areas / follow-ups tick on the server tick
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			java.util.UUID id = handler.getPlayer().getUUID();
			IronManComicState.forget(id);
			com.projecthero.mod.ironman.ability.IronManComicRouter.forget(id);
			IronManIntegrity.forget(id);
			HulkbusterShield.forget(id); // v0.16.7 (user)
			com.projecthero.mod.ironman.ability.era1.EraOneEject.forget(id); // v0.16.7
			com.projecthero.mod.ironman.suit.EmergencyExit.forget(id); // v0.18.11
		});
	}

	/** v0.14.27: wearing any Iron Man piece = no fall damage. */
	public static boolean fallImmune(net.minecraft.world.entity.player.Player player) {
		return IronManArmor.wearingAnyIronMan(player);
	}

	/**
	 * v0.15.3: nothing hurts a Tony Stark player while a suit is assembling onto them -- v0.17.7 (user: "make it so that player can
	 * take damage while suiting up"): except a Micro-Repeaters call, where hits land normally (the pieces already on protect as usual).
	 */
	public static boolean suitUpImmune(ServerPlayer player) {
		return TonyStark.hasPower(player) && com.projecthero.mod.ironman.suit.IronManSuitUpManager.assembling(player)
				&& !com.projecthero.mod.ironman.suit.MicroRepeaterCall.active(player)
				&& !com.projecthero.mod.ironman.extremis.ExtremisPlates.running(player) && !com.projecthero.mod.ironman.nanite.EraFourUnit.running(player) && !com.projecthero.mod.ironman.nano.NanoUnit.running(player); // v0.18.11: the Mk XII is worn from its first tick and takes the hits
	}

	/** Fabric {@code ALLOW_DAMAGE}: false cancels the hit. Public for the gametests (mock players never fire it). */
	public static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() && !HulkbusterShield.sealed(entity)) { // (a hit thrown back at a sealed pilot meanwhile is still the suit's)
			return true;
		}
		// ---- outgoing: an Iron Man wearer's hits (comic multipliers), any target
		float scaled = amount;
		if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity && TonyStark.hasPower(attacker)) {
			IronManComicState.onOwnerAttack(attacker);
			scaled = amount * outgoingMultiplier(attacker, entity)
					* com.projecthero.mod.ironman.ability.era1.EraThreeWraith.outgoing(attacker, entity, source) // v0.18.11: the first hit out of the cloak
					* com.projecthero.mod.ironman.ability.era1.ExtremisArsenal.outgoing(attacker, source)
					* com.projecthero.mod.ironman.extremis.Extremis.outgoing(attacker);
		}
		if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity) {
			scaled *= com.projecthero.mod.ironman.ability.era1.EraThreeMarks.factor(attacker, entity); // v0.18.11: Ghost Net / Star Mark, the squad's hits too
		}
		if (entity instanceof ServerPlayer friend) {
			// v0.18.11: in a suit a squad mate sent them -- it takes what a suit can take, whoever they are
			com.projecthero.mod.ironman.entity.IronManSentryEntity lent = com.projecthero.mod.ironman.entity.SentryLend.sentTo(friend);
			if (lent != null) {
				float through = lent.takeFor(friend, source, scaled);
				if (through <= 0f) {
					return false;
				}
				scaled = through;
			}
		}
		if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
			com.projecthero.mod.ironman.entity.IronManSentryEntity onDog = com.projecthero.mod.ironman.entity.SentryLend.onPet(entity); // v0.18.11: a dog in armour
			if (onDog != null) {
				float through = onDog.takeFor(entity, source, scaled);
				if (through <= 0f) {
					return false;
				}
				scaled = through;
			} else if (com.projecthero.mod.ironman.entity.PetGuard.spares(entity, source)) {
				return false; // its suit has just been broken off it
			}
		}
		if (!(entity instanceof ServerPlayer player) || !TonyStark.hasPower(player)) {
			return settle(entity, source, amount, scaled);
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			return true;
		}
		if (suitUpImmune(player)) {
			return false;
		}
		if (com.projecthero.mod.ironman.entity.IronManSentryEntity.steppingIn(player)) {
			return false;
		}
		if (HulkbusterShield.safe(player)) {
			return false; // v0.18.11: their Hulkbuster has just thrown them out
		}
		if (source.is(DamageTypeTags.IS_FALL) && fallImmune(player) && (!HulkbusterShield.sealed(player) || IronManFallLanding.byFlight(player))) {
			player.resetFallDistance();
			return false;
		}
		if (source.is(DamageTypeTags.IS_FALL) && HulkbusterShield.sealed(player)) {
			scaled -= HulkbusterShield.FALL_SOAKED; // v0.18.11: a drop its legs take in their stride costs nothing
			if (scaled <= 0f) {
				return false;
			}
		}

		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !IronManArmor.hasChestplate(player, suitId)) {
			return settle(player, source, amount, scaled);
		}
		// v0.14.31: bulletproof against the mod's guns
		if (com.projecthero.mod.firearm.Gunfire.active()) {
			return false;
		}
		// v0.17.7 (user) Mk VIII Sealed Life Support: no drowning, suffocation, freezing or wither damage
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.lifeSupportBlocks(player, suit, source)) {
			player.setTicksFrozen(0);
			return false;
		}
		// v0.16.1: the Space armour shrugs off fire, lava and freezing. v0.17.7 (user): except a radiation hit (Ghost Rider hellfire, heat
		// vision...) -- its Radiation Shielding takes half of that instead (below)
		if (suit.hazardImmune() && isHazard(source)
				&& !com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.shieldsRadiation(player, suit, source)) {
			player.clearFire();
			return false;
		}
		// v0.16.7 (user) Era II: the Mk IX Inferno -- fire and lava do nothing, with the whole suit on
		if (fireProof(player, suit, source)) {
			player.clearFire();
			com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.onFireShrugged(player, source, amount); // v0.17.7: the Heat bar
			return false;
		}
		// v0.17.7 (user): the Mk V's Cloak counts every hit's full size (before armour) toward its 20
		com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.onIncoming(player, source, amount);
		// v0.16.1: the comic Energy Shields / Hydraulic Brace (a share of the hit is stopped outright)
		float factor = IronManComicState.incomingFactor(player, suit, source);
		// v0.17.7 (user) Mk VII Silver Centurion: Energy Absorption (energy hits fill its bar, v0.18.11: no longer halved) and the raised Energy Shield (frontal x0.2);
		// what they block fills its Absorb bar
		factor *= com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.incomingFactor(player, suit, source, scaled * factor);
		// v0.17.7 (user) Mk VIII Radiation Shielding: hellfire, Galactus, heat vision and boss beams x0.5
		factor *= com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.incomingFactor(player, suit, source);
		// v0.18.11 Mk XI Sentinel: Guardian's Challenge (x0.7)
		factor *= com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.incomingFactor(player, suit, source);
		// v0.16.7 (user): a working Hulkbuster takes the whole hit itself, like a Titan Shifter's Titan (HulkbusterShield); v0.18.11: the V2 too
		if (HulkbusterShield.take(player, suit, source, scaled * factor)) {
			IronManIntegrity.markCombat(player);
			return false;
		}
		// v0.17.7 (user): no absorb share any more -- what is left lands on the wearer (armour + Resistance apply as for anyone)
		// and its final size comes off integrity in wearHull (LivingEntityIronManHullMixin)
		float landed = scaled * factor;
		if (landed < 0.05f && amount > 0f) {
			IronManFaceplate.autoClose(player);
			IronManIntegrity.markCombat(player);
			return false; // fully stopped by a shield / brace
		}
		return settle(player, source, amount, landed);
	}

	/** Let the hit through untouched ({@code landed == amount}) or cancel it and land {@code landed} instead. */
	private static boolean settle(LivingEntity target, DamageSource source, float amount, float landed) {
		if (landed == amount) {
			return true;
		}
		reissue(target, source, landed);
		return false;
	}

	/** The suit just hit 0 integrity: the power-fail sound, the red action-bar line and the disabled-suit rules. */
	static void onIntegrityFailed(ServerPlayer player, IronManSuit suit) {
		ServerLevel level = (ServerLevel) player.level();
		level.playSound(null, player.getX(), player.getY(), player.getZ(), IronManSounds.POWER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
		player.displayClientMessage(net.minecraft.network.chat.Component
				.translatable("message.projecthero.ironman.integrity_failed")
				.withStyle(net.minecraft.ChatFormatting.RED), true);
		com.projecthero.mod.ironman.IronManSuitTicker.onDisabled(player, suit);
		com.projecthero.mod.ironman.suit.EmergencyExit.broke(player, suit); // v0.18.11: it throws them out
	}

	/**
	 * v0.17.7 (user, one armour system): every suit but the Hulkbuster ({@link IronManSuit#mirrorsDamage()}) absorbs nothing -- the
	 * wearer takes the hit normally and the suit's integrity drops by what the wearer took times its wear. {@code taken} is
	 * the FINAL damage, after armour and Resistance / Protection ({@code LivingEntityIronManHullMixin} calls this at the
	 * return of {@code getDamageAfterMagicAbsorb}, inside {@code actuallyHurt}); absorption hearts count as damage taken.
	 * Never below 0; at 0 the usual disabled-suit rules. Falls, starvation, drowning, suffocation, the border and /kill
	 * never wear it. Returns the integrity lost. Public for the gametests. A working full Hulkbuster never gets here (its
	 * shield cancels the hit first); a partial or shield-less one is worn like any other suit.
	 */
	public static float wearHull(ServerPlayer player, DamageSource source, float taken) {
		if (taken <= 0f || !absorbable(source) || !TonyStark.hasPower(player)) {
			return 0f;
		}
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !IronManArmor.hasChestplate(player, suitId)) {
			return 0f;
		}
		float integrity = IronManEnergy.integrity(player, suitId);
		if (integrity <= 0f) {
			return 0f;
		}
		float lost = Math.min(integrity, taken * hullShare(suit));
		IronManEnergy.setIntegrity(player, suitId, integrity - lost);
		IronManIntegrity.markCombat(player);
		if (integrity - lost <= 0f) {
			onIntegrityFailed(player, suit);
		}
		return lost;
	}

	/**
	 * The share of a hit (after armour) that comes off the worn suit's integrity ({@code SuitDefence}): the
	 * {@link IronManSuit#mirrorsDamage()} suits lose that much of what you take, the Hulkbuster's shield soaks the whole hit. For
	 * predictions (the JARVIS scan) and Ultron's harder drain.
	 */
	public static float hullShare(IronManSuit suit) {
		return suit == null ? 0f : com.projecthero.mod.ironman.suit.SuitDefence.of(suit.id()).wear();
	}

	/** What the suit's integrity may soak: everything but the "no armour helps" environmental sources. */
	public static boolean absorbable(DamageSource source) {
		return !(source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.DROWN)
				|| source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.OUTSIDE_BORDER) || source.is(DamageTypes.GENERIC_KILL)
				|| source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.CRAMMING));
	}

	/** v0.16.1: fire, lava, hot floors and freezing -- what the Space armour ignores. */
	public static boolean isHazard(DamageSource source) {
		return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FREEZING);
	}

	/**
	 * v0.16.7 (user) Era II: does the Mk IX Inferno's full-set immunity stop this hit? Fire, lava, magma blocks (all in
	 * {@code #is_fire}), only while all four pieces of a {@link IronManSuit#fireImmune()} suit are worn. Public for the
	 * gametests (mock players never fire the damage events).
	 */
	public static boolean fireProof(ServerPlayer player, IronManSuit suit, DamageSource source) {
		return suit != null && (suit.fireImmune() || com.projecthero.mod.ironman.ability.era1.EraFourModelPrime.fireProof(player)) && source.is(DamageTypeTags.IS_FIRE)
				&& IronManArmor.wearingFullSuit(player, suit.id());
	}

	/**
	 * v0.16.1: the multiplier on a hit an Iron Man wearer deals: Hulkbuster x1.5 on bosses / the Hulk,
	 * times the comic kit's marks. 1 = untouched.
	 */
	public static float outgoingMultiplier(ServerPlayer attacker, LivingEntity target) {
		String suitId = IronManArmor.wornSuitId(attacker);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !IronManArmor.hasChestplate(attacker, suitId)) {
			return 1f;
		}
		float mult = 1f;
		if (suit.hulkbuster() && (com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(target)
				|| target instanceof net.minecraft.world.entity.player.Player p && com.projecthero.mod.hulk.Hulk.isHulk(p))) {
			mult *= HULKBUSTER_BOSS_MULT;
		}
		if (suit.hulkbuster()) {
			mult *= HulkbusterParts.damageFactor(attacker); // v0.17.7 (user): missing parts hit weaker
		}
		mult *= com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.damageFactor(attacker); // v0.18.11: 1 unless it is a Hulkbuster V2 with parts gone
		mult *= IronManComicState.outgoingMultiplier(attacker, target);
		mult *= com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.damage(attacker); // v0.18.11: 1 unless Ben 10's Upgrade is in the suit
		return mult;
	}

	/**
	 * A hit has landed on the player ({@code AFTER_DAMAGE}). Integrity is taken in {@link #wearHull}; this only seals an open faceplate and starts the combat clock. Public so the gametests can drive it.
	 */
	public static void onDamageTaken(ServerPlayer player, DamageSource source, float taken) {
		if (taken <= 0f || !TonyStark.hasPower(player)) {
			return;
		}
		IronManIntegrity.markCombat(player);
		if (IronManArmor.wearingAnyIronMan(player)) {
			IronManFaceplate.autoClose(player);
		}
	}

	/** v0.14.27: an arrow or any fire / lava / hot-floor source. */
	public static boolean isArrowOrFire(DamageSource source) {
		return source.is(DamageTypeTags.IS_FIRE)
				|| source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow;
	}

	private static void reissue(LivingEntity target, DamageSource source, float amount) {
		if (amount < 0.05f) {
			return;
		}
		REENTRANT.set(true);
		try {
			target.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
