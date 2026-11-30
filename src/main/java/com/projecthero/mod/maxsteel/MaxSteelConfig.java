package com.projecthero.mod.maxsteel;

/**
 * Every tunable number for the Max Steel Hero-Tier power in one place, so nothing is a magic literal
 * buried in a handler. Grouped by system. All energy figures are in T.U.R.B.O. Energy units (the pool
 * is {@link #MAX_TURBO_ENERGY}); all durations are in ticks (20/sec) unless the field name says
 * otherwise.
 *
 * <p>Sourced from {@code MAX_STEEL_POWER_SPEC.md} and the user's build brief. Where the two disagree
 * the build brief wins (it is the direct instruction) and the difference is noted on the field.
 */
public final class MaxSteelConfig {
	private MaxSteelConfig() {
	}

	// ---------------- v0.17.7 City tier ----------------

	/**
	 * v0.17.7 City tier (melee 11-14, abilities 11-15, top hits up to 30): no single hit from a suited Max Steel lands for more
	 * than this, whatever stacks on it (a held weapon plus the melee bonuses, a crit, a charge). Enforced in
	 * {@link MaxSteelDamage}; boss caps still apply on top.
	 */
	public static final float MAX_HIT = 30f; // v0.17.7: was PowerRank.CITY.ultimateMax (tiers removed; the user rebalances powers one by one)

	// ---------------- T.U.R.B.O. Energy ----------------

	/** v0.6.20: lowered from 500 to 250 -- with the Turbo Modes no longer time-capped, the pool size is
	 *  the real limiter on how long a mode can stay up, and 500 made that effectively unlimited. */
	public static final float MAX_TURBO_ENERGY = 250f;
	/**
	 * Regen per second while not draining a specialised mode and out of combat. v0.9.2: 10% slower (was 20).
	 * v0.14.4: 18 -> 10 ("Turbo charges too quickly") -- back to the original pace relative to the pool, a full
	 * refill in 25 s (v0.6.7: 4/s on a 100 pool; v0.6.17: 20/s on 500). v0.6.20 halved the pool to 250 without
	 * halving the regen, which quietly doubled how fast it refilled. Also runs in Normal form now.
	 */
	public static final float OUT_OF_COMBAT_REGEN_PER_SEC = 10f;
	/** Regen per second while "in combat" (hurt or dealt damage recently). v0.9.2: 10 -> 9. v0.14.4: 9 -> 5 (half the out-of-combat rate, as always). */
	public static final float COMBAT_REGEN_PER_SEC = 5f;
	/** Ticks a hit (given or taken) keeps the player "in combat" for regen purposes. */
	public static final int COMBAT_WINDOW_TICKS = 100;
	/** No regen at all for this long after a high-cost ability. */
	public static final int HIGH_COST_REGEN_DELAY_TICKS = 20;
	/** A spend at or above this fraction of the pool counts as "high cost" and trips the regen delay. */
	public static final float HIGH_COST_FRACTION = 0.15f;
	/**
	 * v0.9.2: an overload (spending the pool to 0 mid-mode) now locks the specialised modes and every
	 * ability until natural regen brings T.U.R.B.O. Energy back up to this level -- not a fixed timer.
	 */
	public static final float OVERLOAD_RECOVER_ENERGY = 150f;
	/** HUD bar flashes below this. */
	public static final float LOW_ENERGY_WARN = 50f;

	// ---------------- emergency totem revive (v0.6.17) ----------------

	/** T.U.R.B.O. Energy spent when the suit auto-revives a downed, unsuited Max Steel. */
	public static final float TOTEM_REVIVE_COST = 150f;
	/** Cooldown on the auto-revive: 20 minutes. */
	public static final int TOTEM_REVIVE_COOLDOWN_TICKS = 20 * 60 * 20;

	// ---------------- transformation ----------------

	/** Normal suit-up / suit-down duration. */
	/** v0.14.2: 25 -> 40 so the pixel-by-pixel nanotech build (and retract) has time to read. */
	public static final int TRANSFORM_TICKS = 40; // 2 s
	/** First-ever bonding cut-scene duration. */
	public static final int FIRST_BOND_TICKS = 80; // ~4 s
	/** Hold Ability 1 this long while unsuited to transform without attacking. */
	public static final int HOLD_TO_SUIT_UP_TICKS = 20;
	/** Hold Ability 1 this long while suited + out of combat to suit down. */
	public static final int HOLD_TO_SUIT_DOWN_TICKS = 30;
	/** Short reconfiguration flourish when switching directly between specialised modes. */
	public static final int MODE_SWAP_TICKS = 8;

	// ---------------- base mode passives ----------------

	/** v0.17.7 City tier: 4 -> 10, a bare fist hits for 11 (Strength Mode adds {@link #STRENGTH_MELEE_BONUS} for 14). */
	public static final float BASE_MELEE_BONUS = 10f;
	public static final float BASE_KNOCKBACK_RESIST = 0.25f;
	/** v0.9.2: removed -- Base Mode no longer has a flat incoming-damage reduction, only the suit's
	 *  raw (diamond-tier) armour. Kept as 0 so anything still referencing it is a no-op. */
	public static final float BASE_DAMAGE_REDUCTION = 0f;
	public static final float BASE_FALL_DAMAGE_REDUCTION = 0.50f;
	public static final float BASE_JUMP_BONUS = 0.20f;
	/** Seconds of held breath before normal air depletion begins. */
	public static final int BASE_AIR_SECONDS = 45;

	// ---------------- Ability 1: Turbo Blast ----------------

	/** v0.14.2: 10 -> 15 per tap. v0.17.7 City tier: 15 -> 12 (it has a 0.45 s recharge). */
	public static final float BLAST_DAMAGE = 12f;
	public static final float BLAST_COST = 4f;
	public static final int BLAST_COOLDOWN_TICKS = 9; // 0.45 s
	/** v0.14.2: a 2 s charge in three stages (see {@link #BLAST_STAGES}); held this long it is fully charged. */
	public static final int BLAST_MAX_CHARGE_TICKS = 40;
	/** Held shorter than this it is a tap, not a charge. */
	public static final int BLAST_TAP_TICKS = 6;
	/** Charge stages -- each one crossed plays a rising cue and grows the orb in the hand (fractions of a full charge). */
	public static final float[] BLAST_STAGES = { 0.34f, 0.67f, 1.0f };
	/** v0.14.2: 22 -> 34 at a full charge (damage climbs from {@link #BLAST_DAMAGE} with the charge). */
	/** v0.17.7 City tier: 34 -> 22 (the charge lifts it past the ability range; the burst is half: 11). */
	public static final float CHARGED_BLAST_MAX_DAMAGE = 22f;
	public static final float CHARGED_BLAST_MAX_COST = 16f;
	/** v0.14.2: 2.5 -> 3.5; a full charge detonates for half its damage on everything around the hit. */
	public static final double CHARGED_BLAST_BURST_RADIUS = 3.5;
	/**
	 * v0.9.4: 4.0 blocks/tick and now held <b>constant</b> the whole flight (the entity re-asserts it
	 * every tick, and inertia/acceleration are neutralised) -- an arrow leaves a bow at ~3.0 and only
	 * slows from there, so a flat 4.0 is unmistakably a fast bolt. (v0.9.3 tried 3.5 with the vanilla
	 * accelerate-from-slow model, which still read as sluggish off the muzzle.)
	 */
	public static final float BLAST_PROJECTILE_SPEED = 4.0f;
	public static final double BLAST_RANGE = 64.0;
	/**
	 * v0.9.2: Turbo Blast is now a real flying projectile ({@code TurboBoltEntity}) rather than an
	 * instant hitscan. This is its (square) hitbox size in blocks at a tap; a full charge inflates it.
	 * "Slightly bigger than a snowball, and thicker" -- the visual bolt trail is scaled to match.
	 */
	public static final float BLAST_PROJECTILE_SIZE = 0.55f;
	public static final float CHARGED_BLAST_PROJECTILE_SIZE = 0.9f;
	/** Ticks the bolt lives before fizzling if it hits nothing (~{@link #BLAST_RANGE} / speed + margin). */
	public static final int BLAST_PROJECTILE_LIFE_TICKS = 18;

	// ---------------- Ability 2: Turbo Strength ----------------

	public static final float STRENGTH_ACTIVATION_COST = 12f;
	public static final float STRENGTH_DRAIN_PER_SEC = 2f;
	/** v0.9.2: +4 on top of the +4 Base Mode bonus -> +8 total unarmed melee in Strength Mode (was +10 -> +14). */
	/** v0.17.7 City tier: 4 -> 3 on top of the Base 10 -- a bare fist in Strength Mode hits for 14, the top of the City melee range. */
	public static final float STRENGTH_MELEE_BONUS = 3f;
	public static final float STRENGTH_KNOCKBACK_DEALT_BONUS = 0.50f;
	public static final float STRENGTH_KNOCKBACK_RESIST_BONUS = 0.40f;
	/**
	 * v0.9.2: Strength Mode's defence is now a real <b>Resistance I</b> effect plus a shield block --
	 * crouch and you brace, taking only {@code 1 - STRENGTH_SHIELD_BLOCK} of incoming damage. The old
	 * flat 35% reduction in the damage hook is gone.
	 */
	public static final float STRENGTH_SHIELD_BLOCK = 0.50f;
	/** Slam attack (press the Strength Mode key again while in Strength Mode). */
	public static final float STRENGTH_SLAM_DAMAGE = 15f;
	public static final double STRENGTH_SLAM_RADIUS = 5.0;
	public static final float STRENGTH_SLAM_COST = 10f;
	public static final int STRENGTH_SLAM_COOLDOWN_TICKS = 60; // 3 s
	/** v0.6.21: Strength Mode is heavy -- the player moves 20% slower (was 15%). */
	public static final float STRENGTH_SPRINT_PENALTY = 0.20f;
	/** v0.6.21: and swings 20% slower while in Strength Mode. */
	public static final float STRENGTH_ATTACK_SPEED_PENALTY = 0.20f;
	/** v0.17.7 City tier: 8 -> 11 (the extra hit on the punched target). */
	public static final float HEAVY_PUNCH_BONUS_DAMAGE = 11f;
	/** v0.17.7 City tier: the shockwave on everything else around it (was half the bonus, 4). */
	public static final float HEAVY_PUNCH_SHOCKWAVE_DAMAGE = 11f;
	public static final double HEAVY_PUNCH_SHOCKWAVE_RADIUS = 3.0;
	public static final int HEAVY_PUNCH_COOLDOWN_TICKS = 80; // 4 s

	// ---------------- Ability 3: Turbo Speed ----------------

	public static final float SPEED_ACTIVATION_COST = 10f;
	public static final float SPEED_DRAIN_PER_SEC = 2.5f;
	public static final double SPEED_GROUND_SPEED = 0.42; // blocks/tick target
	public static final float SPEED_FALL_DAMAGE_REDUCTION = 0.60f;
	public static final double TURBO_DASH_DISTANCE = 6.0;
	/** v0.17.7 City tier: 8 -> 12. */
	public static final float TURBO_DASH_DAMAGE = 12f;
	public static final float TURBO_DASH_COST = 6f;
	public static final int TURBO_DASH_COOLDOWN_TICKS = 30; // 1.5 s

	// ---------------- Ability 4: Turbo Flight ----------------

	public static final float FLIGHT_ACTIVATION_COST = 8f;
	public static final float FLIGHT_HOVER_DRAIN_PER_SEC = 1.5f;
	public static final float FLIGHT_NORMAL_DRAIN_PER_SEC = 2f;
	public static final float FLIGHT_BOOST_DRAIN_PER_SEC = 4f;
	/** Fall-damage grace after flight ends. */
	public static final int FLIGHT_LANDING_GRACE_TICKS = 40;

	// ---------------- Ability 5: Turbo Stealth ----------------

	public static final float STEALTH_ACTIVATION_COST = 15f;
	public static final float STEALTH_DRAIN_PER_SEC = 2.5f;
	public static final int STEALTH_COOLDOWN_TICKS = 240; // 12 s
	/** A single hit above this raw amount breaks stealth. */
	public static final float STEALTH_BREAK_DAMAGE = 6f;

	// ---------------- Ability 6: Turbo Cannon ----------------

	/**
	 * v0.14.2 rework: the Turbo Cannon is an arm cannon, not a living-projectile dash. Hold to form the cannon and
	 * charge (it locks onto the enemy nearest the crosshair), release to fire a piercing T.U.R.B.O. beam at the lock
	 * (or straight down the crosshair). Damage and cost climb with the charge; the beam hits everything along it and
	 * detonates where it stops. No terrain damage.
	 */
	public static final int CANNON_MAX_CHARGE_TICKS = 60; // 3 s
	/** Released sooner than this the cannon just powers down again -- no shot, no cost. */
	public static final int CANNON_MIN_CHARGE_TICKS = 8;
	/** Held this long past a full charge, it fires on its own. */
	public static final int CANNON_OVERHOLD_TICKS = 30;
	public static final float CANNON_MIN_COST = 18f;
	public static final float CANNON_FULL_COST = 60f;
	/** v0.17.7 City tier: 16-45 -> 15-28 (its biggest hit: a full 3 s charge sits just under {@link #MAX_HIT}). */
	public static final float CANNON_MIN_DAMAGE = 15f;
	public static final float CANNON_FULL_DAMAGE = 28f;
	/** Fraction of the beam damage dealt to everything caught in the detonation at its end. */
	public static final float CANNON_AOE_FRACTION = 0.45f;
	/** v0.17.7 City tier: the detonation never hits for less than this (the ability floor). */
	public static final float CANNON_AOE_MIN_DAMAGE = 11f;
	public static final double CANNON_AOE_RADIUS_MIN = 2.5;
	public static final double CANNON_AOE_RADIUS_MAX = 5.0;
	public static final double CANNON_RANGE = 48.0;
	/** Beam half-width at the lowest / a full charge. */
	public static final double CANNON_BEAM_WIDTH_MIN = 0.45;
	public static final double CANNON_BEAM_WIDTH_MAX = 1.2;
	/** A target this close to the crosshair (degrees) is locked; a lock holds until it drifts past the keep cone. */
	public static final double CANNON_LOCK_CONE_DEGREES = 9.0;
	public static final double CANNON_LOCK_KEEP_DEGREES = 16.0;
	public static final int CANNON_COOLDOWN_TICKS = 160; // 8 s
	/** Recoil pushed back through the pilot at a full charge (blocks/tick); Strength Mode plants its feet instead. */
	public static final double CANNON_RECOIL = 0.7;

	// ---------------------------------------------------------------- v0.14.4 Strength Mode Resistance
	/**
	 * Turbo Strength Mode: Resistance I (amplifier 0) while in the mode -- back from v0.9.2 (v0.9.4 had dropped it for
	 * the crouch block alone). A short effect refreshed every tick it runs low, so it never outlives the mode.
	 */
	public static final int STRENGTH_RESISTANCE_AMPLIFIER = 0;
	public static final int STRENGTH_RESISTANCE_TICKS = 60;

	// ---------------------------------------------------------------- v0.17.7 revamp: the Turbo Mode wheel kit
	// Every number below is a PLACEHOLDER -- the user sets the damage. City tier: melee 11-14, abilities 11-15, top hit 30.
	/** Hold V this long (ticks) to open the Turbo Mode wheel; a shorter tap is the mode's utility move. */
	public static final int MODE_WHEEL_TICKS = 6;

	// mode switch costs / drains (Base is free)
	public static final float CANNON_MODE_ACTIVATION_COST = 14f;
	public static final float CANNON_MODE_DRAIN_PER_SEC = 2f;
	public static final float SPIKE_ACTIVATION_COST = 10f;
	public static final float SPIKE_DRAIN_PER_SEC = 2f;
	public static final float SCUBA_ACTIVATION_COST = 6f;
	public static final float SCUBA_DRAIN_PER_SEC = 1f;

	// Base
	public static final float COMBO_DAMAGE = 11f;
	public static final float COMBO_FINISHER_DAMAGE = 14f;
	public static final int COMBO_WINDOW_TICKS = 24;
	public static final int COMBO_STEP_COOLDOWN_TICKS = 6;
	public static final int COMBO_FINISHER_COOLDOWN_TICKS = 30;
	public static final float UPPERCUT_DAMAGE = 12f;
	public static final int UPPERCUT_COOLDOWN_TICKS = 80;
	public static final float UPPERCUT_COST = 6f;
	public static final float BASH_DAMAGE = 12f;
	public static final int BASH_COOLDOWN_TICKS = 60;
	public static final float BASH_COST = 5f;
	public static final int LEAP_COOLDOWN_TICKS = 30;
	public static final float LEAP_COST = 4f;
	public static final int SCAN_COOLDOWN_TICKS = 200;
	public static final int SCAN_TICKS = 160;
	public static final double SCAN_RADIUS = 32.0;

	// Strength
	public static final float HEAVY_PUNCH_COST = 8f;
	public static final float THROW_DAMAGE = 13f;
	public static final int THROW_COOLDOWN_TICKS = 100;
	public static final float THROW_COST = 8f;
	public static final float TACKLE_DAMAGE = 12f;
	public static final int TACKLE_COOLDOWN_TICKS = 60;
	public static final float TACKLE_COST = 6f;
	public static final int BRACE_TICKS = 80;
	public static final int BRACE_COOLDOWN_TICKS = 240;
	public static final float BRACE_DAMAGE_REDUCTION = 0.60f;

	// Speed
	public static final float FLURRY_HIT_DAMAGE = 4f;
	public static final int FLURRY_HITS = 5;
	public static final int FLURRY_COOLDOWN_TICKS = 80;
	public static final float FLURRY_COST = 8f;
	public static final float TORNADO_DAMAGE = 11f;
	public static final double TORNADO_RADIUS = 6.0;
	public static final int TORNADO_COOLDOWN_TICKS = 120;
	public static final float TORNADO_COST = 10f;
	public static final float SLIDE_DAMAGE = 11f;
	public static final int SLIDE_COOLDOWN_TICKS = 60;
	public static final float SLIDE_COST = 5f;
	public static final float SPEED_LOCK_EXTRA_DRAIN_PER_SEC = 2f;

	// Flight
	public static final float DIVE_DAMAGE = 14f;
	public static final double DIVE_RADIUS = 4.0;
	public static final int DIVE_COOLDOWN_TICKS = 100;
	public static final float DIVE_COST = 8f;
	public static final float WING_SLASH_DAMAGE = 12f;
	public static final int WING_SLASH_COOLDOWN_TICKS = 60;
	public static final float WING_SLASH_COST = 6f;
	public static final float BARRAGE_BOLT_DAMAGE = 5f;
	public static final int BARRAGE_BOLTS = 6;
	public static final int BARRAGE_COOLDOWN_TICKS = 120;
	public static final float BARRAGE_COST = 12f;
	public static final int AFTERBURNER_COOLDOWN_TICKS = 40;
	public static final float AFTERBURNER_COST = 5f;

	// Stealth
	public static final float BACKSTAB_DAMAGE = 12f;
	/** Backstab from cloak multiplies by this (still capped at {@link #MAX_HIT}). */
	public static final float BACKSTAB_CLOAK_MULTIPLIER = 2.0f;
	public static final int BACKSTAB_COOLDOWN_TICKS = 60;
	public static final float TAKEDOWN_DAMAGE = 6f;
	public static final int TAKEDOWN_STUN_TICKS = 60;
	public static final int TAKEDOWN_COOLDOWN_TICKS = 160;
	public static final float TAKEDOWN_COST = 8f;
	public static final int DECOY_TICKS = 160;
	public static final int DECOY_COOLDOWN_TICKS = 400;
	public static final float DECOY_COST = 12f;
	public static final double SHADOW_STEP_DISTANCE = 8.0;
	public static final int SHADOW_STEP_COOLDOWN_TICKS = 50;
	public static final float SHADOW_STEP_COST = 5f;

	// Cannon
	public static final float CANNON_SLAM_DAMAGE = 14f;
	public static final double CANNON_SLAM_RADIUS = 5.0;
	public static final int CANNON_SLAM_COOLDOWN_TICKS = 100;
	public static final float CANNON_SLAM_COST = 10f;
	public static final float CANNONBALL_MIN_DAMAGE = 14f;
	public static final float CANNONBALL_FULL_DAMAGE = 30f;
	public static final double CANNONBALL_RADIUS = 4.0;
	public static final int CANNONBALL_MAX_CHARGE_TICKS = 40;
	public static final int CANNONBALL_FLIGHT_TICKS = 24;
	public static final double CANNONBALL_SPEED = 2.2;
	public static final int CANNONBALL_COOLDOWN_TICKS = 200;
	public static final float CANNONBALL_MIN_COST = 15f;
	public static final float CANNONBALL_FULL_COST = 45f;
	public static final int RECOIL_HOP_COOLDOWN_TICKS = 40;
	public static final float RECOIL_HOP_COST = 4f;
	public static final int VENT_COOLDOWN_TICKS = 400;
	public static final double VENT_RADIUS = 4.0;

	// Spike
	public static final float LASH_DAMAGE = 12f;
	public static final double LASH_RANGE = 7.0;
	public static final int LASH_COOLDOWN_TICKS = 20;
	public static final float LASH_COST = 3f;
	public static final double GRAPPLE_RANGE = 20.0;
	public static final float GRAPPLE_DAMAGE = 6f;
	public static final int GRAPPLE_COOLDOWN_TICKS = 100;
	public static final float GRAPPLE_COST = 6f;
	public static final float BURST_DAMAGE = 13f;
	public static final double BURST_RADIUS = 4.0;
	public static final int BURST_COOLDOWN_TICKS = 120;
	public static final float BURST_COST = 10f;
	public static final double SWING_RANGE = 28.0;
	public static final int SWING_COOLDOWN_TICKS = 20;
	public static final float SWING_COST = 3f;
	public static final int SPIKE_GUARD_TICKS = 100;
	public static final int SPIKE_GUARD_COOLDOWN_TICKS = 300;
	public static final float SPIKE_GUARD_THORNS = 4f;

	// Scuba
	public static final float TORPEDO_DAMAGE = 12f;
	public static final int TORPEDO_COOLDOWN_TICKS = 60;
	public static final float TORPEDO_COST = 5f;
	public static final double SONAR_RADIUS = 32.0;
	public static final int SONAR_TICKS = 120;
	public static final int SONAR_COOLDOWN_TICKS = 200;
	public static final float SONAR_COST = 4f;
	public static final float VORTEX_TICK_DAMAGE = 3f;
	public static final double VORTEX_RADIUS = 4.0;
	public static final int VORTEX_TICKS = 60;
	public static final int VORTEX_COOLDOWN_TICKS = 200;
	public static final float VORTEX_COST = 10f;
	public static final int JET_SURGE_COOLDOWN_TICKS = 30;
	public static final float JET_SURGE_COST = 3f;
	public static final int PRESSURE_SEAL_TICKS = 400;
	public static final int PRESSURE_SEAL_COOLDOWN_TICKS = 900;
}
