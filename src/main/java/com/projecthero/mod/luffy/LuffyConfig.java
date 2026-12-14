package com.projecthero.mod.luffy;

/** v0.18.7 Luffy: every number for the body, stamina, the unlocks and the water rules (the moves' numbers are in {@link LuffyMoves}). */
public final class LuffyConfig {
	private LuffyConfig() {
	}

	// ---- stamina
	public static final float STAMINA_MAX = 100f;
	/** A second, resting: no move for {@link #REST_DELAY} ticks and in Base. */
	public static final float REST_REGEN = 4f;
	/** A second in Base while fighting (a move in the last {@link #REST_DELAY} ticks). */
	public static final float BASE_REGEN = 1f;
	public static final int REST_DELAY = 60;
	/** One piece of meat. */
	public static final float MEAT_STAMINA = 30f;
	/** Armament Haki on: a second. */
	public static final float ARMAMENT_DRAIN = 0.5f;
	/** Observation Haki on: a second. */
	public static final float OBSERVATION_DRAIN = 0.5f;
	/** Entering Gear 4 / Gear 5 needs this much. */
	public static final float GEAR4_ENTRY = 30f;
	public static final float GEAR5_ENTRY = 40f;

	// ---- damage
	/** The per-hit cap (v0.18.7: the top of the A-tier ultimates). */
	public static final float MAX_HIT = 60f;
	/** v0.18.7 rework: Gear 5 is the lower S tier and never past 60 either. */
	public static final float MAX_HIT_GEAR5 = 60f;
	/** Tankman's Cannonball Release: what Absorb stored, at least / at most this (an ultimate). */
	public static final float RELEASE_MIN = 28f;
	public static final float RELEASE_MAX = 50f;
	/** Armament Haki: harder hits. */
	public static final float ARMAMENT_MULT = 1.2f;
	/** Armament Haki: this share of the hit ignores armour (dealt as magic). */
	public static final float ARMAMENT_PIERCE = 0.3f;
	/** Gear 4 Tankman: his taken factor times (1 - this), in the same one cut. */
	public static final float TANK_CUT = 0.3f;
	/** Observation Haki: chance to dodge a mob or player's hit / arrow. */
	public static final float OBSERVATION_DODGE = 0.25f;
	/** Tankman's Absorb: the most damage it can store. */
	public static final float ABSORB_MAX = 120f;

	// ---- unlocks
	/** Gear 3 is ready after this many Gear 2 moves. */
	public static final int GEAR3_USES = 100;
	/** Gear 4 is ready after this many Gear 3 moves. */
	public static final int GEAR4_USES = 60;
	/** Gear 4 knocked to this share of max health or below (or a killing blow): the awakening. */
	public static final float AWAKEN_HEALTH = 0.2f;

	// ---- lockouts
	/** After Gear 4: shrunk and powerless. */
	public static final int GEAR4_LOCKOUT = 30 * 20;
	/** After Gear 5: exhausted. */
	public static final int GEAR5_LOCKOUT = 60 * 20;
	/** The shrunk body's scale change. */
	public static final double SHRUNK_SCALE = -0.45;
	/** Changing Gear: at most once a this many ticks. */
	public static final int GEAR_SWITCH_COOLDOWN = 10;

	// ---- water
	/** Waist-deep water: moves cost this much more. */
	public static final float WADING_COST = 1.5f;
	/** Fully underwater: sinking speed (blocks a tick, at least). */
	public static final double SINK = 0.06;

	// ---- Conqueror's Haki (hold V in Gear 5)
	public static final double CONQUEROR_RADIUS = 24.0;
	/** Mobs at or below this max health faint (die). */
	public static final float CONQUEROR_WEAK = 30f;
	public static final int CONQUEROR_BOSS_STUN = 40;
	public static final int CONQUEROR_COOLDOWN = 90 * 20;
	public static final int CONQUEROR_HOLD = 12;

	public static final int SYNC_INTERVAL = 5;
}
