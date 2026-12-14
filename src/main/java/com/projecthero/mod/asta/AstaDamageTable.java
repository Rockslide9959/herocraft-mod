package com.projecthero.mod.asta;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.7 rework (user: "both powers do way too much damage"): every Asta move's damage, per form, inside the user's A-tier bands.
 * <ul>
 *   <li>regular abilities 15-24</li>
 *   <li>area moves 11-18</li>
 *   <li>strong moves 22-28</li>
 *   <li>ultimates (the Z supers) 30-60</li>
 * </ul>
 * Devil Union is a lower S tier: its column may sit at the top of a band or a little above it ({@link Band#max}: +15%), never past 60.
 *
 * <p>The number in a row is the most one cast of that move can deal to one target ({@link Cast}): multi-hit moves split it between their
 * hits, and a target caught by two waves of the same cast still takes only the row's number. The sword nudges it (Demon-Slayer +10%,
 * the katana -10%) and Demon-Dweller's stored magic can top up a slash, always inside the band. There is no other multiplier.
 */
public final class AstaDamageTable {
	private static final float NA = Float.NaN;

	public enum Band {
		REGULAR(15f, 24f),
		AOE(11f, 18f),
		STRONG(22f, 28f),
		ULTIMATE(30f, 60f);

		public final float lo, hi;

		Band(float lo, float hi) {
			this.lo = lo;
			this.hi = hi;
		}

		/** The most one cast may deal in {@code form}: the band's top, Devil Union up to 15% over (never past 60). */
		public float max(AstaForm form) {
			return form == AstaForm.DEVIL_UNION ? Math.min(60f, (float) Math.floor(hi * 1.15f)) : hi;
		}

		public String key() {
			return "projecthero.asta.band." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** One move's numbers: Base, Black Form (one wing), Black Form evolved (two wings), Devil Union. NaN: that form has another move there. */
	public enum Row {
		COMBO_1("combo", Band.REGULAR, 15, 16, 17, 19),
		COMBO_2("combo", Band.REGULAR, 16, 17, 18, 20),
		COMBO_3("combo", Band.REGULAR, 18, 19, 21, 24),
		THRUST("thrust", Band.REGULAR, 18, 20, 21, 24),
		SLASH("slash", Band.REGULAR, 16, 18, 19, 22),
		RETURN("return", Band.STRONG, 22, 24, 25, 28),
		TOSS("toss", Band.REGULAR, 17, NA, NA, NA),
		SWORD_RAIN("toss", Band.AOE, NA, 15, 16, NA),
		SWORD_STORM("toss", Band.AOE, NA, NA, NA, 20),
		BLACK_DASH("dodge", Band.REGULAR, NA, 17, 18, NA),
		COUNTER("parry", Band.STRONG, 22, 23, 24, 27),
		GROUND_SMASH("smash", Band.AOE, 15, NA, NA, NA),
		METEORITE("smash", Band.STRONG, NA, 24, 25, 30),
		DEVIL_AURA("cleanse", Band.AOE, NA, NA, NA, 16),
		CLEAVE("cleave", Band.ULTIMATE, 36, NA, NA, NA),
		HURRICANE("cleave", Band.ULTIMATE, NA, 44, 48, NA),
		DIVIDER("cleave", Band.ULTIMATE, NA, NA, NA, 56),
		BULL_RUSH("rush", Band.ULTIMATE, 42, NA, NA, NA),
		METEOR_STORM("rush", Band.ULTIMATE, NA, 46, 50, NA),
		ANNIHILATION("rush", Band.ULTIMATE, NA, NA, NA, 60),
		BLINK_STRIKE("blink", Band.ULTIMATE, 38, 42, 46, NA),
		DEVIL_FLASH("blink", Band.ULTIMATE, NA, NA, NA, 58);

		public final String move;
		public final Band band;
		private final float[] total;

		Row(String move, Band band, float base, float black, float evolved, float union) {
			this.move = move;
			this.band = band;
			this.total = new float[] { base, black, evolved, union };
		}

		public boolean has(AstaForm f) {
			return !Float.isNaN(total[f.ordinal()]);
		}

		/** The most one cast deals one target in {@code f}, before the sword (NaN: not this form's move). */
		public float total(AstaForm f) {
			return total[f.ordinal()];
		}

		public String nameKey() {
			return "projecthero.asta.row." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** The sword's nudge, kept inside the band. */
	public static float swordFactor(AstaSword w) {
		return w == AstaSword.SLAYER ? 1.1f : w == AstaSword.KATANA ? 0.9f : 1.0f;
	}

	/**
	 * One use of a move: every hit of it on a target counts against {@link #cap}. Lives only as long as the move (its lambdas hold it);
	 * keyed by entity id, it never holds an entity or a world.
	 */
	public static final class Cast {
		public final Row row;
		public final AstaForm form;
		public final float cap;
		private final Map<Integer, Float> dealt = new HashMap<>();

		public Cast(Row row, AstaForm form, AstaSword sword, float bonus) {
			this.row = row;
			this.form = form;
			float base = row.has(form) ? row.total(form) : row.band.lo;
			this.cap = Math.min(row.band.max(form), base * swordFactor(sword) + Math.max(0f, bonus));
		}

		/** What is left of this cast for target {@code id}. */
		public float left(int id) {
			return Math.max(0f, cap - dealt.getOrDefault(id, 0f));
		}

		public void dealt(int id, float amount) {
			dealt.merge(id, amount, Float::sum);
		}

		public float dealtTo(int id) {
			return dealt.getOrDefault(id, 0f);
		}
	}

	private AstaDamageTable() {
	}

	public static Cast cast(net.minecraft.server.level.ServerPlayer player, Row row) {
		return new Cast(row, Asta.form(player), Asta.sword(player), 0f);
	}

	public static Cast cast(net.minecraft.server.level.ServerPlayer player, Row row, float bonus) {
		return new Cast(row, Asta.form(player), Asta.sword(player), bonus);
	}

	/** The lowest and highest number among the {@code band} rows {@code f} has (the form wheel's line), or null when it has none. */
	public static float[] range(AstaForm f, Band band) {
		float lo = Float.MAX_VALUE, hi = 0f;
		for (Row r : Row.values()) {
			if (r.band == band && r.has(f)) {
				lo = Math.min(lo, r.total(f));
				hi = Math.max(hi, r.total(f));
			}
		}
		return hi == 0f ? null : new float[] { lo, hi };
	}
}
