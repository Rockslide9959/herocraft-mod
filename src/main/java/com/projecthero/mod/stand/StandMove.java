package com.projecthero.mod.stand;

import java.util.List;

/**
 * v0.17.2: one Stand move (same shape as the Omnitrix's alien moves): its id (the cooldown key), the key slot (1 R, 2 G, 3 X,
 * 4 Z, 5 V, 6 C), Shift or not, the cooldown in ticks, the Stamina cost and whether it is held (press + release).
 * <p>v0.17.3 (the user's rework): R is two moves on one key -- a tap is Platinum Smash, holding it is the ORA Barrage
 * ({@link StandConfig#HOLD_THRESHOLD}).
 * <p>v0.18.2: {@link #label} names it ({@code projecthero.stand.move.<label>} / {@code .desc}). It is the id, except where a Stand
 * runs another Stand's move under its own name: The World uses Star Platinum's engine for its punches (Platinum Smash's cooldown
 * key, shown as "Muda Smash").
 */
public record StandMove(String id, int slot, boolean shift, int cooldown, float cost, boolean held, String label) {
	public StandMove(String id, int slot, boolean shift, int cooldown, float cost, boolean held) {
		this(id, slot, shift, cooldown, cost, held, id);
	}

	public String nameKey() {
		return "projecthero.stand.move." + label;
	}

	public String descKey() {
		return nameKey() + ".desc";
	}

	public static final String PLATINUM_SMASH = "platinum_smash";
	public static final String ORA_BARRAGE = "ora_barrage";
	public static final String STAR_FINGER = "star_finger";
	public static final String ORA_CHASE = "ora_chase";
	public static final String BEARING_FLICK = "bearing_flick";
	public static final String STAND_JUMP = "stand_jump";
	public static final String ORA_RUSH = "ora_rush";
	public static final String STAR_BREAKER = "star_breaker";
	public static final String THE_WORLD = "the_world";
	public static final String GUARD = "stand_guard";
	public static final String STAND_GRAB = "stand_grab";
	public static final String INHALE = "super_inhale";
	public static final String UPPERCUT = "ora_uppercut";

	// v0.18.2: The World's own moves
	public static final String KNIFE_THROW = "knife_throw";
	public static final String ROAD_ROLLER = "road_roller";
	public static final String TIME_STEP = "time_step";
	public static final String ZA_WARUDO = "za_warudo";
	public static final String KNIFE_RING = "knife_ring";
	// v0.18.2: Tusk
	public static final String NAIL_SHOT = "nail_shot";
	public static final String NAIL_VOLLEY = "nail_volley";
	public static final String GOLDEN_RECTANGLE = "golden_rectangle";
	public static final String HOLE_HUNT = "hole_hunt";
	public static final String TUSK_LEAP = "tusk_leap";
	public static final String WORMHOLE_TRAVEL = "wormhole_travel";
	public static final String WORMHOLE_SHOT = "wormhole_shot";
	public static final String INFINITE_ROTATION = "infinite_rotation";
	public static final String SLOW_DANCER = "slow_dancer";
	public static final String REGROW_NAILS = "regrow_nails";
	// v0.18.2: Mandom
	public static final String REVOLVER_SHOT = "revolver_shot";
	public static final String FAN_THE_HAMMER = "fan_the_hammer";
	public static final String SIDESTEP = "sidestep";
	public static final String MANDOM_REWIND = "mandom_rewind";
	public static final String RELOAD = "revolver_reload";

	public static final List<StandMove> STAR_PLATINUM = List.of(
			new StandMove(PLATINUM_SMASH, 1, false, StandConfig.SMASH_COOLDOWN, StandConfig.SMASH_COST, false),
			new StandMove(ORA_BARRAGE, 1, false, StandConfig.BARRAGE_COOLDOWN, StandConfig.BARRAGE_STAMINA_PER_SECOND, true),
			new StandMove(STAR_FINGER, 1, true, StandConfig.FINGER_COOLDOWN, StandConfig.FINGER_COST, false),
			new StandMove(ORA_CHASE, 2, false, StandConfig.CHASE_COOLDOWN, StandConfig.CHASE_COST, false),
			new StandMove(BEARING_FLICK, 2, true, StandConfig.FLICK_COOLDOWN, StandConfig.FLICK_COST, false),
			new StandMove(STAND_JUMP, 3, false, StandConfig.JUMP_COOLDOWN, StandConfig.JUMP_COST, false),
			new StandMove(ORA_RUSH, 3, true, StandConfig.ORA_RUSH_COOLDOWN, StandConfig.ORA_RUSH_COST, false),
			new StandMove(STAR_BREAKER, 4, false, StandConfig.BREAKER_COOLDOWN, StandConfig.BREAKER_COST, true),
			new StandMove(THE_WORLD, 4, true, StandConfig.TIME_STOP_COOLDOWN, StandConfig.TIME_STOP_MIN_STAMINA, false),
			new StandMove(GUARD, 5, false, StandConfig.GUARD_COOLDOWN, 0f, true),
			new StandMove(STAND_GRAB, 5, true, StandConfig.GRAB_COOLDOWN, 0f, false),
			new StandMove(INHALE, 6, false, StandConfig.INHALE_COOLDOWN, StandConfig.INHALE_COST, false),
			new StandMove(UPPERCUT, 6, true, StandConfig.UPPERCUT_COOLDOWN, StandConfig.UPPERCUT_COST, false));

	/** v0.18.2: The World -- Star Platinum's engine under DIO's names, plus its knives, the Road Roller, the step and ZA WARUDO. */
	public static final List<StandMove> THE_WORLD_MOVES = List.of(
			new StandMove(PLATINUM_SMASH, 1, false, StandConfig.SMASH_COOLDOWN, StandConfig.SMASH_COST, false, "muda_smash"),
			new StandMove(ORA_BARRAGE, 1, false, StandConfig.BARRAGE_COOLDOWN, StandConfig.BARRAGE_STAMINA_PER_SECOND, true, "muda_barrage"),
			new StandMove(KNIFE_THROW, 1, true, TheWorld.KNIFE_COOLDOWN, TheWorld.KNIFE_COST, false),
			new StandMove(ORA_CHASE, 2, false, StandConfig.CHASE_COOLDOWN, StandConfig.CHASE_COST, false, "muda_chase"),
			new StandMove(ROAD_ROLLER, 2, true, TheWorld.ROLLER_COOLDOWN, TheWorld.ROLLER_COST, false),
			new StandMove(STAND_JUMP, 3, false, StandConfig.JUMP_COOLDOWN, StandConfig.JUMP_COST, false, "tw_stand_jump"),
			new StandMove(TIME_STEP, 3, true, TheWorld.STEP_COOLDOWN, TheWorld.STEP_COST, false),
			new StandMove(STAR_BREAKER, 4, false, StandConfig.BREAKER_COOLDOWN, StandConfig.BREAKER_COST, true, "wryyy_breaker"),
			new StandMove(ZA_WARUDO, 4, true, TheWorld.TIME_STOP_COOLDOWN, TheWorld.TIME_STOP_COST, false),
			new StandMove(GUARD, 5, false, StandConfig.GUARD_COOLDOWN, 0f, true, "tw_guard"),
			new StandMove(STAND_GRAB, 5, true, StandConfig.GRAB_COOLDOWN, 0f, false, "tw_grab"),
			new StandMove(UPPERCUT, 6, false, StandConfig.UPPERCUT_COOLDOWN, StandConfig.UPPERCUT_COST, false, "muda_kick"),
			new StandMove(KNIFE_RING, 6, true, TheWorld.RING_COOLDOWN, TheWorld.RING_COST, false));

	/** v0.18.2: Tusk. Infinite Rotation is on C, not Shift+Z: Shift is the dismount key, and Act 4 only works on horseback. */
	public static final List<StandMove> TUSK = List.of(
			new StandMove(NAIL_SHOT, 1, false, Tusk.NAIL_COOLDOWN, 0f, false),
			new StandMove(NAIL_VOLLEY, 1, true, Tusk.VOLLEY_COOLDOWN, Tusk.VOLLEY_COST, false),
			new StandMove(GOLDEN_RECTANGLE, 2, false, Tusk.GOLDEN_COOLDOWN, Tusk.GOLDEN_COST, false),
			new StandMove(HOLE_HUNT, 2, true, Tusk.HUNT_COOLDOWN, Tusk.HUNT_COST, false),
			new StandMove(TUSK_LEAP, 3, false, Tusk.LEAP_COOLDOWN, Tusk.LEAP_COST, false),
			new StandMove(WORMHOLE_TRAVEL, 3, true, Tusk.TRAVEL_COOLDOWN, Tusk.TRAVEL_COST, false),
			new StandMove(WORMHOLE_SHOT, 4, false, Tusk.WORMHOLE_COOLDOWN, Tusk.WORMHOLE_COST, false),
			new StandMove(INFINITE_ROTATION, 6, false, Tusk.INFINITE_COOLDOWN, Tusk.INFINITE_COST, false),
			new StandMove(SLOW_DANCER, 5, false, Tusk.HORSE_COOLDOWN, 0f, false),
			new StandMove(REGROW_NAILS, 5, true, Tusk.REGROW_COOLDOWN, Tusk.REGROW_COST, false));

	/** v0.18.2: Mandom -- Ringo's revolver, the sidestep and the rewind (no Z / C moves). */
	public static final List<StandMove> MANDOM = List.of(
			new StandMove(REVOLVER_SHOT, 1, false, Mandom.SHOT_COOLDOWN, 0f, false),
			new StandMove(FAN_THE_HAMMER, 1, true, Mandom.FAN_COOLDOWN, 0f, false),
			new StandMove(SIDESTEP, 3, false, Mandom.SIDESTEP_COOLDOWN, Mandom.SIDESTEP_COST, false),
			new StandMove(MANDOM_REWIND, 5, false, Mandom.REWIND_COOLDOWN, 0f, false),
			new StandMove(RELOAD, 5, true, Mandom.RELOAD_COOLDOWN, 0f, false));
}
