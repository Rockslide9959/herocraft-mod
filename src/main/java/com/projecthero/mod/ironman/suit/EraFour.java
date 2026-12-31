package com.projecthero.mod.ironman.suit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.18.11 Iron Man ERA IV, NANOTECH: Mk XVI to XX (plan, every move and the user's words: {@code docs/IRONMAN_ERA4_PLAN.md}). The one
 * place that says which Era IV suits exist and every suit-level number. How nanites behave is {@code nanite.Nanites}; the moves' own
 * numbers are constants in each suit's moves class ({@code ability.era1.EraFour*}).
 *
 * <p>To add the next suit: one {@link #put} line here, its flight line in {@code FlightSpeeds}, its {@code ArmourySpec} row, its kit in
 * {@code IronManComicKit}, its moves class, its recipes, textures and texts. Items, blueprint, workbench tab, chest unit and pages
 * follow from {@link #SUITS}.
 *
 * <p>Strings and numbers only: this class is read while items register, so it must never touch an item or a registry.
 */
public final class EraFour {
	/** Ids never change once a world has them, only the shown names do. */
	public static final String EXTREMIS = "mark_16", BLEEDING_EDGE = "mark_17", ENDO_SYM = "mark_18", MODEL_PRIME = "mark_19", GODKILLER = "mark_20";

	/** What the suit's V shield is made of, and so what a blow on it costs. */
	public enum Shield {
		/** Borrows its whole strength in nanites; every 2 points it stops are one nanite gone, the rest comes back (measured: at 1 a point it ate half the suit). */
		NANITE(1f, 0.5f),
		/** Half nanites, half energy. */
		HYBRID(0.5f, 0.5f),
		/** Energy only. */
		ENERGY(0f, 0f);

		/** The share of its strength that is borrowed in nanites. */
		public final float nanites;
		/** Nanites destroyed for every point it stops. */
		public final float perPoint;

		Shield(float nanites, float perPoint) {
			this.nanites = nanites;
			this.perPoint = perPoint;
		}
	}

	/**
	 * One suit. {@code nanites} takes integrity's place (same saved pool); {@code stoppedPerNanite}: how many points of a full hit (before armour) one nanite pays for;
	 * {@code leak}: nanites a second it wastes in a fight; {@code suitUp}: seconds, on and off (each plays the user's approved suit-up, client {@code EraPainter}, which has the same numbers).
	 */
	public record Def(String id, int mark, int tech, String look, float nanites, float energy, float regen, float melee, Shield shield,
			float stoppedPerNanite, float leak, float suitUp) {
	}

	private static final Map<String, Def> DEFS = new LinkedHashMap<>();

	static {
		put(new Def(EXTREMIS, 16, 5, EXTREMIS, 2200f, 2400f, 3.5f, 10f, Shield.ENERGY, 1f, 0f, 3.5f)); // real plates: the first number is integrity, not nanites
		put(new Def(BLEEDING_EDGE, 17, 5, BLEEDING_EDGE, 1200f, 2600f, 3.8f, 11f, Shield.NANITE, 2.6f, 0f, 2.5f));
		put(new Def(ENDO_SYM, 18, 5, ENDO_SYM, 1400f, 2800f, 4.0f, 11f, Shield.HYBRID, 2.6f, 0f, 3.6f));
		put(new Def(MODEL_PRIME, 19, 5, MODEL_PRIME, 1400f, 3000f, 4.4f, 12f, Shield.ENERGY, 3.5f, 0f, 1.5f));
		put(new Def(GODKILLER, 20, 5, GODKILLER, 1600f, 3600f, 4.8f, 13f, Shield.ENERGY, 4f, 0f, 1.0f));
	}

	/** The Era IV suit ids in build order. */
	public static final List<String> SUITS = List.copyOf(DEFS.keySet());

	private EraFour() {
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

	/** Is this suit made of nanites? Every Era IV suit but the Mk XVI Extremis, which is real plates with integrity (docs/EXTREMIS_PLAN.md). */
	public static boolean nano(String suitId) {
		return is(suitId) && !EXTREMIS.equals(suitId);
	}

	/** The armour set to draw (itself for everything that is not an Era IV suit). */
	public static String look(String setOrSuitId) {
		Def d = def(setOrSuitId);
		return d == null ? setOrSuitId : d.look();
	}
}
