package com.projecthero.mod.viltrumitepower;

/** v0.18.11 the Viltrumite power's numbers (docs/VILTRUMITE_POWER_REFERENCE.md compares them with Superman's). Times in ticks, health points for damage. */
public final class VpTable {
	// ---- the body
	public static final double HEALTH = 16, FIST = 12, SPEED = 0.3, KNOCKBACK = 0.9;
	/** The share of a hit that lands; Relentless and the Last Stand multiply it. */
	public static final float TAKEN = 0.25f, RELENTLESS_TAKEN = 1.25f, LAST_STAND_TAKEN = 0.7f;
	public static final float RELENTLESS_DAMAGE = 1.15f, LAST_STAND_DAMAGE = 1.25f;
	public static final int CALM = 100, HEAL_EVERY = 7, HEAL_FIGHTING = 80;
	public static final float LAST_STAND_AT = 0.25f;
	public static final int LAST_STAND = 160, LAST_STAND_CD = 1800;

	// ---- Momentum, 0..100
	public static final float MOMENTUM_MAX = 100, MOMENTUM_GAIN = 1f, MOMENTUM_LOSS = 1.7f, MOMENTUM_BONUS = 0.6f;
	/** Blocks a tick: faster than this it builds. */
	public static final double MOMENTUM_FROM = 1.8;
	/** Sprint flight with a full bar. */
	public static final double MOMENTUM_SPEED = 1.3;

	// ---- the moves
	public static final float[] COMBO = { 11, 11, 13, 24 };
	public static final int COMBO_GAP = 6, COMBO_WINDOW = 24, COMBO_CD = 60;
	public static final int RUSH_HITS = 7, RUSH_CD = 140;
	public static final float RUSH = 3, RUSH_LAST = 11;
	public static final double RUSH_RANGE = 10;
	public static final double GRAB_RANGE = 8;
	/** Regular Viltrumites (250 health) can be carried; bosses never. */
	public static final float GRAB_MAX_HEALTH = 260;
	public static final int GRAB_CD = 160, HOLD_MAX = 160, PUMMEL_GAP = 6, PUMMEL_MAX = 6;
	public static final float PUMMEL = 5, THROW = 22, HEADBUTT = 20, SLAM = 30, SLAM_WAVE = 12;
	public static final int DRAG_HITS = 8, DRAG_CD = 200;
	public static final float DRAG = 3, DRAG_LAST = 14;
	public static final float HAMMER = 26;
	public static final int HAMMER_CD = 120;
	public static final float CLAP = 18;
	public static final double CLAP_RANGE = 10;
	public static final int CLAP_CD = 180;
	public static final float DASH = 18;
	public static final double DASH_RANGE = 16, DASH_SPEED = 2.2;
	public static final int DASH_CD = 60;
	public static final int FLYBY_PASSES = 3, FLYBY_CD = 220;
	public static final float FLYBY = 8, FLYBY_LAST = 14;
	public static final float CLASH = 20, CLASH_TAKEN = 0.3f;
	public static final int CLASH_WINDOW = 10, CLASH_MAX = 40, CLASH_CD = 120;
	public static final float SKYFALL = 70, SKYFALL_WAVE = 30;
	public static final int SKYFALL_CD = 1500;
	public static final int CHALLENGE_CD = 400;
	public static final double CHALLENGE_RANGE = 20;
	/** The most of a boss's full health one blow takes. */
	public static final float BOSS_CAP = 0.08f;
	public static final float BOSS_HEALTH = 300;
	/**
	 * The most one blow does with every bonus on it, so he never out-hits Superman: Skyfall 100 against his Solar Flare's 120 (the same
	 * damage for each second of cooldown), everything else 50 against his sun-powered charged punch's 50.6.
	 */
	public static final float BLOW_MAX = 50, SKYFALL_MAX = 100;

	private VpTable() {
	}

	/** One blow with all its bonuses, never past its limit. */
	public static float blow(float amount, float bonus) {
		return Math.min(amount * bonus, amount >= SKYFALL ? SKYFALL_MAX : BLOW_MAX);
	}

	/** What a blow gets from the bar: 1 empty .. 1.6 full. */
	public static float momentumFactor(float momentum) {
		return 1 + MOMENTUM_BONUS * Math.max(0, Math.min(MOMENTUM_MAX, momentum)) / MOMENTUM_MAX;
	}
}
