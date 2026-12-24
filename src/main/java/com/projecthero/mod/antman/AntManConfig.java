package com.projecthero.mod.antman;

/**
 * v0.18.11 Ant-Man numbers (City tier: melee 11-14, abilities 11-15, ultimate 25-30). See {@code docs/ANT_MAN_DESIGN.md}.
 */
public final class AntManConfig {
	private AntManConfig() {
	}

	// ---------------------------------------------------------------- size
	/** v0.18.11 (user: "make ant mans tiny form 1 pixel tall"): 1/16 block tall, 1.8 x 0.035 = 0.063. Under vanilla's 0.0625 floor on
	 * {@code generic.scale}: {@link AntManMod#initialize} lowers it to {@link #SCALE_FLOOR}. */
	public static final double TINY_SCALE = 0.035;
	public static final double SCALE_FLOOR = 0.01;
	/** v0.18.11 (user: "make hanks giant man 17 blocks tall and scotts giant man 25 blocks tall"): 17 / 1.8 and 25 / 1.8. Were 3 and 5. */
	public static final double GIANT_SCALE_HANK = 17.0 / 1.8;
	public static final double GIANT_SCALE_SCOTT = 25.0 / 1.8;
	/** Giant-Man's moves were tuned at {@link #MOVE_BASE_SCALE} (the old 3x); radii and reaches grow with the square root of his size
	 * past it (Hank x1.8, Scott x2.15), like the Titan Shifter's 15-block body (stomp 6, ground pound 7), not with his height. */
	public static final double MOVE_BASE_SCALE = 3.0;
	/** Vanilla's ceiling on generic.scale: 28.8 blocks. Scott's Size Surge stops here (16x). */
	public static final double SCALE_CEILING = 16.0;
	/** A size change takes this long (a fast geometric squeeze, like the films). */
	public static final int RESIZE_TICKS = 6;
	/** Tiny: walk -30%, a normal jump (a block: about seven times his height), reach 1.5 blocks; giant: walk -20%, +3 step, +16 health. */
	public static final double TINY_SPEED = -0.30;
	public static final double TINY_JUMP = 0.0;
	public static final double TINY_REACH = -1.5;
	public static final double TINY_BLOCK_REACH = -2.5;
	public static final double GIANT_SPEED = -0.20;
	/** Step height per scale: 4.2 blocks for Hank, 6.25 for Scott (houses still block him; fences and walls don't). */
	public static final double GIANT_STEP_PER_SCALE = 0.45;
	public static final double GIANT_HEALTH = 16.0;
	/** Chance a mob's melee hit or projectile misses a tiny Ant-Man. */
	public static final float TINY_DODGE = 0.40f;

	// ---------------------------------------------------------------- Pym charge
	public static final float TANK_MAX = 100f;
	/** A vial in the inventory tops a tank up by this much whenever it drops to {@link #REFILL_AT} or less. */
	public static final float VIAL_CHARGE = 50f;
	public static final float REFILL_AT = 50f;
	/** Hank's (user: "make scotts suit use less particles to shrink and grow"): Scott's are below. */
	public static final float SHRINK_COST = 5f;
	public static final float GROW_COST = 10f;
	/** Blue a second while giant (Hank: 1 every 2 s). */
	public static final float GIANT_UPKEEP_PER_SECOND = 0.5f;
	public static final float SCOTT_SHRINK_COST = 3f;
	public static final float SCOTT_GROW_COST = 6f;
	/** Scott: 1 Blue every 3 s. */
	public static final float SCOTT_GIANT_UPKEEP_PER_SECOND = 1f / 3f;

	public static float shrinkCost(int suit) {
		return suit == com.projecthero.mod.antman.data.AntManState.SUIT_SCOTT ? SCOTT_SHRINK_COST : SHRINK_COST;
	}

	public static float growCost(int suit) {
		return suit == com.projecthero.mod.antman.data.AntManState.SUIT_SCOTT ? SCOTT_GROW_COST : GROW_COST;
	}
	public static final float DASH_COST = 3f;
	public static final float ZIP_COST = 1f;
	public static final float ULT_COST = 15f;

	// ---------------------------------------------------------------- moves (normal size)
	public static final float SHRINK_STRIKE_DAMAGE = 13f;
	public static final int SHRINK_STRIKE_COOLDOWN = 30;
	public static final double SHRINK_STRIKE_RANGE = 7.0;
	public static final float DISC_DAMAGE = 11f;
	public static final int DISC_COOLDOWN = 160;
	public static final float DISC_COST = 5f;
	public static final int DISC_SHRINK_TICKS = 160;
	public static final float SWARM_BITE = 2f;
	public static final int SWARM_TICKS = 160;
	public static final int SWARM_COOLDOWN = 240;
	public static final float STING_DAMAGE = 14f;
	public static final int STING_COOLDOWN = 200;
	public static final int DISTRACT_TICKS = 100;
	public static final int DISTRACT_COOLDOWN = 300;
	public static final double DISTRACT_RANGE = 10.0;
	public static final float BARRAGE_DAMAGE = 26f;
	public static final int BARRAGE_TARGETS = 5;
	public static final double BARRAGE_RANGE = 12.0;
	public static final int BARRAGE_COOLDOWN = 1200;
	/** Ticks between two Pym Barrage blinks. */
	public static final int BARRAGE_STEP = 5;
	public static final int LEAP_COOLDOWN = 80;
	public static final int ZIP_COOLDOWN = 30;
	public static final float UPPERCUT_DAMAGE = 14f;
	public static final int UPPERCUT_COOLDOWN = 120;
	public static final float UPPERCUT_COST = 3f;
	public static final int COMMAND_COOLDOWN = 60;
	public static final int MOUNT_COOLDOWN = 200;
	public static final float BULLET_PUNCH_DAMAGE = 13f;
	public static final int BULLET_PUNCH_COOLDOWN = 12;

	// ---------------------------------------------------------------- giant
	public static final float SWAT_DAMAGE = 14f;
	public static final int SWAT_COOLDOWN = 20;
	/** Reaches scale with his size: these are at 3x (Hank); Scott at 5x reaches 5/3 as far. */
	public static final double SWAT_RANGE = 4.5;
	/** v0.18.11 round 10: Giant Swat aimed this far down (degrees) is the Punt. */
	public static final float SWAT_LOW_PITCH = 50f;
	/** Round 10: Giant Swat aimed this far up (degrees) is the uppercut slap. */
	public static final float SWAT_HIGH_PITCH = -20f;
	/** Round 10 giant aim: degrees of cone round the look ray an enemy may sit in and still be the target. */
	public static final double AIM_ASSIST_DEG = 6.0;
	/** Round 10: the most blocks one giant hit may break. */
	public static final int BREAK_MAX = 64;
	/** Round 10 crater radii at Hank's old 3x, grown like the other radii ({@code AntManAbilities.grow}). */
	public static final double STOMP_CRATER = 1.6, HAMMER_CRATER = 1.3, DROP_CRATER = 2.2, FAULT_TRENCH = 0.7;
	public static final double STOMP_RADIUS = 6.0;
	public static final double CLAP_RANGE = 10.0;
	public static final double STRIDE_RADIUS = 5.0;
	public static final float STOMP_DAMAGE = 15f;
	public static final int STOMP_COOLDOWN = 120;
	public static final float CLAP_DAMAGE = 30f;
	public static final int CLAP_COOLDOWN = 1200;
	public static final float STRIDE_DAMAGE = 12f;
	public static final int STRIDE_COOLDOWN = 100;

	// v0.18.11 round 3 (user: "it doesnt have shifted move variants for all keys"): Giant-Man's full key set. Radii are at Hank's 3x and
	// grow with the scale, like the Stomp's.
	public static final float HAMMER_DAMAGE = 16f;
	public static final int HAMMER_COOLDOWN = 100;
	public static final float FAULT_DAMAGE = 15f;
	public static final int FAULT_COOLDOWN = 180;
	public static final double FAULT_LENGTH = 12.0;
	public static final float DROP_DAMAGE = 15f;
	public static final int DROP_COOLDOWN = 200;
	public static final double DROP_RADIUS = 8.0;
	public static final float PUNT_DAMAGE = 14f;
	public static final int PUNT_COOLDOWN = 120;
	public static final int SURGE_COOLDOWN = 400;
	public static final int SURGE_TICKS = 200;
	public static final float SURGE_DAMAGE = 2f;
	public static final float SURGE_BURN = 3f;
	public static final float SURGE_HANK = 1.3f;
	public static final float SURGE_SCOTT = 1.3f;
	public static final int DODGE_COOLDOWN = 160;
	public static final float DODGE_COST = 3f;
	public static final int DODGE_TICKS = 10;
	public static final float GRAB_DAMAGE = 15f;
	public static final int GRAB_COOLDOWN = 160;
	public static final int GRAB_HOLD = 12;
	public static final float RIP_DAMAGE = 15f;
	public static final int RIP_COOLDOWN = 200;

	/** Scott's suit hits for this much more on every move. */
	public static final float SCOTT_BONUS = 1f;
	public static final int HANK_ANTS = 4;
	public static final int SCOTT_ANTS = 8; // v0.18.11 (user: "he also calls more ants"; was 6)

	// ---------------------------------------------------------------- helmet
	public static final int HELMET_TICKS = 16; // helmet v2: seam, jaw, top (was 10)
	/** The quick snap-shut before a move that changes his size for a moment. */
	public static final int HELMET_SNAP_TICKS = 4;

	// ---------------------------------------------------------------- v0.18.11 round 10
	/** The film's suit-up: the hand to the chest (0-5), then the suit grows out from the chest (4-15). About 0.8 s; the film's is 0.4 s. */
	public static final int SUIT_ON_TICKS = 16;
	/** H: the growth backwards, then the miniature. */
	public static final int SUIT_OFF_TICKS = 14;
	/** Ricochet (tiny Shift+R): bounce between up to three enemies, one hit each. */
	public static final float RICOCHET_DAMAGE = 10f;
	public static final int RICOCHET_TARGETS = 3;
	public static final double RICOCHET_HOP = 7.0;
	public static final int RICOCHET_COOLDOWN = 140;
	public static final float RICOCHET_COST = 6f;
	public static final int RICOCHET_STEP = 4;
	/** Tank Toss (Shift+G): a shrunken tank thrown; it grows full size where it lands. */
	public static final float TANK_DAMAGE = 16f;
	public static final double TANK_RADIUS = 3.5;
	public static final int TANK_COOLDOWN = 300;
	public static final float TANK_COST = 12f;
	public static final int TANK_LINGER = 40;
	/** Giant Fist (Z): one arm grows huge for a long punch. */
	public static final float FIST_DAMAGE = 15f;
	public static final double FIST_RANGE = 8.0;
	public static final int FIST_COOLDOWN = 120;
	public static final float FIST_COST = 6f;
	public static final int FIST_TICKS = 14;
	/** Trip (tiny Z): a dash through their legs; everyone on the line goes down. */
	public static final float TRIP_DAMAGE = 6f;
	public static final double TRIP_LENGTH = 9.0;
	public static final int TRIP_COOLDOWN = 120;
	public static final float TRIP_COST = 2f;
	public static final int TRIP_DOWN_TICKS = 50;
	/** Call Ants (Shift+C): a mixed group that follows him and obeys C. */
	public static final int CALL_COOLDOWN = 200;
	public static final int CALL_HANK = 4;
	public static final int CALL_SCOTT = 8;
	public static final int CALL_LIFE = 2400;
	public static final int GUARD_COOLDOWN = 100;
	public static final int GATHER_COOLDOWN = 100;
	public static final double GATHER_RANGE = 16.0;
	/** C held this long opens the ant command wheel (a shorter tap is Ant Command). */
	public static final int WHEEL_HOLD_TICKS = 6;

	// ---------------------------------------------------------------- anthills
	public static final int ANTHILL_WILD_ANTS = 4;
	public static final int ANTHILL_SPAWN_INTERVAL = 600;
	public static final int ANTHILL_MAX_MUSHROOMS = 6;
	public static final int ANTHILL_SPROUT_DELAY = 120;
	public static final int ANTHILL_MUSHROOM_RADIUS = 5;
	public static final int WILD_ANT_LEASH = 12;
	/** Round 10 (user: "make the ant go inside the ant hill ... similar to how bees act"): ticks inside the anthill, from .. to. */
	public static final int ANT_INSIDE_MIN = 400, ANT_INSIDE_MAX = 600;
	/** Round 10: how far a wild ant notices food lying on the ground. */
	public static final double ANT_FOOD_RANGE = 10.0;
	/** Round 10 (user: "an ant saturation bar must be filled for a mushroom to spawn in"): the anthill's bar. */
	public static final int ANTHILL_SATURATION_MAX = 100;
	/** How close you have to be, looking at an anthill, to see its bar. */
	public static final double ANTHILL_BAR_RANGE = 6.0;
	public static final int SUMMON_LIFE = 400;
}
