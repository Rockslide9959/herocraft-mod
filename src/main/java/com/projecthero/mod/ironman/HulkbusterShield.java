package com.projecthero.mod.ironman;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.mixin.LivingEntityAccessor;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make it so that the player inside the hulkbuster doesnt take damage and make the hulkbuster armour take all the damage"):
 * whoever is in a whole, working Hulkbuster (I or V2) is sealed in. Every kind of damage is the suit's, on the parts it lands on
 * ({@link HulkbusterAim}, {@link HulkbusterHealth}); only the void and /kill still reach the pilot.
 * <ul>
 *   <li>ordinary hits come through {@link IronManDamage}: the Hulkbuster I takes them raw (after its brace), the V2 after its armour and
 *   Resistance, as each always has, with the usual half second between hits;</li>
 *   <li>whatever sets the pilot's health itself ({@link #refusesHealth}) or kills outright ({@link #refusesDeath}) is caught at the door and
 *   charged to the suit instead;</li>
 *   <li>the hit still counts as landed for whoever dealt it ({@link #aroundHurt}): bosses go on fighting, thorns, drains and moves that
 *   measure what they took see the suit's loss ({@link #vitality});</li>
 *   <li>poison, wither and freezing don't stick to the pilot ({@link #refusesEffect});</li>
 *   <li>the hit that ends the suit doesn't spill over, and for {@link #SAFE_TICKS} after being thrown out nothing hurts them.</li>
 * </ul>
 * A Hulkbuster at 0 protects nothing. Static per-player numbers: {@code ServerStateReset} and disconnect.
 */
public final class HulkbusterShield {
	/** Vanilla: a second hit inside half the 20-tick invulnerability only lands what it exceeds the first by. */
	public static final int IFRAME_TICKS = 10;
	/** After the suit has thrown its pilot out. */
	public static final int SAFE_TICKS = 40;

	/** Fall damage the legs swallow: a drop of up to about 8 blocks costs nothing. */
	public static final float FALL_SOAKED = 5f;

	private static final class Pilot {
		/** The last hit, for the Hulkbuster I's half second. */
		float hit;
		long hitUntil;
		/** All a suit has ever taken for them this session, and how much of it has been told to the listeners. */
		float taken, told;
		/** Out of the suit and safe until this game time. */
		long safeUntil = Long.MIN_VALUE;
		/** The void or /kill is hurting them right now. */
		int absolute;
	}

	private static final Map<UUID, Pilot> PILOTS = new ConcurrentHashMap<>();

	private HulkbusterShield() {
	}

	private static Pilot pilot(ServerPlayer p) {
		return PILOTS.computeIfAbsent(p.getUUID(), k -> new Pilot());
	}

	public static void clearSessionState() {
		PILOTS.clear();
	}

	public static void forget(UUID player) {
		PILOTS.remove(player);
	}

	// ======================================================================== who

	/** What nothing stops. */
	public static boolean absolute(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD);
	}

	/** Is {@code player} in a whole, working Hulkbuster -- {@code suit} -- that takes their hits? */
	public static boolean shielding(ServerPlayer player, IronManSuit suit) {
		return suit != null && suit.id().equals(HulkbusterHealth.worn(player)) && IronManEnergy.integrity(player, suit.id()) > 0f;
	}

	/** The working Hulkbuster {@code e} is sealed in, or null. */
	private static String sealedIn(ServerPlayer p) {
		String suit = HulkbusterHealth.worn(p);
		return suit != null && TonyStark.hasPower(p) && IronManEnergy.integrity(p, suit) > 0f
				&& !com.projecthero.mod.squad.SquadKnockdown.isKnocked(p) ? suit : null;
	}

	public static boolean sealed(LivingEntity e) {
		return e instanceof ServerPlayer p && sealedIn(p) != null;
	}

	/** Just thrown out (or about to be): nothing hurts them. */
	public static boolean safe(ServerPlayer p) {
		Pilot s = PILOTS.get(p.getUUID());
		return s != null && p.level().getGameTime() < s.safeUntil;
	}

	public static void keepSafe(ServerPlayer p) {
		pilot(p).safeUntil = p.level().getGameTime() + SAFE_TICKS;
	}

	/** {@code e}'s health for anything that measures what it took by it: a sealed pilot's goes down with the suit. */
	public static float vitality(LivingEntity e) {
		Pilot s = e instanceof ServerPlayer p ? PILOTS.get(p.getUUID()) : null;
		return s == null ? e.getHealth() : e.getHealth() - s.taken;
	}

	// ======================================================================== being hit

	/**
	 * The Hulkbuster takes this hit ({@code amount} after the shields / brace) instead of {@code player}. Returns true when
	 * it was handled -- the hit must then be cancelled for the player -- and false when the normal rules apply (not in a
	 * working Hulkbuster, or a source nothing stops). Public for the gametests (mock players never fire the damage events).
	 */
	public static boolean take(ServerPlayer player, IronManSuit suit, DamageSource source, float amount) {
		if (!shielding(player, suit) || absolute(source)) {
			return false;
		}
		if (amount <= 0f) {
			return true;
		}
		float fresh = suit.hulkbuster() ? fresh(player, source, amount) : freshVanilla(player, source, amount);
		if (fresh > 0f && !suit.hulkbuster()) {
			fresh = afterArmour(player, source, fresh);
		}
		if (fresh > 0f) {
			lose(player, suit.id(), source, fresh);
		}
		return true;
	}

	/** The Hulkbuster I: hits within {@link #IFRAME_TICKS} of the last one only take what they exceed it by. */
	private static float fresh(ServerPlayer player, DamageSource source, float amount) {
		Pilot s = pilot(player);
		long now = player.level().getGameTime();
		float take = amount;
		if (now < s.hitUntil && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
			if (amount <= s.hit) {
				return 0f;
			}
			take = amount - s.hit;
		}
		s.hit = amount;
		s.hitUntil = now + IFRAME_TICKS;
		return take;
	}

	/** The V2: the player's own half second, as in {@code LivingEntity.hurt} (moves that reset it go on doing so). */
	private static float freshVanilla(ServerPlayer player, DamageSource source, float amount) {
		LivingEntityAccessor a = (LivingEntityAccessor) player;
		float take = amount;
		if (player.invulnerableTime > IFRAME_TICKS && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
			if (amount <= a.projecthero$lastHurt()) {
				return 0f;
			}
			take = amount - a.projecthero$lastHurt();
		} else {
			player.invulnerableTime = 20;
		}
		a.projecthero$setLastHurt(amount);
		return take;
	}

	/** Armour, Resistance and Protection, once each ({@code LivingEntity.actuallyHurt}'s sums, without wearing anything). */
	static float afterArmour(ServerPlayer p, DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
			amount = CombatRules.getDamageAfterAbsorb(p, amount, source, p.getArmorValue(), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		}
		if (source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
			return amount;
		}
		if (p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
			amount = Math.max(0f, amount * (25 - (p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() + 1) * 5) / 25f);
		}
		if (amount > 0f && !source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			amount = CombatRules.getDamageAfterMagicAbsorb(amount, EnchantmentHelper.getDamageProtection(p.serverLevel(), p, source));
		}
		return amount;
	}

	/** Exactly {@code amount} off the suit {@code p} is sealed in, whatever its armour (a finisher's own rules). False if they aren't in one. */
	public static boolean takeRaw(ServerPlayer p, DamageSource source, float amount) {
		String suit = sealedIn(p);
		if (suit == null) {
			return false;
		}
		if (amount > 0f) {
			lose(p, suit, source, amount);
		}
		return true;
	}

	private static void lose(ServerPlayer p, String suit, DamageSource source, float amount) {
		HulkbusterHealth.State was = HulkbusterHealth.of(p, suit);
		amount = Math.min(amount, was.sum());
		float[] where = HulkbusterAim.weights(p.position(), p.yBodyRot, HulkbusterAim.height(p), source, p.getRandom());
		HulkbusterHealth.State now = HulkbusterHealth.strike(was, where, amount);
		pilot(p).taken += amount;
		HulkbusterHealth.commit(p, now);
		IronManIntegrity.markCombat(p);
		struckFx(p, where, amount);
		if (IronManEnergy.integrity(p, suit) <= 0f) {
			end(p, suit);
			return;
		}
		for (int i = 0; i < HulkbusterHealth.COUNT; i++) {
			if (now.gone(i) && !was.gone(i)) {
				if (HulkbusterPlates.SUIT.equals(suit)) {
					HulkbusterPlates.destroyed(p, i);
				} else {
					HulkbusterParts.destroyed(p, i);
				}
			}
		}
	}

	/** The suit rings and sparks where it was struck; the pilot inside feels nothing. */
	private static void struckFx(ServerPlayer p, float[] where, float amount) {
		ServerLevel level = p.serverLevel();
		int part = -1, n = 0;
		for (int i = 0; i < where.length; i++) {
			if (where[i] > 0f) {
				n++;
				part = i;
			}
		}
		Vec3 at = n == 1 ? HulkbusterPlates.at(p, part) : p.position().add(0, HulkbusterAim.height(p) * 0.5, 0);
		double wide = n == 1 ? 0.2 : 0.6;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, amount < 3f ? 3 : 10, wide, wide, wide, 0.12);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, amount < 3f ? 0.35f : 0.8f,
				0.6f + p.getRandom().nextFloat() * 0.15f);
	}

	/** Nothing left: thrown out, and safe for a moment. The hit goes no further. */
	private static void end(ServerPlayer p, String suitId) {
		keepSafe(p);
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit.hulkbuster()) {
			IronManSentryEntity.wreck(p);
		} else {
			IronManDamage.onIntegrityFailed(p, suit);
		}
		keepSafe(p);
	}

	/** The reactor's countdown ran out (or something killed the pilot outright): the whole suit is spent at once. */
	public static void giveOut(ServerPlayer p) {
		String suit = sealedIn(p);
		if (suit == null) {
			return;
		}
		HulkbusterHealth.State s = HulkbusterHealth.of(p, suit);
		pilot(p).taken += s.sum();
		HulkbusterHealth.commit(p, HulkbusterHealth.strike(s, HulkbusterAim.everywhere(), s.max()));
		end(p, suit);
	}

	// ======================================================================== at the door

	/** Around every {@code LivingEntity.hurt} of a player: lets the void and /kill through, and a hit the suit took counts as landed. */
	public static boolean aroundHurt(ServerPlayer p, DamageSource source, float amount, java.util.function.BooleanSupplier hurt) {
		if (absolute(source)) {
			Pilot s = pilot(p);
			s.absolute++;
			try {
				return hurt.getAsBoolean();
			} finally {
				s.absolute--;
			}
		}
		Pilot s = PILOTS.get(p.getUUID());
		float before = s == null ? 0f : s.taken;
		boolean landed = hurt.getAsBoolean();
		s = PILOTS.get(p.getUUID());
		if (s == null || s.taken <= before) {
			return landed;
		}
		if (s.taken > s.told) { // (another power may have cancelled the hit and dealt it anew: that one has told them already)
			float lost = s.taken - Math.max(before, s.told);
			s.told = s.taken;
			if (source.getEntity() instanceof LivingEntity by && by != p) {
				p.setLastHurtByMob(by);
				if (by instanceof net.minecraft.world.entity.player.Player other) {
					p.setLastHurtByPlayer(other);
				}
			}
			ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(p, source, amount, lost, false);
		}
		return true;
	}

	/** Something is setting the pilot's health to {@code health} itself. True = no; the suit pays what they would have lost. */
	public static boolean refusesHealth(ServerPlayer p, float health) {
		float now = p.getHealth();
		if (!(health < now) || health >= p.getMaxHealth() || p.connection == null) {
			return false; // (a smaller maximum still lowers it)
		}
		Pilot s = PILOTS.get(p.getUUID());
		if (s != null && s.absolute > 0) {
			return false;
		}
		String suit = sealedIn(p);
		if (suit == null) {
			return safe(p);
		}
		lose(p, suit, null, now - Math.max(0f, health));
		return true;
	}

	/** Something is killing the pilot outright. True = no; the suit is spent instead. */
	public static boolean refusesDeath(ServerPlayer p) {
		Pilot s = PILOTS.get(p.getUUID());
		if (s != null && s.absolute > 0 || p.connection == null) {
			return false;
		}
		if (sealedIn(p) == null) {
			return safe(p) && p.getHealth() > 0f;
		}
		giveOut(p);
		return true;
	}

	/** Poison, wither and hunger don't reach a sealed pilot. */
	public static boolean refusesEffect(ServerPlayer p, Holder<MobEffect> effect) {
		return (effect == MobEffects.POISON || effect == MobEffects.WITHER || effect == MobEffects.HUNGER) && (sealedIn(p) != null || safe(p));
	}

	/** Every player tick. */
	public static void tick(ServerPlayer p) {
		if (p.getTicksFrozen() > 0 && sealedIn(p) != null) {
			p.setTicksFrozen(0);
		}
	}
}
