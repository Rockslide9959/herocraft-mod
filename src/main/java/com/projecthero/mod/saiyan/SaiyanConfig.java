package com.projecthero.mod.saiyan;

/**
 * v0.18.2 Saiyan forms: every number of the Saiyan core. Times in ticks. Each form's Power %, entry Ki and drain are in
 * {@link SaiyanForm}; the moves' numbers live in {@code saiyan.kit.SaiyanKitConfig}. The whole spec: {@code docs/SAIYAN_DESIGN.md}.
 */
public final class SaiyanConfig {
	private static final int S = 20;
	private static final int MIN = 60 * S;

	// ---------------------------------------------------------------- the body
	public static final double HEALTH_BONUS = 20.0;
	public static final double SPEED_BONUS = 0.30;
	public static final double MELEE_BONUS = 7.0;
	public static final double ATTACK_SPEED_BONUS = 0.30;
	public static final double KNOCKBACK_RESIST = 0.30;
	/** Vanilla 0.42 jumps 1.25 blocks; 0.56 jumps 2.1. */
	public static final double JUMP_BONUS = 0.14;
	/** On vanilla's 3: no fall damage under 20 blocks. */
	public static final double SAFE_FALL_BONUS = 17.0;
	/** Regeneration I: 1 HP every 50 ticks (paused under any Kaioken). */
	public static final float REGEN_AMOUNT = 1.0f;
	public static final int REGEN_INTERVAL = 50;
	/** Hunger drains 25% faster (not in Full Power Super Saiyan). */
	public static final float HUNGER_MULT = 1.25f;

	// ---------------------------------------------------------------- Ki
	/** Before Zenkai's bonus. */
	public static final float KI_MAX = 200f;
	public static final float KI_REGEN = 2f;
	/** V held: Ki a second, stepping up every {@link #CHARGE_STEP}. */
	public static final float[] CHARGE_RATE = { 5f, 10f, 15f };
	public static final int CHARGE_STEP = 30;
	public static final float HUNGER_KI = 2f;
	public static final float HUNGER_FINISH_KI = 4f;
	/** While transformed, Battle Hunger pays at most once in this long: every hit paying would outrun any form's drain. */
	public static final int HUNGER_FORM_GAP = 2 * S;

	// ---------------------------------------------------------------- forms
	public static final int EXHAUSTED = 15 * S;
	public static final int ENTRY_INVULNERABLE = S;
	public static final int ENTRY_INVULNERABLE_GAP = 10 * S;
	public static final double ENTRY_SHOCK_RADIUS = 4.0;
	/** Extra Ki for each unmastered form the wheel skips, on top of the climb's own price. */
	public static final float SKIP_KI = 20f;
	/** Kaioken's burn stops here and never kills. */
	public static final float BURN_FLOOR = 2f;
	public static final int BURN_EVERY = 10;
	/** How long the transformation burst plays (the client's animation). */
	public static final int TRANSFORM_BURST_TICKS = 16;
	public static final double[] KAIOKEN_SPEED = { 0.10, 0.20, 0.30 };
	public static final double SSJ_KNOCKBACK_RESIST = 0.50;
	public static final double SSJ3_FLIGHT = 0.80;
	public static final double SSJ4_ARMOR = 8.0;
	public static final int SSJ4_HEAL_EVERY = 2 * S;
	public static final double SSJ4_HEAL_RANGE = 4.0;
	public static final int SSG_HEAL_EVERY = 3 * S;
	public static final double SSG_HIDE_RANGE = 16.0;
	public static final double SSG_ARMOR_IGNORE = 0.40;
	public static final float SSB_COST = 0.70f;
	public static final float SSBK_COOLDOWN = 0.60f;
	public static final float SSBK_TAKEN = 1.20f;
	public static final float SSJ2_CRIT = 0.15f;
	public static final int SSJ2_CHAIN = 3;
	public static final double SSJ2_CHAIN_RANGE = 4.0;
	public static final float SSJ2_CHAIN_SHARE = 0.40f;

	// ---------------------------------------------------------------- unlocks
	public static final float SSJ_UNLOCK_HEALTH = 0.25f;
	public static final double SSJ_LOSS_RANGE = 16.0;
	public static final float AWAKEN_KI = 100f;
	public static final long FULL_POWER_TICKS = 30L * MIN;
	public static final long SSJ3_TICKS = 15L * MIN;
	public static final long SSB_TICKS = 5L * MIN;
	public static final double WITHER_RANGE = 64.0;
	public static final int MASTERED_DODGES = 100;
	public static final float UI_HEALTH = 0.30f;
	public static final int RITUAL_TICKS = 5 * S;
	public static final double RITUAL_RANGE = 6.0;

	// ---------------------------------------------------------------- Zenkai
	public static final float ZENKAI_HEALTH = 0.10f;
	public static final int ZENKAI_STEP = 5;
	public static final int ZENKAI_MAX = 100;
	public static final int ZENKAI_COOLDOWN = 10 * MIN;
	/** This long without a blow either way and the fight is over. */
	public static final int COMBAT_OVER = 10 * S;

	// ---------------------------------------------------------------- a stronger enemy (the Ultra Instinct trial)
	public static final float STRONG_HEALTH_RATIO = 1.5f;
	public static final int STRONG_WINDOW = 10 * S;

	// ---------------------------------------------------------------- the tail and the Great Ape
	public static final float TAIL_CUT_DAMAGE = 10f;
	public static final int TAIL_REGROW = 24000;
	public static final int MOON_LOOK = 3 * S;
	public static final int MOON_RESIST = 5 * MIN;
	public static final double APE_ARMOR = 10.0;
	public static final int APE_TICKS = 60 * S;
	public static final int APE_COOLDOWN = 5 * MIN;
	public static final int GOLDEN_APE_TICKS = 45 * S;
	public static final int GOLDEN_APE_COOLDOWN = 10 * MIN;

	// ---------------------------------------------------------------- flight
	public static final float KI_FLIGHT = 1f;
	/** Directional flight, blocks a second. */
	public static final double FLIGHT_CRUISE_BPS = 18.0;
	public static final double FLIGHT_SPRINT_BPS = 36.0;
	public static final double FLIGHT_MAX_BPS = 55.0;
	public static final int FLIGHT_TOGGLE_COOLDOWN = 10;
	public static final int FLIGHT_LIFTOFF_GRACE = 10;

	/** How often the server re-sends the Ki bar while it only ticks (everything else goes at once). */
	public static final int SYNC_INTERVAL = 5;
	/** ...and the mastery clocks, when the bar itself isn't moving. */
	public static final int SLOW_SYNC_INTERVAL = 100;

	private SaiyanConfig() {
	}
}
