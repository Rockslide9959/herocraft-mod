package com.projecthero.mod.shangchi;

import com.projecthero.mod.supersoldier.SuperSoldierConfig;

/**
 * v0.18.11 Shang-Chi: every number of the power. What he is made of is the Super Soldier's (user: "Shang chi on base should be as powerful
 * as a super soldier"), read from {@link SuperSoldierConfig} so the two never drift apart; only how much of a hit he takes is his own
 * ({@link #RINGS_TAKEN}). The moves: the
 * martial artist's ({@code BASE_*}) next to the Super Soldier's, the rings' in the A-tier bands (regular 15-24, area 11-18, strong 22-28,
 * ultimate up to 60); ring punches are the full number with all ten on his arms and {@link #EMPTY_ARMS} of it with none.
 */
public final class ShangTable {
	public static final int S = 20;

	// what he is made of, rings or not
	public static final double HEALTH = SuperSoldierConfig.HEALTH_BONUS;
	/** Once the rings are his he takes this share of a hit; before that a plain Resistance I ({@link ShangChi#damageTaken}). */
	public static final float RINGS_TAKEN = 0.7f;
	public static final float EMPTY_ARMS = 0.55f;

	// ---- the martial artist's own moves (no rings): combo, chain punches, sweep, crescent kick, shoulder throw
	public static final float[] BASE_COMBO = { 5f, 6f, 8f, 10f };
	public static final float FLURRY = 2f, SWEEP = 8f, CRESCENT = 12f, TOSS = 15f;
	public static final double SWEEP_REACH = 3.4, CRESCENT_REACH = 3.8, TOSS_REACH = 3.8;
	public static final int FLURRY_GAP = 3, FLURRY_TICKS = 40, SWEEP_CD = 5 * S, CRESCENT_CD = 5 * S, TOSS_CD = 8 * S;
	// Iron Palm (held), Hundred Fists
	public static final float IRON_MIN = 8f, IRON_MAX = 22f, HUNDRED = 3f, HUNDRED_LAST = 20f;
	public static final int IRON_FULL = 26, IRON_CD = 12 * S, HUNDRED_HITS = 10, HUNDRED_GAP = 3, HUNDRED_CD = 90 * S;
	public static final double IRON_REACH = 4.6, HUNDRED_REACH = 4.2;
	// dash, flying kick, counter, guard
	public static final float BASE_DASH = 5f, FLYING = 12f, BASE_COUNTER = 14f, GUARD_CUT = 0.6f;
	public static final int FLYING_CD = 7 * S, GUARD_TICKS = 6 * S, GUARD_CD = 5 * S;

	// R: the combo (reach, damage per hit) and the ring shots
	public static final float[] COMBO = { 13f, 15f, 18f, 21f };
	public static final double COMBO_REACH = 3.6;
	public static final int COMBO_WINDOW = 26, COMBO_GAP = 6, COMBO_END = 16;
	public static final float BLAST = 14f;
	public static final int HOLD_TICKS = 7, SHOT_GAP = 3, SHOT_TICKS = 8;
	public static final float SHOT = 7f;
	public static final double SHOT_RANGE = 24.0;

	// Shift+R, G, Shift+G
	public static final float WHIP = 17f, THROW_OUT = 13f, THROW_BACK = 8f, GRAB = 24f;
	public static final double WHIP_REACH = 7.0, THROW_RANGE = 18.0, GRAB_RANGE = 20.0;
	public static final int WHIP_CD = 5 * S, THROW_CD = 7 * S, GRAB_CD = 8 * S;

	// held: the Whip Storm, the Ring Volley
	public static final float SPIN = 6f, VOLLEY = 8f;
	public static final double SPIN_REACH = 4.8, VOLLEY_RANGE = 28.0;
	public static final int SPIN_TICKS = 4 * S, SPIN_GAP = 8, SPIN_CD = 9 * S, VOLLEY_READY = 12, VOLLEY_GAP = 3, VOLLEY_CD = 11 * S;

	// Z tapped: the Ring Kick. Shift+Z held: the Twin Beams
	public static final float RING_KICK = 20f, BEAM = 4f;
	public static final double RING_KICK_REACH = 4.2, BEAM_RANGE = 28.0;
	public static final int RING_KICK_CD = 6 * S, BEAM_READY = 8, BEAM_TICKS = 3 * S, BEAM_GAP = 4, BEAM_CD = 20 * S;

	// Shift+C, held: five rings lodge in one creature and burst
	public static final float SLAM = 19f, BURST = 28f, BURST_NEAR = 8f;
	public static final double SLAM_REACH = 5.5, BURST_RANGE = 18.0;
	public static final int SLAM_CD = 8 * S, BURST_CD = 14 * S, BURST_FUSE = 14;

	// Z, Shift+Z
	public static final float PALM_MIN = 14f, PALM_MAX = 44f, DRAGON = 60f;
	public static final int PALM_FULL = 40, PALM_CD = 12 * S, DRAGON_CD = 50 * S, DRAGON_FLY = 30;
	public static final double PALM_RANGE = 12.0, DRAGON_RANGE = 30.0, DRAGON_WIDTH = 3.0;

	// X, Shift+X
	public static final float LAUNCH = 10f, KICK = 24f;
	public static final double LAUNCH_SPEED = 2.35;
	/** A key held this long is no tap. */
	public static final int TAP_TICKS = 5, DASH_CD = 36, LAUNCH_CD = 2 * S, STEPS_TICKS = 60, STEPS_CD = 9 * S;
	public static final double HOOK_RANGE = 40.0, ROPE_MIN = 3.0, HOOK_SPEED = 7.0;
	public static final int CHAIN_RINGS = 8, CHAIN_NEED = 4;

	// C, Shift+C
	public static final float COUNTER = 26f, SHIELD_CUT = 0.7f;
	public static final int COUNTER_WINDOW = 9, COUNTER_CD = 4 * S, SHIELD_TICKS = 8 * S, SHIELD_CD = 5 * S;

	// the Ring Wheel
	public static final float STOMP = 18f, CAGE_CRUSH = 12f, GIANT = 22f, SAW = 5f, GAUNTLETS = 1.4f;
	public static final double STILT_HEIGHT = 5.0, STILT_REACH = 9.0, STILT_LEAST = 1.5, /** so much lower than the step before two rings leave them */ STILT_SLACK = 0.25;
	public static final int STOMP_CD = 3 * S, STILTS_CD = S, PLATFORM_TICKS = 40 * S, CAGE_TICKS = 6 * S, GIANT_TICKS = 70, SAW_TICKS = 5 * S,
			GAUNTLET_TICKS = 12 * S, BRIDGE_TICKS = 30 * S, LAUNCHER_TICKS = 15 * S;

	// the second round of constructs
	public static final float DRILL = 9f, CANNON_MIN = 14f, CANNON_MAX = 42f, HAMMER = 28f, SENTRY = 4f, STORM = 4f;
	public static final int DRILL_TICKS = 3 * S, DRILL_CD = 9 * S, CANNON_FULL = 30, CANNON_TICKS = 10 * S, CANNON_CD = 12 * S, HAMMER_HIT = 16, HAMMER_CD = 9 * S,
			SENTRY_TICKS = 12 * S, SENTRY_GAP = 9, SENTRY_CD = 24 * S, STORM_TICKS = 7 * S, STORM_CD = 20 * S;
	public static final double DRILL_SPEED = 0.95, BALL_SPEED = 2.0, BALL_RANGE = 44, BALL_BLAST = 3.6, HAMMER_AHEAD = 3.4, HAMMER_REACH = 3.6, SENTRY_RANGE = 15, STORM_REACH = 6.5;
	/** Without rings, Shift+C: both palms, hardly any harm, and far away with them. */
	public static final float PUSH = 3f;
	public static final double PUSH_REACH = 4.5;
	public static final int PUSH_CD = 6 * S;
	// right-click: a ring fetches what lies there
	public static final double FETCH_RANGE = 100.0, FETCH_NEAR = 2.0;

	private ShangTable() {
	}
}
