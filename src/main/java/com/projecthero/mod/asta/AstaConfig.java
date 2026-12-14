package com.projecthero.mod.asta;

/** v0.18.7 Asta's numbers (see {@code docs/ASTA_DESIGN.md}). Damage bands match Thor: normal 22-30, big 45-60, Devil Union supers 70-100. */
public final class AstaConfig {
	private AstaConfig() {
	}

	// ---------------------------------------------------------------- body
	/** Extra max health (like the other tough fighters). */
	public static final double HEALTH_BONUS = 20.0;
	public static final double SPEED_BONUS = 0.15;
	/** evolved Black Form (two wings) moves faster still. */
	public static final double FULL_SPEED_BONUS = 0.15;
	/** In a Black form, magic hits are cut a further 50% (one combined factor with the 60%: 0.4 x 0.5 = 0.2). */
	public static final float BLACK_MAGIC_FACTOR = 0.5f;
	/** v0.18.7 (user, 2026-12-14): A tier, the share of a hit that lands in Base and both Black forms (60% less). */
	public static final float TAKEN_FACTOR = 0.4f;
	/** Devil Union is "lower S": 70% less. */
	public static final float UNION_TAKEN_FACTOR = 0.3f;
	/** The evolved two-wing Black Form's stronger anti-magic: magic hits are cut a further 62.5% (0.4 x 0.375 = 0.15 taken). */
	public static final float EVOLVED_MAGIC_FACTOR = 0.375f;

	// ---------------------------------------------------------------- stamina
	public static final float STAMINA_MAX = 100f;
	/** A second, out of a move. */
	public static final float STAMINA_REGEN = 9f;
	public static final float PARTIAL_DRAIN = 1.5f;
	public static final float FULL_DRAIN = 3.0f;
	/** Anti-magic flight a second. */
	public static final float FLIGHT_DRAIN = 1.0f;

	// ---------------------------------------------------------------- training
	public static final int MASTERY_MAX = 1000;
	public static final int PARTIAL_MASTERY = 150;
	public static final int KATANA_MASTERY = 300;
	public static final int FULL_MASTERY = 450;
	/** The Inner Devil fight opens here (pick Devil Union on the wheel). */
	public static final int DEVIL_MASTERY = 700;
	/** Per move that lands on something (x2 on a boss), per successful parry. */
	public static final int MASTERY_HIT = 1;
	public static final int MASTERY_BOSS_HIT = 2;
	public static final int MASTERY_PARRY = 5;
	/** At most one training gain every this many ticks per player (no farming a wall of zombies). */
	public static final int MASTERY_GAP = 5;

	// ---------------------------------------------------------------- Devil Union
	public static final int UNION_TICKS = 30 * 20;
	public static final int UNION_COOLDOWN = 180 * 20;
	/** After losing the Inner Devil fight. */
	public static final int HEART_RETRY = 5 * 60 * 20;

	// ---------------------------------------------------------------- damage
	public static final float CAP = 60f;
	public static final float UNION_SUPER_CAP = 100f;
	/** Demon-Dweller's stored magic. */
	public static final float STORED_MAX = 60f;
	/** The share of a magic hit Demon-Dweller soaks up into {@code stored}. */
	public static final float DWELLER_SOAK = 0.5f;

	public static final float COMBO_1 = 22f, COMBO_2 = 24f, COMBO_3 = 28f;
	public static final float THRUST = 30f;
	public static final float SLASH = 26f;
	public static final float RETURN_BASE = 24f;
	public static final float TOSS = 26f;
	public static final float SMASH = 28f;
	public static final float CLEAVE = 50f;
	public static final float RUSH = 24f;
	public static final float BLINK_STRIKE = 48f;
	/** Devil Union supers (before the form multiplier is ignored; these are flat). */
	public static final float DIVIDER = 95f;
	public static final float ANNIHILATION = 32f;
	public static final float DEVIL_FLASH = 80f;

	// ---------------------------------------------------------------- stamina costs
	public static final float COST_COMBO = 3f, COST_THRUST = 10f, COST_SLASH = 12f, COST_RETURN = 8f, COST_TOSS = 14f, COST_LEAP = 8f,
			COST_DODGE = 8f, COST_PARRY = 6f, COST_SMASH = 18f, COST_CLEANSE = 12f, COST_CLEAVE = 30f, COST_RUSH = 35f, COST_BLINK = 25f;

	// ---------------------------------------------------------------- cooldowns (ticks; the sword scales them)
	public static final int CD_COMBO = 6, CD_THRUST = 40, CD_SLASH = 30, CD_RETURN = 60, CD_TOSS = 70, CD_LEAP = 30, CD_DODGE = 30,
			CD_PARRY = 25, CD_SMASH = 80, CD_SWITCH = 10, CD_CLEANSE = 200, CD_CLEAVE = 200, CD_RUSH = 300, CD_BLINK = 240;
	public static final int PARRY_WINDOW = 10;
	/** Hold G / hold Z: how long (ticks) a hold takes to count. */
	public static final int HOLD_TICKS = 6;
}
