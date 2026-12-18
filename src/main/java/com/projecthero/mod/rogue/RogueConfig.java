package com.projecthero.mod.rogue;

/** v0.18.2 Rogue (v0.18.5 moveset rework): every number of the power. Damage is in health points (2 = one heart), times in ticks. */
public final class RogueConfig {
	private static final int S = 20;

	// ---- the body: {Draining Touch, Awakened}
	static final double[] HEALTH_BONUS = { 10, 20 };
	/** v0.18.7: Awakened 12 sits between Shazam (16) and Vision (6), so it stays. */
	public static final double[] MELEE_BONUS = { 5, 12 };
	static final double[] SPEED_BONUS = { 0.0, 0.15 };
	static final double[] KNOCKBACK_RESIST = { 0.2, 0.6 };
	static final double[] JUMP_BONUS = { 0.0, 0.3 };
	/** Off every hit. */
	static final float[] RESIST = { 0.20f, 0.60f };
	static final float[] FALL_RESIST = { 0.5f, 1f };

	// ---- the second awakening
	public static final int KINDS_NEEDED = 10;
	/** A boss counts once its health is at or below this share when she grabs it (and Total Drain needs it). */
	public static final float BOSS_HEALTH_SHARE = 0.25f;
	static final float BOSS_MIN_HEALTH = 150f;

	// ---- R Southern Haymaker
	/** {Draining Touch, Awakened} per punch. v0.18.7: Awakened matched to the A-tier powers (Shazam's Hercules Combo 17/17/19, Vision's
	 * Density Punch 18); Draining Touch kept at its old 6.4 / 6.4 / 11.2 (it used to be 80% of the old Awakened 8 / 8 / 14). */
	public static final float[][] PUNCH_DAMAGE = { { 6.4f, 6.4f, 11.2f }, { 17f, 17f, 19f } };
	/** When each punch lands, and when the next may start. */
	public static final int[] PUNCH_HIT = { 4, 4, 8 }, PUNCH_NEXT = { 9, 9, 18 };
	static final double PUNCH_RANGE = 3.8;
	static final double[] PUNCH_KNOCK = { 0.25, 0.25, 1.9 };
	/** The Awakened third punch: about 8 blocks, and a raised shield goes down. */
	static final double HAYMAKER_LAUNCH = 2.6;
	static final int GUARD_BREAK = 5 * S;
	static final int COMBO_WINDOW = 30;
	static final int PUNCH_COOLDOWN = 2 * S;

	// ---- G Draining Grab (held) / Grapple Throw (gloves on)
	static final double GRAB_RANGE = 4.0;
	public static final int GRAB_AT = 5;
	/** Hold G up to this long; a target at BOSS_HEALTH_SHARE or less is Totally Drained at the end. */
	public static final int DRAIN_MAX = 4 * S;
	/** A drain pulse every this many ticks {Draining Touch, Awakened} (25% faster). */
	public static final int[] DRAIN_EVERY = { 10, 8 };
	static final float DRAIN_PULSE = 2.5f;
	static final float DRAIN_PULSE_HEAL = 2.5f;
	static final double DRAIN_BREAK = 6.0;
	/** A hit bigger than this knocks her hands loose. */
	static final float DRAIN_KNOCK_LOOSE = 6f;
	static final int DRAIN_COOLDOWN = 12 * S;
	static final int WHIFF_COOLDOWN = S;
	public static final int GRAPPLE_THROW_AT = 10, GRAPPLE_TICKS = 18;
	/** {Draining Touch, Awakened}. v0.18.7: Awakened 15 (Shazam's Titan's Grip 20, Vision's grip impact 10); Draining Touch kept at 8. */
	public static final float[] GRAPPLE_DAMAGE = { 8f, 15f };
	static final double[] GRAPPLE_THROW = { 1.2, 2.2 };

	// ---- Z Meteor Slam
	/** Ground Slam (Draining Touch) 12. Meteor Slam (Awakened) 24 stays in the strong band (22-28); v0.18.7: its splash 10 -> 15
	 * (Shazam's Thunderhead Slam 18 / Quake 19, Vision's Pulse 12 / meteor 14). */
	public static final float SLAM_DAMAGE = 24f, SLAM_GROUND_DAMAGE = 12f, SLAM_SPLASH = 15f;
	static final double SLAM_RADIUS = 4.0;
	public static final int RISE_TICKS = 16, TURN_TICKS = 6, DIVE_MAX = 40, LAND_TICKS = 16;
	static final double RISE_SPEED = 0.95, DIVE_SPEED = 2.2;
	public static final int GROUND_HIT = 18, GROUND_TICKS = 30;
	static final int SLAM_COOLDOWN = 16 * S;

	// ---- Shift+Z ultimate: Life-Force Nova / Everyone at Once
	public static final int NOVA_TICKS = 3 * S, NOVA_EVERY = 10;
	static final double NOVA_RADIUS = 6.0;
	static final float NOVA_PULSE = 3f;
	static final int NOVA_COOLDOWN = 90 * S;
	public static final int SURGE_RISE = 12, SURGE_EVERY = 8, SURGE_MAX_MOVES = 6;
	/** v0.18.7: the final dive 40 -> 50 and its shockwave 12 -> 18 (Shazam's ultimate 40 + chains, Vision's Unleashed beam). */
	static final float SURGE_MOVE_FACTOR = 0.75f;
	public static final float SURGE_PUNCH = 50f, SURGE_SPLASH = 18f;
	static final double SURGE_RADIUS = 6.0;
	static final int SURGE_COOLDOWN = 120 * S;

	// ---- X Power Dive / Flying Punch
	/** v0.18.7: Flying Punch 16 -> 19 (Shazam's Mercury Blitz 16, Vision's Density Dive 22); Power Dive stays 9.6. */
	public static final float[] DIVE_DAMAGE = { 9.6f, 19f };
	public static final int DASH_WINDUP = 3, DASH_TICKS = 12;
	static final double[] DASH_SPEED = { 1.0, 2.2 };
	static final double DASH_REACH = 1.4;
	static final int DASH_PIERCE = 3;
	static final double FLYING_PUNCH_KNOCK = 2.0;
	static final int[] DASH_COOLDOWN = { 6 * S, 5 * S };

	// ---- Shift+X Brawler Roll / Liftoff
	public static final int ROLL_TICKS = 6;
	static final double ROLL_SPEED = 0.75;
	static final int ROLL_UNTOUCHABLE = 8, COUNTER_WINDOW = 2 * S;
	static final float COUNTER_BONUS = 4f;
	static final int ROLL_COOLDOWN = 4 * S;
	public static final int LIFTOFF_TICKS = 12;
	static final double LIFTOFF_SPEED = 1.5, LIFTOFF_RADIUS = 4.0;
	/** v0.18.7: 8 -> 14 (area band; Shazam's Thunderclap 16, Vision's Pulse 12). */
	public static final float LIFTOFF_DAMAGE = 14f;
	static final int LIFTOFF_COOLDOWN = 8 * S;

	// ---- Shift+C Wrecking Throw
	public static final int WRECK_TOSS_AT = 12;
	/** Everything within 3 blocks of where it lands. v0.18.7: Awakened 14 -> 16 (area band); Draining Touch stays 10. */
	public static final float[] WRECK_DAMAGE = { 10f, 16f };
	static final double[] WRECK_PERSON_THROW = { 1.6, 2.4 };
	static final int WRECK_COOLDOWN = 8 * S;

	// ---- V gloves
	public static final int GLOVES_COOLDOWN = 10;
	static final float BARE_DRAIN = 1.5f, BARE_HEAL = 1.5f;
	/** A friend, pet or villager against her bare skin: this much a second, never below the floor. */
	static final float TOUCH_FRIEND = 1f, TOUCH_FRIEND_FLOOR = 4f;
	/** Her bare touch slows for this long. */
	static final int TOUCH_SLOW = S;

	// ---- the Absorb Meter (per target)
	public static final float METER_FULL = 100f;
	static final float FILL_PUNCH = 12f, FILL_R = 15f, FILL_R_LAST = 25f, FILL_DRAIN_PER_SECOND = 50f, FILL_DIVE = 20f, FILL_NOVA = 60f;
	/** It drains back this much a second, after this long without contact. */
	static final float METER_DECAY = 5f;
	static final int METER_DECAY_AFTER = 5 * S;
	/** Extra damage of the 1st, 2nd and 3rd fill on the same target, and how hard a robbed player still hits. */
	static final float[] FILL_DAMAGE = { 4f, 8f, 12f };
	/** Fills on one target before it gives nothing for a while (the length of FILL_DAMAGE). */
	public static final int FILL_DAMAGE_COUNT = 3;
	static final float[] WEAKENED_FACTORS = { 0.8f, 0.7f, 0.6f };
	static final int FILL_WINDOW = 120 * S;
	/** Each permanent psyche fills meters this much slower, down to the floor. */
	static final float PSYCHE_SLOWDOWN = 0.10f, FILL_RATE_FLOOR = 0.6f;

	// ---- stealing
	public static final int HOLD_TICKS = 60 * S;
	public static final int BORROWED_SLOTS = 3;
	public static final int PSYCHE_SLOTS = 4;
	static final int WEAKENED_TICKS = 10 * S;
	/** Her own hits while she holds a boss's strength. */
	static final float BOSS_BOOST = 1.25f;
	static final float STRENGTH_BOOST = 1.15f;
	static final float MAX_HIT = 60f;
	/** A boss move kept as a psyche has no use limit, but this cooldown. */
	static final int PSYCHE_BOSS_COOLDOWN = 30 * S;

	// ---- Total Drain
	public static final int KNOCKED_OUT_MOB = 10 * S;
	static final int KNOCKED_OUT_PLAYER_EFFECTS = 30 * S, KNOCKED_OUT_PLAYER_POWERS = 60 * S;
	static final int TOTAL_DRAIN_AGAIN = 20 * 60 * S;
	/** How long she has to pick the psyche to keep. */
	public static final int OFFER_TICKS = 60 * S;

	// ---- memories
	public static final int MEMORIES_KEPT = 5;
	static final int MEMORY_WINDOW = 10 * 60 * S;
	static final double GLIMPSE_RADIUS = 48;
	public static final int GLIMPSE_MOB = 10 * S, GLIMPSE_BOSS = 20 * S;

	// ---- the flash
	public static final int FLASH_TICKS = 12, FLASH_TOTAL_TICKS = 40;

	static final int FLIGHT_TOGGLE_COOLDOWN = 8, LIFTOFF_GRACE = 10;

	private RogueConfig() {
	}
}
