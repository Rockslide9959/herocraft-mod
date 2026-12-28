package com.projecthero.mod.ironman.suit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.hero.ReleaseGate;

/**
 * v0.18.11 Iron Man ERA III, the SENTRY AGE (plan + every move: {@code docs/IRONMAN_ERA3_PLAN.md}). This class is the one place
 * that says which Era III suits exist, what they look like and every suit-level number (integrity, energy, flight side,
 * Sentry Mode, the C call). The moves' own numbers are named constants in each suit's moves class ({@code ability.era1.EraThree*}).
 *
 * <p>To add the next suit: one {@link #put} line here, its flight line in {@code FlightSpeeds}, its {@code ArmourySpec} row, its kit
 * in {@code IronManComicKit}, its moves class, its recipes and its texts. Items, blueprint, workbench tab, sentry, call and pages
 * follow from {@link #SUITS}.
 *
 * <p><b>The look</b> (user: "just give them the same model as the Mark 6"): {@link Def#look} is the armour set drawn for the suit --
 * for now the player-facing Mk VI, whose set id is {@code mark_2}. Changing it changes the model, skin, first-person arms, glow and
 * sentry body only; item ids, saves and moves never look at it.
 *
 * <p>Strings and numbers only: this class is read while items register, so it must never touch an item or a registry.
 */
public final class EraThree {
	public static final String SENTINEL = "mark_11";
	public static final String WRAITH = "mark_12";
	/** Ids never change once a world has them; only the shown name and number do. {@code mark_13} was the Leviathan (removed before release:
	 * {@code item.RetiredLeviathanItem}) and is never used again. Shown Mk XIII: */
	public static final String STARBOUND = "mark_14";
	/** Shown Mk XIV. (Shown Mk XV is the Hulkbuster V2, a suit with an id of its own.) */
	public static final String LEGION = "mark_15";
	/** Shown Mk XV: the Hulkbuster V2 (docs/HULKBUSTER_V2.md). Its id is its own: never mark_13 or a second mark_15. */
	public static final String HULKBUSTER = "hulkbuster_2";
	/** A player at twice the size: 3.75 blocks tall. The pilot inside stays normal size. */
	public static final float HULKBUSTER_SCALE = 2.0f;

	/** How a suit behaves in Sentry Mode. Ranges in blocks, times in ticks. {@code rocketTicks} 0 = it has no rockets. */
	public record SentryDef(double stayRange, float repulsor, int repulsorTicks, float rocket, int rocketTicks) {
	}

	/**
	 * One suit (its protection is {@link SuitDefence}'s). {@code melee} = the bare punch bonus.
	 */
	public record Def(String id, int mark, int tech, String look, float integrity,
			float energy, float regen, float melee, SentryDef sentry) {
	}

	private static final Map<String, Def> DEFS = new LinkedHashMap<>();

	static {
		put(new Def(SENTINEL, 11, 5, SENTINEL, 2000f, 2200f, 3.0f, 9f,
				new SentryDef(24.0, 18f, 30, 10f, 100)));
		put(new Def(WRAITH, 12, 5, WRAITH, 1300f, 1900f, 3.0f, 9f,
				new SentryDef(20.0, 15f, 30, 0f, 0)));
		put(new Def(STARBOUND, 13, 5, STARBOUND, 1600f, 2100f, 3.0f, 9f,
				new SentryDef(48.0, 22f, 40, 0f, 0)));
		put(new Def(LEGION, 14, 5, LEGION, 1800f, 2400f, 3.5f, 9f,
				new SentryDef(24.0, 20f, 30, 0f, 0)));
		put(new Def(HULKBUSTER, 15, 5, HULKBUSTER, 2600f, 2800f, 3.0f, 26f,
				new SentryDef(20.0, 24f, 40, 0f, 0)));
	}

	/** The Era III suit ids in build order. */
	public static final List<String> SUITS = List.copyOf(DEFS.keySet());

	// ------------------------------------------------------------------ Sentry Mode on the real reactor (shares of capacity)
	/** Follow / Defense drain a second. Stay is free. */
	public static final float FOLLOW_DRAIN = 0.001f;
	public static final float DEFENSE_DRAIN = 0.0015f;
	/** One shot or one volley. */
	public static final float SHOT_COST = 0.003f;
	/** What a quiet sentry in Stay (or one that has run dry) gets back a second. */
	public static final float QUIET_REGEN = 0.0025f;
	/** A sentry that ran dry stays dark until it is back to this share. */
	public static final float WAKE_AT = 0.10f;
	/** Quiet = this long without a target. */
	public static final int QUIET_TICKS = 100;

	// ------------------------------------------------------------------ the C call
	/** A suit this near can still catch a falling owner. */
	public static final double CALL_NEAR = 48.0;
	public static final float CALL_COST_BASE = 0.03f;
	public static final double CALL_BLOCKS_PER_PERCENT = 40.0;
	public static final float CALL_COST_MAX = 0.30f;
	/** Hold C this long (with two or more suits out) for the list. */
	public static final int CALL_BASE_TICKS = 40;
	public static final int CALL_MAX_TICKS = 400;
	public static final double CALL_BLOCKS_PER_SECOND = 80.0;
	public static final int CALL_HOLD_TICKS = 10;

	private EraThree() {
	}

	private static void put(Def d) {
		DEFS.put(d.id(), d);
	}

	public static Def def(String suitId) {
		return suitId == null ? null : DEFS.get(suitId);
	}

	public static boolean is(String suitId) {
		return suitId != null && DEFS.containsKey(suitId);
	}

	/** The Mk XVI Extremis stands guard like an Era III suit: the farthest reach of them all. */
	private static final SentryDef EXTREMIS = new SentryDef(32.0, 22f, 30, 12f, 100);

	/** A suit of real plates that stands on its own, runs on its own reactor there and comes when it is called: every Era III suit and the Mk XVI. */
	public static boolean standing(String suitId) {
		return is(suitId) || EraFour.EXTREMIS.equals(suitId);
	}

	/** Its numbers in Sentry Mode, or null when it isn't a {@link #standing} suit. */
	public static SentryDef sentry(String suitId) {
		Def d = def(suitId);
		return d != null ? d.sentry() : EraFour.EXTREMIS.equals(suitId) ? EXTREMIS : null;
	}

	/** The armour set to draw for {@code setOrSuitId} (itself for everything that is not an Era III suit). */
	public static String look(String setOrSuitId) {
		Def d = def(setOrSuitId);
		return d == null ? setOrSuitId : d.look();
	}

	/** Held back from public installs ({@link ReleaseGate#SENTRY_AGE}). */
	public static boolean hidden(String suitId) {
		return is(suitId) && ReleaseGate.hidesFeature(ReleaseGate.SENTRY_AGE);
	}

	public static boolean hidden() {
		return ReleaseGate.hidesFeature(ReleaseGate.SENTRY_AGE);
	}

	/** How long Veronica takes over a far call of the Hulkbuster V2 (every other suit really flies: {@code flight.SuitFlight}). */
	public static int callTicks(double distance) {
		return (int) Math.min(CALL_MAX_TICKS, CALL_BASE_TICKS + Math.round(Math.max(0.0, distance) / CALL_BLOCKS_PER_SECOND * 20.0));
	}

	/** The share of its charge a call from {@code distance} blocks costs. */
	public static float callCost(double distance) {
		return (float) Math.min(CALL_COST_MAX, CALL_COST_BASE + Math.max(0.0, distance) / CALL_BLOCKS_PER_PERCENT / 100.0);
	}
}
