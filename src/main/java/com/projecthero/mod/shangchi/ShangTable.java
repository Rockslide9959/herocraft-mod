package com.projecthero.mod.shangchi;

/**
 * v0.18.11 Shang-Chi: every number of the power. Damage sits in the A-tier bands (regular 15-24, area 11-18, strong 22-28, ultimate up to
 * 60); punches are the full number with all ten rings on his arms and {@link #EMPTY_ARMS} of it with none.
 */
public final class ShangTable {
	public static final int S = 20;

	// passives
	public static final double HEALTH = 20.0, ARMOUR = 20.0, TOUGHNESS = 8.0;
	public static final float EMPTY_ARMS = 0.55f;
	public static final float FIST_DAMAGE = 1.15f;
	public static final double WIND_SPEED = 0.25;

	// R: the combo (reach, damage per hit) and the ring shots
	public static final float[] COMBO = { 13f, 15f, 18f, 21f };
	public static final double COMBO_REACH = 3.6;
	public static final int COMBO_WINDOW = 26, COMBO_GAP_FIST = 8, COMBO_GAP_WIND = 6, COMBO_END = 16;
	public static final float BLAST = 14f;
	public static final int HOLD_TICKS = 7, SHOT_GAP_FIST = 4, SHOT_GAP_WIND = 3, SHOT_TICKS = 8;
	public static final float SHOT = 7f;
	public static final double SHOT_RANGE = 24.0;

	// Shift+R, G, Shift+G
	public static final float WHIP = 17f, THROW_OUT = 13f, THROW_BACK = 8f, GRAB = 24f;
	public static final double WHIP_REACH = 7.0, THROW_RANGE = 18.0, GRAB_RANGE = 20.0;
	public static final int WHIP_CD = 5 * S, THROW_CD = 7 * S, GRAB_CD = 8 * S;

	// Z, Shift+Z
	public static final float PALM_MIN = 14f, PALM_MAX = 44f, DRAGON = 60f;
	public static final int PALM_FULL = 40, PALM_CD = 12 * S, DRAGON_CD = 50 * S, DRAGON_FLY = 30;
	public static final double PALM_RANGE = 12.0, DRAGON_RANGE = 30.0, DRAGON_WIDTH = 3.0;

	// X, Shift+X
	public static final float DASH = 9f, KICK = 24f;
	public static final int TAP_TICKS = 5, DASH_CD_FIST = 3 * S, DASH_CD_WIND = 36, STEPS_TICKS = 60, STEPS_CD = 9 * S;
	public static final double HOOK_RANGE = 40.0, ROPE_MIN = 3.0, HOOK_SPEED = 7.0;
	public static final int CHAIN_RINGS = 8, CHAIN_NEED = 4;

	// C, Shift+C
	public static final float COUNTER = 26f, SHIELD_CUT = 0.7f;
	public static final int COUNTER_WINDOW = 9, COUNTER_CD = 4 * S, SHIELD_TICKS = 8 * S, SHIELD_CD = 5 * S;

	// the Ring Wheel
	public static final float STOMP = 18f, CAGE_CRUSH = 12f, GIANT = 22f, SAW = 5f, GAUNTLETS = 1.4f;
	public static final double STILT_HEIGHT = 5.0, STILT_REACH = 9.0;
	public static final int STOMP_CD = 3 * S, STILTS_CD = S, PLATFORM_TICKS = 40 * S, CAGE_TICKS = 6 * S, GIANT_TICKS = 70, SAW_TICKS = 5 * S,
			GAUNTLET_TICKS = 12 * S, BRIDGE_TICKS = 30 * S, LAUNCHER_TICKS = 15 * S;

	private ShangTable() {
	}
}
