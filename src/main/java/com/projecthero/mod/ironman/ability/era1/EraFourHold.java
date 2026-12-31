package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 Era IV: keys of the last five suits that do two things. Hold G and hold Z: the tap goes off when the key is let go, the held
 * move by itself after {@link #HOLD_TICKS}. And the wheel weapons that are held or charged with V. Everything here checks and pays its own
 * cooldown and energy ({@code IronManArmoury.selfManaged}).
 */
public final class EraFourHold {
	public static final int HOLD_TICKS = 8;

	private record Key(String suit, int slot, String tapId, Predicate<ServerPlayer> tap, String holdId, Predicate<ServerPlayer> hold) {
	}

	/** A weapon V holds. {@code start}: may it begin; {@code tick}: once a tick, false = it stops by itself; {@code end}: let go or stopped after so many ticks, true = it went off. */
	record Held(String suit, Predicate<ServerPlayer> start, Ticking tick, Ticking end) {
	}

	interface Ticking {
		boolean at(ServerPlayer p, int age);
	}

	private static final class S {
		Key down;
		long since;
		String weapon;
		int age;
		long busyUntil;
		float boost = 1f;
		long boostUntil;
		int run; // what was planned before this number changed no longer happens
	}

	private static final Map<String, Key> BY_TAP = new LinkedHashMap<>();
	private static final Map<String, Held> WEAPONS = new HashMap<>();
	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourHold() {
	}

	/** Slot 2 = G, 4 = Z. Both moves must be in the kit ({@code byId}): their numbers are paid from there. */
	static void key(String suit, int slot, String tapId, Predicate<ServerPlayer> tap, String holdId, Predicate<ServerPlayer> hold) {
		Key k = new Key(suit, slot, tapId, tap, holdId, hold);
		BY_TAP.put(tapId, k);
		IronManEraOne.register(tapId, (p, s, m, pressed) -> press(p, k, pressed));
	}

	static void weapon(String id, Held w) {
		WEAPONS.put(id, w);
	}

	/** Is {@code moveId} a key of this class (it pays for itself)? */
	public static boolean owns(String moveId) {
		return BY_TAP.containsKey(moveId);
	}

	/** Either side: the move of a held G (slot 2) or Z (slot 4), or null. */
	public static String heldMove(String suit, int slot) {
		if (slot == 4 && EraFourExtremis.SUIT.equals(suit)) {
			return EraFourExtremis.BOMBS_ID;
		}
		for (Key k : BY_TAP.values()) {
			if (k.slot == slot && k.suit.equals(suit)) {
				return k.holdId;
			}
		}
		return null;
	}

	/** Either side: how long that takes. */
	public static int holdTicks(String suit, int slot) {
		return slot == 4 && EraFourExtremis.SUIT.equals(suit) ? EraFourExtremis.BOMBS_HOLD_TICKS : HOLD_TICKS;
	}

	static boolean heldWeapon(String weapon) {
		return WEAPONS.containsKey(weapon);
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	static void clear() {
		PLAYERS.clear();
	}

	static void forget(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
	}

	/** Everything planned or held stops (the suit is off, or fell apart). */
	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.run++;
			s.down = null;
			s.busyUntil = 0L;
			unboost(p, s);
			if (s.weapon != null) {
				s.weapon = null;
				EraFourCommon.unform(p);
			}
		}
	}

	// ------------------------------------------------------------------ one thing at a time

	/** Nothing long is going on. */
	static boolean free(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s == null || s.weapon == null && s.busyUntil <= p.level().getGameTime();
	}

	static void busy(ServerPlayer p, int ticks) {
		state(p).busyUntil = p.level().getGameTime() + ticks;
	}

	/** {@code run} in {@code ticks} ticks, if he still wears {@code suit} and nothing broke it off. */
	static void after(ServerPlayer p, String suit, int ticks, Consumer<ServerPlayer> run) {
		int mine = state(p).run;
		EraOneMk34Access.later(p, ticks, q -> {
			S s = PLAYERS.get(q.getUUID());
			if (s != null && s.run == mine && q.isAlive() && EraFourCommon.wearing(q, suit)) {
				run.accept(q);
			}
		});
	}

	// ------------------------------------------------------------------ a suit that hits harder for a while

	private static final net.minecraft.resources.ResourceLocation MELEE = com.projecthero.mod.ProjectHeroMod.id("iron_man_era4_boost");

	/** Every move and punch does {@code factor} times its damage for {@code ticks}. */
	static void boost(ServerPlayer p, float factor, int ticks) {
		S s = state(p);
		s.boost = factor;
		s.boostUntil = p.level().getGameTime() + ticks;
		var melee = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (melee != null) {
			melee.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MELEE, factor - 1f,
					net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void unboost(ServerPlayer p, S s) {
		s.boost = 1f;
		s.boostUntil = 0L;
		var melee = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (melee != null) {
			melee.removeModifier(MELEE);
		}
	}

	public static boolean boosted(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.boostUntil > 0L;
	}

	/** What this player's suit moves are multiplied by ({@code IronManComicFx}). */
	public static float boost(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return EndoSymMoves.extremis(p) * (s == null ? 1f : s.boost);
	}

	// ------------------------------------------------------------------ G and Z

	private static boolean press(ServerPlayer p, Key k, boolean pressed) {
		S s = state(p);
		if (pressed) {
			s.down = k;
			s.since = p.level().getGameTime();
		} else if (s.down == k) {
			s.down = null;
			pay(p, k.suit, k.tapId, k.tap);
		} else if (k.holdId.equals(s.weapon)) {
			stop(p, s, WEAPONS.get(k.holdId)); // a held move that runs as long as the key is down
		}
		return false; // both halves pay for themselves
	}

	/** Cooldown and energy looked at, the move done, both paid if it went off. */
	static boolean pay(ServerPlayer p, String suitId, String moveId, Predicate<ServerPlayer> move) {
		IronManSuit suit = IronManSuits.byId(suitId);
		IronManComicKit.Move m = IronManComicKit.byId(moveId);
		float energy = IronManComicKit.energyCost(moveId);
		if (!EraThreeCommon.cooledDown(p, suitId, moveId) || !IronManEraOne.canPayAmount(p, suit, energy) || !move.test(p)) {
			return false;
		}
		if (m.cooldownTicks() > 0) {
			TonyStark.triggerCooldown(p, suitId, moveId, m.cooldownTicks());
		}
		IronManEraOne.payAmount(p, suit, energy);
		return true;
	}

	/** Gametests: the key of {@code slot} held for {@code ticks} and let go. */
	public static void holdForTests(ServerPlayer p, int slot, int ticks) {
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, slot, true);
		state(p).since -= ticks;
		tick(p);
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, slot, false);
	}

	// ------------------------------------------------------------------ V

	/** Both edges of V on one of the held weapons. */
	static void weaponKey(ServerPlayer p, String id, boolean pressed) {
		Held w = WEAPONS.get(id);
		S s = state(p);
		if (!pressed) {
			if (id.equals(s.weapon)) {
				stop(p, s, w);
			}
			return;
		}
		if (free(p) && EraThreeCommon.cooledDown(p, w.suit, id) && IronManEraOne.canPayAmount(p, IronManSuits.byId(w.suit), IronManComicKit.energyCost(id)) && w.start.test(p)) {
			s.weapon = id;
			s.age = 0;
		}
	}

	private static void stop(ServerPlayer p, S s, Held w) {
		String id = s.weapon;
		s.weapon = null;
		if (w.end.at(p, s.age)) {
			IronManComicKit.Move m = IronManComicKit.byId(id);
			TonyStark.triggerCooldown(p, w.suit, id, m.cooldownTicks());
			IronManEraOne.payAmount(p, IronManSuits.byId(w.suit), IronManComicKit.energyCost(id));
		}
	}

	/** One tick's share of what a held weapon draws every second. False: the reactor is out. */
	static boolean draw(ServerPlayer p, String suitId, String weapon) {
		IronManSuit suit = IronManSuits.byId(suitId);
		float cost = IronManComicKit.energyPerSecond(weapon) / 20f;
		if (!IronManEraOne.canPayAmount(p, suit, cost)) {
			return false;
		}
		IronManEraOne.payAmount(p, suit, cost);
		return true;
	}

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return;
		}
		if (s.boostUntil > 0L && (p.level().getGameTime() >= s.boostUntil || !p.isAlive() || !com.projecthero.mod.ironman.suit.EraFour.is(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p)))) {
			unboost(p, s);
		}
		if (s.down != null) {
			Key k = s.down;
			if (!p.isAlive() || !EraFourCommon.wearing(p, k.suit)) {
				s.down = null;
			} else if (p.level().getGameTime() - s.since >= HOLD_TICKS) {
				s.down = null;
				if (WEAPONS.containsKey(k.holdId)) {
					weaponKey(p, k.holdId, true);
				} else {
					pay(p, k.suit, k.holdId, k.hold);
				}
			}
		}
		if (s.weapon != null) {
			Held w = WEAPONS.get(s.weapon);
			if (!p.isAlive() || !EraFourCommon.wearing(p, w.suit)) {
				release(p);
			} else {
				s.age++;
				if (!w.tick.at(p, s.age) && s.weapon != null) {
					stop(p, s, w);
				}
			}
		}
	}
}
