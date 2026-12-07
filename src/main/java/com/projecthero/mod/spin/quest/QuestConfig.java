package com.projecthero.mod.spin.quest;

/** v0.18.2: every number of the Steel Ball Run quest line (how a survival player gets the Spin). Ticks unless the name says otherwise. */
public final class QuestConfig {
	public static final int TICKET_EMERALDS = 32;

	// the stages: 0 = no ticket yet, 1-6 = the quest he is on, 7 = finished
	public static final int NOT_STARTED = 0;
	public static final int HORSE = 1;
	public static final int RIDE = 2;
	public static final int FENCES = 3;
	public static final int SADDLE_FIGHT = 4;
	public static final int RECTANGLE = 5;
	public static final int RACE = 6;
	public static final int DONE = 7;

	public static final int RIDE_BLOCKS = 2000;
	public static final int RIDE_BIOMES = 3;
	/** A horse that moved further than this in one tick was teleported, not ridden. */
	public static final double MAX_STEP = 6.0;
	public static final int FENCES_GOAL = 15;
	/** A fence near one of the last few counted doesn't count again, so hopping one fence back and forth gets nowhere. */
	public static final int FENCE_MEMORY = 4;
	public static final double FENCE_APART = 3.0;
	public static final int KILLS_GOAL = 15;
	public static final int PERFECTS_GOAL = 5;

	// Gyro's visit (quest 5)
	public static final int VISIT_RIDE_IN = 10 * 20;
	public static final int VISIT_STAY = 5 * 60 * 20;
	public static final double VISIT_LEAVE_DISTANCE = 48.0;

	// the race (quest 6)
	public static final int RACE_LEGS = 8;
	public static final double LEG_LENGTH = 75.0;
	public static final double GATE_RADIUS = 8.0;
	public static final double START_RADIUS = 6.0;
	public static final int WAIT_AT_START = 3 * 60 * 20;
	public static final int COUNTDOWN = 80;
	public static final int RACE_LIMIT = 6 * 60 * 20;
	public static final int REMOUNT_TICKS = 100;
	/** A horse at full gallop covers about 43.17 x its speed attribute in blocks a second. */
	public static final double GALLOP_PER_TICK = 43.17 / 20.0;
	/** Gyro's pace as a share of the player's horse's own top speed, by how far ahead he is. */
	public static final double PACE_FAR_AHEAD = 0.74;
	public static final double PACE_AHEAD = 0.82;
	public static final double PACE_BEHIND = 0.88;
	public static final double PACE_FAR_BEHIND = 0.93;
	public static final double FAR = 20.0;
	/** Boost check: over this many ticks the horse may not cover more than twice what it can gallop. */
	public static final int BOOST_WINDOW = 40;

	private QuestConfig() {
	}
}
