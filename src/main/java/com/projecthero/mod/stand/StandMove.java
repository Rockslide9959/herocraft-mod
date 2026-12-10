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
	public static final String NAIL_SLASH = "nail_slash";
	public static final String FOCUSED_NAIL = "focused_nail";
	public static final String WORMHOLE_NAILS = "wormhole_nails";
	public static final String WORMHOLE_UPPERCUT = "wormhole_uppercut";
	public static final String TUSK_LEAP = "tusk_leap";
	public static final String NAIL_GLIDE = "nail_glide";
	public static final String WORMHOLE_TRAVEL = "wormhole_travel";
	/** v0.18.3: Act 4's ultimate (it replaced Golden Spin), and the Golden Rectangle nail a tap of the same key fires. */
	public static final String TUSK_INFINITE_ROTATION = "tusk_infinite_rotation";
	public static final String GOLDEN_RECTANGLE = "tusk_golden_rectangle";
	// Act 4
	public static final String NAIL_STORM = "nail_storm";
	public static final String INFINITE_PUNCH = "infinite_punch";
	public static final String GOLDEN_RIPPER = "golden_ripper";
	public static final String WORMHOLE_BARRAGE = "wormhole_barrage";
	public static final String DIMENSION_TEAR = "dimension_tear";
	public static final String SPIN_COUNTER = "spin_counter";
	public static final String SLOW_DANCER = "slow_dancer";
	public static final String HERBAL_TEA = "herbal_tea";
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

	/** v0.18.2 Tusk round 3: one moveset per Act (Acts 1-4 at index 0-3); the label carries the Act where the move changes with it. */
	public static final List<List<StandMove>> TUSK_ACTS = List.of(tusk(1), tusk(2), tusk(3), tusk(4));

	private static List<StandMove> tusk(int a) {
		List<StandMove> m = new java.util.ArrayList<>();
		String n = "_a" + a;
		m.add(new StandMove(NAIL_SHOT, 1, false, TuskMoves.NAIL_COOLDOWN[a], 0f, false, NAIL_SHOT + n));
		if (a >= 4) { // Act 4 fights with Tusk's fists and Spin (TuskAct4)
			m.add(new StandMove(ORA_BARRAGE, 1, false, StandConfig.BARRAGE_COOLDOWN, StandConfig.BARRAGE_STAMINA_PER_SECOND, true, "tusk_barrage"));
			m.add(new StandMove(NAIL_STORM, 1, true, TuskAct4.STORM_COOLDOWN, TuskAct4.STORM_COST, false));
			m.add(new StandMove(INFINITE_PUNCH, 2, false, TuskAct4.INFINITE_COOLDOWN, TuskAct4.INFINITE_COST, false));
			m.add(new StandMove(GOLDEN_RIPPER, 2, true, TuskAct4.RIPPER_COOLDOWN, TuskAct4.RIPPER_COST, false));
		} else {
			m.add(new StandMove(NAIL_VOLLEY, 1, true, TuskMoves.VOLLEY_COOLDOWN[a], TuskMoves.VOLLEY_COST, false, NAIL_VOLLEY + n));
			m.add(new StandMove(NAIL_SLASH, 2, false, TuskMoves.SLASH_COOLDOWN[a], TuskMoves.SLASH_COST, false, NAIL_SLASH + n));
			m.add(new StandMove(FOCUSED_NAIL, 2, true, TuskMoves.FOCUS_COOLDOWN[a], TuskMoves.FOCUS_COST, false, FOCUSED_NAIL + n));
		}
		m.add(new StandMove(TUSK_LEAP, 3, false, Tusk.LEAP_COOLDOWN, Tusk.LEAP_COST, false));
		m.add(new StandMove(NAIL_GLIDE, 3, false, Tusk.GLIDE_COOLDOWN, Tusk.GLIDE_COST[a], true, NAIL_GLIDE + n));
		if (a >= 3) {
			m.add(new StandMove(WORMHOLE_TRAVEL, 3, true, TuskMoves.TRAVEL_COOLDOWN[a], TuskMoves.TRAVEL_COST, false, WORMHOLE_TRAVEL + n));
		}
		if (a >= 4) {
			m.add(new StandMove(WORMHOLE_BARRAGE, 4, false, TuskAct4.HOLES_COOLDOWN, TuskAct4.HOLES_COST, false));
			m.add(new StandMove(TUSK_INFINITE_ROTATION, 4, true, TuskFinale.COOLDOWN, TuskFinale.COST, true));
			m.add(new StandMove(GOLDEN_RECTANGLE, 4, true, TuskFinale.RECT_COOLDOWN, TuskFinale.RECT_COST, false));
		} else if (a >= 2) {
			m.add(new StandMove(WORMHOLE_NAILS, 4, false, TuskMoves.RETURN_COOLDOWN[a], TuskMoves.RETURN_COST, false, WORMHOLE_NAILS + n));
		}
		m.add(new StandMove(SLOW_DANCER, 5, false, Tusk.HORSE_COOLDOWN, 0f, false));
		m.add(new StandMove(HERBAL_TEA, 5, true, Tusk.TEA_COOLDOWN, Tusk.TEA_COST, false));
		if (a >= 4) {
			m.add(new StandMove(DIMENSION_TEAR, 6, false, TuskAct4.TEAR_COOLDOWN, TuskAct4.TEAR_COST, false));
			m.add(new StandMove(SPIN_COUNTER, 6, true, TuskAct4.COUNTER_COOLDOWN, TuskAct4.COUNTER_COST, false));
		} else if (a == 3) {
			m.add(new StandMove(WORMHOLE_UPPERCUT, 6, false, TuskMoves.UPPERCUT_COOLDOWN[a], TuskMoves.UPPERCUT_COST, false, WORMHOLE_UPPERCUT + n));
		}
		return List.copyOf(m);
	}

	/** v0.18.2: Mandom -- Ringo's revolver, the sidestep and the rewind (no Z / C moves). */
	public static final List<StandMove> MANDOM = List.of(
			new StandMove(REVOLVER_SHOT, 1, false, Mandom.SHOT_COOLDOWN, 0f, false),
			new StandMove(FAN_THE_HAMMER, 1, true, Mandom.FAN_COOLDOWN, 0f, false),
			new StandMove(SIDESTEP, 3, false, Mandom.SIDESTEP_COOLDOWN, Mandom.SIDESTEP_COST, false),
			new StandMove(MANDOM_REWIND, 5, false, Mandom.REWIND_COOLDOWN, 0f, false),
			new StandMove(RELOAD, 5, true, Mandom.RELOAD_COOLDOWN, 0f, false));
}
