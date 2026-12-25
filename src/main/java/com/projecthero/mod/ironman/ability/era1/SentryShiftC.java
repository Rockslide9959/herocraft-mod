package com.projecthero.mod.ironman.ability.era1;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.17.7 (user: "Give the Mark 8 and Mark 9 Sentry Mode"): <b>Shift + hold C = Sentry Mode</b> on the Mk VIII Space
 * ({@code mark_vii}) and the Mk IX Inferno ({@code mark_9}), the same rule as the Mk VII's ({@link EraOneMk7Moves#shiftCKey}): the
 * press starts the hold, {@link #HOLD_TICKS} later with Shift still down the wearer steps out and the suit stands powered and lit as
 * the shared three-mode sentry ({@link IronManSentryEntity}, Stay / Defense / Follow -- {@link EraOneMk7Moves#MODE_SENTRY_SUITS}); a
 * release before that does nothing. Plain C / hold C keep their own moves (Zero-G Field / Reactor Overload, Thermal Siphon).
 *
 * <p>The Mk VII keeps its own hold state inside {@code EraOneMk7Moves}; {@link EraOneMk7Moves#ownsShiftC} / {@code shiftCKey} /
 * {@code holdingShiftC} route these two suits here, so {@code IronManAbilityManager}, the HUD's SENTRY cell and the I page treat all
 * three alike. The hold map is cleared by {@code ServerStateReset} and on logout / death.
 */
public final class SentryShiftC {
	/** The suits whose Shift + hold C is Sentry Mode through this class (the Mk VII has its own). */
	public static final Set<String> SUITS = plusEraThree(EraTwoMk8Moves.SUIT, "mark_9", EraTwoHulkbusterMoves.SUIT); // v0.17.7: + the Hulkbuster (its old hold-C sentry); v0.18.11: + every Era III suit

	/** {@code ids} and every Era III suit. */
	static Set<String> plusEraThree(String... ids) {
		Set<String> out = new java.util.LinkedHashSet<>(java.util.List.of(ids));
		out.addAll(com.projecthero.mod.ironman.suit.EraThree.SUITS);
		return java.util.Collections.unmodifiableSet(out);
	}

	/** The hold: the Mk VII's (= the Mk V / Mk VI picker's, 0.5 s). */
	public static final int HOLD_TICKS = EraOneMk7Moves.SENTRY_HOLD_TICKS;

	/**
	 * v0.17.7 (user: "Give shift+C an ability and make shift+holdC the climb out move with an animation"): on the Hulkbuster a Shift+C
	 * released before this is the Palm Shockwave ({@link EraTwoHulkbusterMoves#palmShockwave}); held this long (0.9 s, a HUD fill) it
	 * climbs you out of the back with the full animation.
	 */
	public static final int HB_CLIMB_HOLD_TICKS = 18;

	private static final Map<UUID, Long> DOWN_AT = new ConcurrentHashMap<>();
	private static boolean hooked;

	private SentryShiftC() {
	}

	/** Logout / death drop the hold. Idempotent. */
	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				DOWN_AT.remove(handler.getPlayer().getUUID()));
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				DOWN_AT.remove(p.getUUID());
			}
		});
	}

	public static void clearSessionState() {
		DOWN_AT.clear();
	}

	/** Does Shift+C on {@code suitId} belong to this class? */
	public static boolean owns(String suitId) {
		return suitId != null && SUITS.contains(suitId);
	}

	/** Is Shift+C being held toward Sentry Mode right now (server)? */
	public static boolean holding(ServerPlayer p) {
		return DOWN_AT.containsKey(p.getUUID());
	}

	/** An edge of Shift+C on a worn Mk VIII / Mk IX (from {@code IronManAbilityManager} via {@link EraOneMk7Moves#shiftCKey}). */
	public static void key(ServerPlayer p, boolean pressed) {
		if (!pressed) {
			Long at = DOWN_AT.remove(p.getUUID());
			if (at != null && hulkbuster(p) && p.level().getGameTime() - at < HB_CLIMB_HOLD_TICKS) {
				EraTwoHulkbusterMoves.palmShockwave(p); // a tap: the Shift+C move
			} else if (at != null && com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(IronManArmor.wornSuitId(p))) {
				com.projecthero.mod.ironman.suit.IronManSuitUpManager.beginSuitDown(p, com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER); // v0.18.11 Hulkbuster V2: a tap takes it apart where it stands
			}
			return;
		}
		if (DOWN_AT.containsKey(p.getUUID()) || !owns(IronManArmor.wornSuitId(p)) || !p.isAlive()) {
			return;
		}
		DOWN_AT.put(p.getUUID(), p.level().getGameTime());
	}

	/** Per player tick ({@code IronManSuitTicker}): step out once the hold has lasted (Shift still down), else keep / drop it. */
	public static void tick(ServerPlayer p) {
		tick(p, p.level().getGameTime());
	}

	/** As {@link #tick(ServerPlayer)} at game time {@code now}. True when the sentry stepped out this tick. */
	public static boolean tick(ServerPlayer p, long now) {
		Long at = DOWN_AT.get(p.getUUID());
		if (at == null) {
			return false;
		}
		if (!p.isAlive() || !p.isShiftKeyDown() || !owns(IronManArmor.wornSuitId(p))) {
			DOWN_AT.remove(p.getUUID());
			return false;
		}
		if (now - at < holdTicks(p)) {
			return false;
		}
		DOWN_AT.remove(p.getUUID());
		return IronManSentryEntity.deploy(p) != null;
	}

	private static boolean hulkbuster(ServerPlayer p) {
		return EraTwoHulkbusterMoves.SUIT.equals(IronManArmor.wornSuitId(p));
	}

	/** The hold this suit needs: the Hulkbuster's climb-out {@link #HB_CLIMB_HOLD_TICKS}, else Sentry Mode's {@link #HOLD_TICKS}. */
	public static int holdTicks(ServerPlayer p) {
		return hulkbuster(p) ? HB_CLIMB_HOLD_TICKS : HOLD_TICKS;
	}

	/** 0..1 of the hold done (server), 0 when not holding. */
	public static float progress(ServerPlayer p) {
		Long at = DOWN_AT.get(p.getUUID());
		return at == null ? 0f : Math.min(1f, (p.level().getGameTime() - at) / (float) holdTicks(p));
	}

	/** Gametests: Shift+C held {@code holdTicks} (Shift down the whole time), then the tick runs. True when the sentry stepped out. */
	public static boolean holdForTests(ServerPlayer p, int holdTicks) {
		DOWN_AT.remove(p.getUUID());
		key(p, true);
		if (!DOWN_AT.containsKey(p.getUUID())) {
			return false;
		}
		DOWN_AT.put(p.getUUID(), p.level().getGameTime() - holdTicks);
		boolean out = tick(p, p.level().getGameTime());
		key(p, false);
		return out;
	}
}
