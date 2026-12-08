package com.projecthero.mod.rogue;

/** v0.18.2 Rogue: every number of the power. Damage is in health points (2 = one heart), times in ticks. */
public final class RogueConfig {
	private static final int S = 20;

	// ---- the body: {Draining Touch, Awakened}
	static final double[] HEALTH_BONUS = { 10, 20 };
	static final double[] MELEE_BONUS = { 5, 12 };
	static final double[] SPEED_BONUS = { 0.0, 0.15 };
	static final double[] KNOCKBACK_RESIST = { 0.2, 0.6 };
	static final double[] JUMP_BONUS = { 0.0, 0.3 };
	/** Off every hit. */
	static final float[] RESIST = { 0.20f, 0.60f };
	static final float[] FALL_RESIST = { 0.5f, 1f };
	/** Haymaker and Power Dive before she awakens (what bone claws do next to adamantium). */
	static final float TOUCH_FACTOR = 0.8f;

	// ---- the second awakening
	public static final int KINDS_NEEDED = 10;
	/** A boss counts once its health is at or below this share when she grabs it. */
	public static final float BOSS_HEALTH_SHARE = 0.25f;
	static final float BOSS_MIN_HEALTH = 150f;

	// ---- R Southern Haymaker
	static final float[] PUNCH_DAMAGE = { 8f, 8f, 14f };
	/** When each punch lands, and when the next may start. */
	public static final int[] PUNCH_HIT = { 4, 4, 8 }, PUNCH_NEXT = { 9, 9, 18 };
	static final double PUNCH_RANGE = 3.8;
	static final double[] PUNCH_KNOCK = { 0.25, 0.25, 1.9 };
	static final int COMBO_WINDOW = 30;
	static final int PUNCH_COOLDOWN = 2 * S;

	// ---- G Draining Grab
	static final double GRAB_RANGE = 4.0;
	public static final int GRAB_AT = 5;
	public static final int DRAIN_TICKS = 2 * S;
	static final int DRAIN_PULSES = 4;
	static final float DRAIN_DAMAGE = 10f;
	static final float DRAIN_HEAL = 10f;
	static final double DRAIN_BREAK = 6.0;
	static final int DRAIN_COOLDOWN = 12 * S;
	static final int WHIFF_COOLDOWN = S;

	// ---- Z Meteor Slam
	static final float SLAM_DAMAGE = 24f, SLAM_GROUND_DAMAGE = 12f, SLAM_SPLASH = 10f;
	static final double SLAM_RADIUS = 4.0;
	public static final int RISE_TICKS = 16, TURN_TICKS = 6, DIVE_MAX = 40, LAND_TICKS = 16;
	static final double RISE_SPEED = 0.95, DIVE_SPEED = 2.2;
	public static final int GROUND_HIT = 18, GROUND_TICKS = 30;
	static final int SLAM_COOLDOWN = 16 * S;

	// ---- X Power Dive
	static final float DIVE_DAMAGE = 12f;
	public static final int DASH_WINDUP = 3, DASH_TICKS = 12;
	static final double[] DASH_SPEED = { 1.0, 1.5 };
	static final double DASH_REACH = 1.4;
	static final int DASH_COOLDOWN = 6 * S;

	// ---- V gloves
	public static final int GLOVES_COOLDOWN = 10;
	static final float BARE_DRAIN = 1.5f, BARE_HEAL = 1.5f;
	/** A friend, pet or villager against her bare skin: this much a second, never below the floor. */
	static final float TOUCH_FRIEND = 1f, TOUCH_FRIEND_FLOOR = 4f;

	// ---- stealing
	public static final int HOLD_TICKS = 60 * S;
	static final float WEAKENED_FACTOR = 0.8f;
	static final int WEAKENED_TICKS = 10 * S;
	/** Her own hits while she holds a boss's strength. */
	static final float BOSS_BOOST = 1.25f;
	static final float STRENGTH_BOOST = 1.15f;
	static final float MAX_HIT = 60f;

	static final int FLIGHT_TOGGLE_COOLDOWN = 8, LIFTOFF_GRACE = 10;

	private RogueConfig() {
	}
}
