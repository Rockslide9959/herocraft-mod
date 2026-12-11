package com.projecthero.mod.saiyan.ape;

/** v0.18.2: the Great Ape's numbers. Damage is {at 0%, at 100%} Power; the Great Ape sits at 50%, the Golden one at 65%. */
public final class ApeConfig {
	/** Three times the player: a 1.8 x 5.4 hitbox, about 6 blocks to the top of the fur. */
	public static final double SCALE_BONUS = 2.0;
	public static final double WIDTH = 0.6;
	public static final double HEIGHT = 1.8;

	/** The change: the player trembles until {@link #BODY_AT}, then the ape grows in three surges and roars. */
	public static final int GROW_TICKS = 72;
	public static final int BODY_AT = 20;
	public static final int ROAR_AT = 54;
	public static final int[] HEARTBEATS = { 0, 8, 14, 18 };
	/** {start, end, size bonus after it}. */
	public static final double[][] SURGES = { { 20, 24, 0.6 }, { 29, 33, 1.3 }, { 39, 43, SCALE_BONUS } };
	public static final int SHRINK_TICKS = 26;

	public static final double SPEED = 0.25;
	public static final double JUMP = 0.5;
	public static final double STEP = 1.4;
	public static final double REACH = 3.5;

	// impacts are 2 ticks after the clip's own: one to reach the client, one to blend in
	public static final int STOMP_IMPACT = 8;
	/** The next stomp may start this many ticks into a light one. */
	public static final int STOMP_CHAIN_AT = 12;
	public static final int STOMP_BOTH_IMPACT = 12;
	public static final int STOMP_COMBO_WINDOW = 30;
	public static final float[] STOMP = { 10f, 20f };
	public static final double STOMP_RADIUS = 3.5;
	public static final double STOMP_BOTH_RADIUS = 5.0;

	public static final int POUND_IMPACT = 18;
	public static final float[] POUND = { 16f, 32f };
	public static final double POUND_RADIUS = 9.0;

	/** v0.18.5 Shift+Z Ape Stomp: both feet, then a shockwave ring rolls out to {@link #QUAKE_RADIUS} over {@link #QUAKE_WAVE_TICKS}. */
	public static final float[] QUAKE = { 18f, 36f };
	public static final double QUAKE_RADIUS = 12.0;
	public static final int QUAKE_WAVE_TICKS = 12;
	public static final double QUAKE_KNOCK = 1.6;
	public static final double QUAKE_LIFT = 0.6;
	public static final int QUAKE_SLOW_TICKS = 40;

	public static final float[] LEAP = { 10f, 20f };
	public static final double LEAP_RADIUS = 4.5;
	public static final int LEAP_MAX = 100;

	public static final int BEAT_FROM = 12;
	public static final int BEAT_EVERY = 4;
	public static final int BEATS = 5;
	public static final int BELLOW_AT = 32;
	public static final double BELLOW_RADIUS = 12.0;
	public static final int BELLOW_TICKS = 60;

	/** The whole beam at full charge; the shortest charge does {@link #BLAST_MIN} of it. */
	public static final float[] BLAST = { 30f, 60f };
	public static final float BLAST_MIN = 0.6f;
	public static final int BLAST_MIN_CHARGE = 10;
	public static final int BLAST_FULL_CHARGE = 40;
	/** Held at full charge this long, it goes off by itself. */
	public static final int BLAST_MAX_HOLD = 60;
	public static final int BLAST_TICKS = 30;
	public static final int BLAST_PULSES = 5;
	public static final int BLAST_PULSE_EVERY = 6;
	public static final double BLAST_RANGE = 48.0;
	public static final double BLAST_WIDTH = 1.4;
	public static final int BLAST_RGB = 0xFF5A7A;
	public static final int GOLD_RGB = 0xFFD24A;
	/** The golden blast's explosion where it ends. */
	public static final float[] GOLD_BOOM = { 12f, 24f };
	public static final double GOLD_BOOM_RADIUS = 5.0;
	public static final int GOLD_CRATER = 2;

	/** A sword or axe hit of at least this much takes the tail off. */
	public static final float TAIL_CUT = 10f;

	private ApeConfig() {
	}
}
