package com.projecthero.mod.ghostrider;

/**
 * v0.16.5: every Ghost Rider number in one place (static finals, like All Might's / Nova's). Times are in ticks.
 * The kit follows {@code docs/V0165_POWERS_PROPOSAL.md} section 3 as the user approved it.
 */
public final class GhostRiderConfig {
	private GhostRiderConfig() {
	}

	// ---------------------------------------------------------------- resources
	public static final float HELLFIRE_MAX = 100f;
	/**
	 * Hellfire per second, always (transformed or not, day or night, any dimension). v0.16.5 rework (user): "the same rate
	 * as Superman's sun bar" -- the Kryptonian's Solar Energy refill in direct sunlight.
	 */
	public static final float HELLFIRE_REGEN = com.projecthero.mod.kryptonian.KryptonianConfig.SOLAR_SUN_PER_SECOND;
	/** Transformed he keeps Regeneration III (amplifier 2); it costs this much Hellfire a second while it runs. */
	public static final int REGEN_AMPLIFIER = 2;
	public static final float REGEN_HELLFIRE_PER_SECOND = 2f;
	/** +11 melee damage while transformed. */
	public static final double MELEE_BONUS = 11.0;
	/** Transformed: a full diamond set's armour (and he can't wear any). */
	public static final double ARMOR_BONUS = 20.0;
	public static final double TOUGHNESS_BONUS = 8.0;
	/** Transformed, the world fears him: a scan this often (ticks), golems / villagers / animals within these ranges. */
	public static final int FEAR_INTERVAL = 10;
	public static final double GOLEM_RANGE = 16.0;
	public static final double VILLAGER_FEAR_RANGE = 12.0;
	public static final double ANIMAL_FEAR_RANGE = 10.0;
	/** Transformed, every rise in food exhaustion is doubled (he burns through food twice as fast). */
	public static final float HUNGER_FACTOR = 2f;
	public static final float VENGEANCE_MAX = 100f;
	/** Vengeance gained per point of damage dealt to a guilty target (v0.18.11: 1.5 before; full now does much more). */
	public static final float VENGEANCE_PER_DAMAGE = 0.4f;
	/** v0.18.11: every move hits up to this much harder as the bar fills ... */
	public static final float VENGEANCE_POWER = 0.15f;
	/** ... and full it turns his fire blue: this much harder, for this long, the bar running down meanwhile. Unlocks Judgement Day. */
	public static final float BLUE_POWER = 0.3f;
	public static final int BLUE_TICKS = 400;
	/** Vengeance lost per second when nothing guilty has been hit for 10 s. */
	public static final float VENGEANCE_DECAY = 1f;

	// ---------------------------------------------------------------- the change (H)
	/**
	 * v0.18.11 (user: "clothes wrap around the player from the back of each limb ... his face starts to burn and melt away ... make his head
	 * explode in flames"): 96 -> 138 ticks (6.9 s), but his moves are back at {@link #ACT_TICK} (5 s), as he bursts alight; he can walk and be
	 * hit throughout, with his full toughness from the first tick. In ticks since H: the leather wraps on, the face melts, a held breath, the
	 * burst, the head lost in the blaze until {@link #CALM_TICK}, then it settles.
	 */
	public static final int TRANSFORM_TICKS = 138;
	public static final int WRAP_TICKS = 46;
	public static final int MELT_START = 40;
	public static final int MELT_END = 86;
	public static final int BURST_TICK = 94;
	public static final int ACT_TICK = 100;
	public static final int CALM_TICK = 116;
	/** The Half Spirit keeps his own clothes: his change starts this far in (5.2 s in all, moves back after 3.3 s). */
	public static final int HALF_SKIP = 34;
	/** Half Spirit -> full, at night: the leather wraps on, then the fire flares up. */
	public static final int RISE_TICKS = 66;
	public static final int RISE_FLARE = 46;
	/** Turning back: the fire gutters, the flesh closes over the bone, the leather burns off him to ash. Only looks; he is human at once. */
	public static final int REVERT_TICKS = 44;

	/** Ticks into the change as drawn and heard, from ticks since H. */
	public static float changeAge(boolean half, float sinceH) {
		return half ? sinceH + HALF_SKIP : sinceH;
	}
	public static final int TOGGLE_COOLDOWN = 20;
	/** H only turns him back when he has neither dealt nor taken combat damage for this long ... */
	public static final int OUT_OF_COMBAT_TICKS = 100;
	/** ... and no hostile monster is this close. */
	public static final double REVERT_HOSTILE_RANGE = 20.0;
	/**
	 * v0.18.7 (user: "at night he's immortal"): a killing blow on the full Spirit at night turns him into a pillar of hellfire for
	 * this long (can't act, can't be hit, monsters lose him) ...
	 */
	public static final int PILLAR_TICKS = 60;
	/** ... and he reforms with this share of his max health. */
	public static final float REFORM_HEALTH_FRACTION = 0.5f;
	/** v0.18.7: the Half Spirit (by day) hits at this share with every move, and his melee bonus is scaled the same. */
	public static final float HALF_POWER = 0.7f;
	/** The contract's blood price: max health lost until the first transformation (5 hearts). */
	public static final double BLOOD_PRICE = 10.0;

	// ---------------------------------------------------------------- passives (transformed)
	public static final double MAX_HEALTH_BONUS = 6.0;
	/** Undead within this range that target him lose interest and back off (wither skeletons run). */
	public static final double UNDEAD_FEAR_RANGE = 12.0;

	// ---------------------------------------------------------------- bosses
	public static final float BOSS_HEALTH_THRESHOLD = 300f;
	/** A boss takes at most this fraction of its max health from one hit. */
	public static final float BOSS_MAX_FRACTION_PER_HIT = 0.08f;

	// ---------------------------------------------------------------- R: Chain Combo (tap, v0.18.11)
	/** The four lashes: damage, Hellfire, the tick each one lands and the ticks until the next may follow. */
	public static final float[] LASH_DAMAGE = { 13f, 13f, 16f, 26f };
	public static final float[] LASH_COST = { 3f, 3f, 3f, 6f };
	public static final int[] LASH_HIT_TICK = { 2, 2, 3, 6 };
	public static final int[] LASH_NEXT = { 7, 7, 7, 13 };
	/** The combo starts over when the next lash comes later than this after the last could have. */
	public static final int LASH_WINDOW = 16;
	public static final double LASH_ARC_RANGE = 6.5;
	public static final double LASH_ARC_HALF_DEGREES = 75.0;
	public static final double LASH_LINE_RANGE = 8.5;
	/** The overhead slam comes down this far ahead and cracks the ground this wide. */
	public static final double LASH_SLAM_AHEAD = 4.5;
	public static final double LASH_SLAM_RADIUS = 3.2;

	// ---------------------------------------------------------------- hold R: Hellfire Breath
	/** R still down after this long is a hold, not a tap. */
	public static final int BREATH_HOLD_TICKS = 8;
	public static final float BREATH_DAMAGE = 8f;
	public static final int BREATH_HIT_INTERVAL = 5;
	public static final float BREATH_COST_PER_HIT = 3.5f;
	public static final double BREATH_RANGE = 9.0;
	public static final double BREATH_HALF_DEGREES = 14.0;
	public static final int BREATH_BURN_SECONDS = 5;
	public static final int BREATH_COOLDOWN = 20;
	/** v0.16.5 (user): hellfire is a symbiote's weakness -- x1.5 damage and twice the burn (the Breath and the Shotgun). */
	public static final float SYMBIOTE_FACTOR = 1.5f;
	public static final int SYMBIOTE_BURN_SECONDS = 10;

	// ---------------------------------------------------------------- Shift+R: Hellfire Shotgun
	public static final float SHOTGUN_DAMAGE_NEAR = 34f;
	public static final float SHOTGUN_DAMAGE_FAR = 14f;
	public static final double SHOTGUN_RANGE = 9.0;
	public static final double SHOTGUN_HALF_DEGREES = 22.0;
	public static final double SHOTGUN_KNOCKBACK = 2.4;
	public static final int SHOTGUN_FIRE_TICK = 4;
	public static final float SHOTGUN_COST = 25f;
	public static final int SHOTGUN_COOLDOWN = 120;

	// ---------------------------------------------------------------- G: Chain Hook
	public static final double HOOK_RANGE = 14.0;
	public static final float HOOK_DAMAGE = 10f;
	public static final float HOOK_COST = 10f;
	public static final int HOOK_COOLDOWN = 100;
	public static final int HOOK_MISS_COOLDOWN = 20;
	/** How long the chain holds a creature / another player before he must let go. */
	public static final int HOOK_HOLD_TICKS = 60;
	public static final int HOOK_HOLD_TICKS_PLAYER = 24;
	/** Wider than this it is too big to drag: he pulls himself to it instead. */
	public static final double HOOK_MAX_WIDTH = 2.0;
	public static final double HOOK_BREAK_DISTANCE = 20.0;
	public static final int HOOK_LOST_SIGHT_TICKS = 20;
	/** G again hauls it overhead for this long: let go in that time = slam, still held = swing. */
	public static final int HOOK_HAUL_TICKS = 6;
	public static final int HOOK_SLAM_TICKS = 4;
	public static final float HOOK_SLAM_DAMAGE = 28f;
	public static final float HOOK_SLAM_SPLASH = 14f;
	public static final double HOOK_SLAM_RADIUS = 3.5;
	public static final double HOOK_SWING_RADIUS = 4.0;
	public static final double HOOK_SWING_SPEED = 0.42;
	public static final int HOOK_SWING_TICKS = 50;
	public static final float HOOK_SWING_DAMAGE = 14f;
	public static final float HOOK_SWING_SELF_DAMAGE = 4f;
	public static final float HOOK_THROW_DAMAGE = 12f;
	public static final double HOOK_THROW_SPEED = 1.7;
	/** Every shove a player on the hook gets is this share of a creature's. */
	public static final double HOOK_PLAYER_FACTOR = 0.6;
	public static final float HOOK_ZIP_DAMAGE = 18f;

	// ---------------------------------------------------------------- Shift+G: Chain Cyclone
	public static final int CYCLONE_TICKS = 40;
	public static final double CYCLONE_RADIUS = 6.5;
	public static final float CYCLONE_DAMAGE = 7f;
	public static final int CYCLONE_HIT_INTERVAL = 8;
	public static final float CYCLONE_BURST_DAMAGE = 24f;
	public static final double CYCLONE_BURST_RADIUS = 6.0;
	public static final double CYCLONE_BURST_KNOCKBACK = 1.8;
	public static final float CYCLONE_COST = 30f;
	public static final int CYCLONE_COOLDOWN = 240;

	// ---------------------------------------------------------------- X: Hell Cycle / Shift+X: Cycle Jump
	public static final int CYCLE_COOLDOWN = 40;
	/** v0.16.5 rework (user): 15 blocks a second cruising, 30 while the rider sprints; a 4-block step. */
	public static final double CYCLE_CRUISE_BPS = 15.0;
	public static final double CYCLE_SPRINT_BPS = 30.0;
	public static final double CYCLE_STEP = 4.0;
	/**
	 * The movement-speed value that settles at {@code bps} on ordinary ground: a ridden mob adds {@code speed * 0.98}
	 * (the rider's forward input) a tick and keeps 0.6 * 0.91 of its velocity, so it settles at
	 * {@code speed * 0.98 / (1 - 0.546)} blocks a tick.
	 */
	public static double cycleSpeedFor(double bps) {
		return bps / 20.0 * (1.0 - 0.6 * 0.91) / 0.98;
	}

	public static final double CYCLE_SPEED = cycleSpeedFor(CYCLE_CRUISE_BPS);
	public static final double CYCLE_JUMP_DISTANCE = 15.0;
	public static final float CYCLE_JUMP_DAMAGE = 22f;
	public static final double CYCLE_JUMP_RADIUS = 5.0;
	public static final float CYCLE_JUMP_COST = 20f;
	public static final int CYCLE_JUMP_COOLDOWN = 120;
	/** Damage a second to creatures standing in the bike's fire trail. */
	public static final float TRAIL_DAMAGE = 3f;
	public static final int TRAIL_LIFE = 60;
	// ---------------------------------------------------------------- the Hell Cycle's own fighting (v0.18.11)
	/** He whistles; the bike climbs out of the ground over this long, and he is in the saddle at the mount tick. */
	public static final int CYCLE_CALL_TICK = 3;
	public static final int CYCLE_RISE_TICKS = 12;
	public static final int CYCLE_MOUNT_TICK = 16;
	/** Running enemies down, above this many blocks a tick (18 a second); each one at most once a second. */
	public static final double RAM_SPEED = 0.9;
	public static final float RAM_DAMAGE = 14f;
	public static final double RAM_KNOCKBACK = 1.3;
	public static final int RAM_INTERVAL = 20;
	/** R in the saddle: the chain to one side. */
	public static final float RIDE_LASH_DAMAGE = 16f;
	public static final double RIDE_LASH_HALF_DEGREES = 75.0;
	/** G in the saddle: what is hooked is dragged behind the bike. */
	public static final int DRAG_TICKS = 80;
	public static final double DRAG_BEHIND = 4.0;
	public static final double DRAG_SPEED_MAX = 2.2;
	public static final float DRAG_DAMAGE = 5f;
	/** C in the saddle: one full skidding circle, burning. */
	public static final int DRIFT_TICKS = 22;
	public static final double DRIFT_RADIUS = 3.6;
	public static final float DRIFT_DAMAGE = 16f;
	public static final float DRIFT_COST = 15f;
	public static final int DRIFT_COOLDOWN = 120;
	/** v0.16.5 (user): his punches set what they hit on fire, for this long. */
	public static final int PUNCH_BURN_SECONDS = 5;
	/**
	 * v0.16.5 (user): "he can't transform during the day, during the day he can use his moves but only at 60% strength".
	 * As a human (day or night) his moves do this share of their damage. v0.18.7: by day H raises the Half Spirit
	 * ({@link #HALF_POWER}), and sunrise drops the full Spirit to it.
	 */
	public static final float HUMAN_POWER = 0.6f;

	// ---------------------------------------------------------------- Shift+C: Judgement Mark
	public static final double MARK_RANGE = 30.0;
	public static final int MARK_TICKS = 300;
	public static final float MARK_MULTIPLIER = 1.25f;
	public static final float MARK_COST = 20f;
	public static final int MARK_COOLDOWN = 400;

	// ---------------------------------------------------------------- Z: Penance Stare (v0.18.11)
	public static final double STARE_RANGE = 8.0;
	/** The hold: he judges at this tick, and lets go this long after. A player is held for less. */
	public static final int STARE_STRIKE_TICK = 30;
	public static final int STARE_STRIKE_TICK_PLAYER = 18;
	public static final int STARE_END_TICKS = 14;
	public static final float STARE_BASE = 20f;
	/** Extra damage per point of Vengeance; it spends up to this much of the bar (nothing while his fire is blue). */
	public static final float STARE_PER_VENGEANCE = 0.4f;
	public static final float STARE_VENGEANCE_SPENT = 50f;
	/** Extra damage per point of the target's guilt. */
	public static final float STARE_PER_GUILT = 4f;
	public static final float STARE_MAX = 80f;
	/** The undead have little soul left to burn: this share. */
	public static final float STARE_UNDEAD = 0.5f;
	/** Bosses, flat. */
	public static final float STARE_BOSS = 30f;
	/** Players: this, and more for every player they have killed (their own kill statistic). */
	public static final float STARE_PLAYER_BASE = 10f;
	public static final float STARE_PER_PLAYER_KILL = 3f;
	public static final float STARE_PLAYER_MAX = 30f;
	public static final float STARE_COST = 25f;
	public static final int STARE_COOLDOWN = 400;
	/** Where the end of his raised arm is: a victim's throat goes there. */
	public static final double STARE_GRIP_HEIGHT = 1.80;
	public static final double STARE_GRIP_REACH = 0.45;

	// ---------------------------------------------------------------- Shift+Z: Judgement Day (v0.18.11)
	public static final double JUDGE_RADIUS = 16.0;
	public static final int JUDGE_MAX_TARGETS = 12;
	/** He is rooted this long; the chains come up, the dragging begins, and hellfire takes them. */
	public static final int JUDGE_CAST_TICKS = 18;
	public static final int JUDGE_CHAINS_TICK = 10;
	public static final int JUDGE_DRAG_TICK = 38;
	public static final int JUDGE_STRIKE_TICK = 60;
	public static final int JUDGE_END_TICKS = 24;
	public static final int JUDGE_PLAYER_HOLD_TICKS = 24;
	public static final float JUDGE_DAMAGE = 90f;
	public static final float JUDGE_DAMAGE_PLAYER = 24f;
	public static final float JUDGE_COST = 50f;
	public static final int JUDGE_COOLDOWN = 1200;

	// ---------------------------------------------------------------- Shift+X on foot: Hellfire Rush
	public static final float RUSH_DAMAGE = 22f;
	public static final double RUSH_DISTANCE = 12.0;
	public static final double RUSH_SPEED = 1.5;
	public static final double RUSH_KNOCKBACK = 2.2;
	public static final float RUSH_COST = 20f;
	public static final int RUSH_COOLDOWN = 120;

	// ---------------------------------------------------------------- V: Possess Ride (v0.18.11)
	public static final double POSSESS_RANGE = 6.0;
	public static final float POSSESS_COST = 20f;
	public static final int POSSESS_COOLDOWN = 40;
	/** Attribute values a possessed horse is raised to (the best wild one: speed 0.3375, jump 1.0). */
	public static final double POSSESS_HORSE_SPEED = 0.45;
	public static final double POSSESS_HORSE_JUMP = 1.0;
	public static final double POSSESS_HORSE_STEP = 2.0;
	/** Blocks a tick on rails; twice that off them (a plain minecart: 0.4). */
	public static final double POSSESS_CART_SPEED = 0.8;
	public static final double POSSESS_BOAT_PUSH = 0.06;
	/** What he lets go stays unhurt this long. */
	public static final int POSSESS_LET_GO_TICKS = 100;
	public static final double POSSESS_RAM_SPEED = 0.45;
	public static final float POSSESS_RAM_DAMAGE = 12f;

	// ---------------------------------------------------------------- Shift+V: Fire Walk (v0.18.11)
	public static final float FIRE_WALK_COST = 20f;
	public static final int FIRE_WALK_COOLDOWN = 100;
	public static final double FIRE_WALK_RANGE = 32.0;
	public static final double FIRE_WALK_NEAREST = 3.0;
	/** Cosine of how far off his crosshair a fire may be (25 degrees). */
	public static final double FIRE_WALK_AIM = 0.9;
	public static final int FIRE_WALK_TRIES = 24;
	public static final int FIRE_WALK_TICKS = 4;
	public static final double FIRE_WALK_RADIUS = 2.5;
	public static final float FIRE_WALK_DAMAGE = 8f;

	// ---------------------------------------------------------------- C: Chain Guard (hold, v0.18.11)
	public static final int GUARD_MIN_TICKS = 8;
	public static final int GUARD_MAX_TICKS = 80;
	/** A shot caught this soon after C goes down is thrown back at whoever fired it. */
	public static final int GUARD_PERFECT_TICKS = 8;
	/** cos of the half-angle in front of him the chain covers. */
	public static final double GUARD_FRONT_DOT = 0.2;
	/** What gets past the chain is cut to this share, and a melee attacker burns. */
	public static final float GUARD_FACTOR = 0.5f;
	public static final int GUARD_BURN_SECONDS = 4;
	public static final float GUARD_COST = 5f;
	public static final float GUARD_COST_PER_SECOND = 6f;
	public static final int GUARD_COOLDOWN = 30;

	// ---------------------------------------------------------------- the fire his chain and bike leave (HellfireGround)
	public static final int GROUND_FIRE_TICKS = 60;
	public static final int GROUND_FIRE_MAX = 400;
	/** The longest cooldown he has: a saved one further off than this is a clock that went backwards. */
	public static final int LONGEST_COOLDOWN = 1200;

	// ---------------------------------------------------------------- guilt
	/** Guilt a creature earns for hurting him, a villager or a player. */
	public static final int GUILT_HURT = 1;
	/** ... and for killing a villager or a player. */
	public static final int GUILT_KILL = 5;
	public static final int GUILT_MAX = 10;
	/** Guilt is forgotten after this long without new sins. */
	public static final int GUILT_MEMORY_TICKS = 20 * 60 * 5;
}
