package com.projecthero.mod.doomarmour;

/**
 * v0.18.11: the numbers of Doom's Armour in one place (see {@code docs/DOOM_ARMOUR_DESIGN.md}). Ticks unless named otherwise;
 * damage in health points.
 */
public final class DoomArmourConfig {
	private DoomArmourConfig() {
	}

	// ---- the armour
	public static final int SUIT_UP_TICKS = 80, QUICK_UP_TICKS = 24, SUIT_DOWN_TICKS = 30;
	/** Hit within this long: the armour comes on the quick way. */
	public static final int QUICK_AFTER_HIT = 100;
	/** V held this long puts the armour on or off. */
	public static final int HOLD_V = 12;
	public static final double HEALTH = 20.0, MELEE = 8.0;
	/** The share of a hit still taken: each mode has a soft side. */
	public static final float TECH_NORMAL = 0.2f, TECH_MAGIC = 0.5f, SORCERY_MAGIC = 0.2f, SORCERY_NORMAL = 0.4f;
	public static final int FLIGHT_TOGGLE_COOLDOWN = 8;

	// ---- the bars (a refill step every REFILL_EVERY ticks)
	public static final float BAR_MAX = 100f, BAR_AFTER_DEATH = 50f;
	public static final int REFILL_EVERY = 5;
	public static final float REFILL_USED = 1f, REFILL_RESTING = 2f;
	public static final int BURNOUT = 120;

	// ---- ranks
	public static final int MAX_RANK = 4, RANK_2099 = 2, RANK_SORCERER = 3, RANK_GOD = 4;
	public static final float GOD_DAMAGE = 1.2f;

	// ---- Tech
	public static final int BEAM_CHARGE = 8, BEAM_EVERY = 4, BEAM_COOLDOWN = 40;
	public static final float BEAM_DAMAGE = 4f, BEAM_COST = 2f; // cost: every REFILL_EVERY ticks
	public static final double BEAM_RANGE = 40.0;
	public static final float FIELD_SOAK = 40f, FIELD_COST = 25f;
	public static final int FIELD_TICKS = 160, FIELD_COOLDOWN = 320;
	public static final int MISSILES = 8, MISSILE_MARKS = 4, MISSILE_PER_TARGET = 4, MISSILE_FLIGHT = 24, MISSILE_GAP = 3, MISSILE_COOLDOWN = 200;
	public static final float MISSILE_DAMAGE = 10f, MISSILE_COST = 30f;
	public static final double MISSILE_RANGE = 32.0;
	public static final int GRAB_HOLD = 40, GRAB_COOLDOWN = 180;
	public static final float GRAB_SHOCK = 7f, GRAB_THROW = 10f, GRAB_COST = 20f;
	public static final double GRAB_RANGE = 8.0;
	public static final int ORBITAL_WARN = 24, ORBITAL_COOLDOWN = 500;
	public static final float ORBITAL_DAMAGE = 45f, ORBITAL_COST = 45f;
	public static final double ORBITAL_RANGE = 40.0, ORBITAL_HALF_LENGTH = 12.0, ORBITAL_HALF_WIDTH = 2.5;
	public static final int REPULSE_WIND = 6, REPULSE_COOLDOWN = 160;
	public static final float REPULSE_DAMAGE = 20f, REPULSE_COST = 15f;
	public static final double REPULSE_RADIUS = 7.0;

	// ---- Sorcery
	public static final int BOLTS = 3, BOLT_GAP = 3, BOLT_COOLDOWN = 30;
	public static final float BOLT_DAMAGE = 8f, BOLT_COST = 9f;
	public static final double BOLT_RANGE = 32.0, BOLT_SPEED = 1.1, BOLT_HOMING = 0.22;
	public static final int BIND_WARN = 10, BIND_MOBS = 80, BIND_PLAYERS = 30, BIND_BOSSES = 40, BIND_COOLDOWN = 240;
	public static final float BIND_DAMAGE = 12f, BIND_COST = 20f;
	public static final double BIND_RADIUS = 3.5, BIND_RANGE = 24.0;
	public static final int CLONES = 2, CLONE_LIFE = 240, CLONE_SHOT_EVERY = 40, CLONE_COOLDOWN = 600;
	public static final float CLONE_BOLT = 5f, CLONE_POP = 8f, CLONE_COST = 35f;
	public static final double CLONE_POP_RADIUS = 2.5, CLONE_TAUNT = 14.0;
	public static final int IMPS = 3, IMP_LIFE = 400, IMP_COOLDOWN = 600;
	public static final float IMP_DAMAGE = 6f, IMP_COST = 30f;
	public static final int TELEPORT_COOLDOWN = 40;
	public static final float TELEPORT_COST = 10f;
	public static final double TELEPORT_RANGE = 16.0;
	public static final int BANDS_WARN = 10, BANDS_MOBS = 40, BANDS_PLAYERS = 20, BANDS_COOLDOWN = 200;
	public static final float BANDS_DAMAGE = 14f, BANDS_COST = 20f;
	public static final double BANDS_RANGE = 24.0;
	public static final int HEX_WARN = 10, HEX_GAP = 10, HEX_COOLDOWN = 280;
	public static final float HEX_DAMAGE = 16f, HEX_COST = 30f;

	// ---- Doom's Legion
	public static final float LEGION_COST = 60f, LEGION_BURST = 30f, JUDGEMENT = 45f;
	public static final int LEGION_OPEN = 20, LEGION_LIFE = 600, LEGION_COOLDOWN = 3000, LEGION_BOTS = 4, LEGION_BOTS_GOD = 6;
	public static final double LEGION_RADIUS = 8.0, JUDGEMENT_RADIUS = 12.0;
}
