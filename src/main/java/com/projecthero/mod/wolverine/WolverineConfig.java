package com.projecthero.mod.wolverine;

/**
 * Every Wolverine tunable in one place (v0.12.1) -- damage, cooldowns, ranges, regeneration tiers,
 * resistances. Nothing else in the package hard-codes a balance number. All times are game ticks.
 */
public final class WolverineConfig {
	private WolverineConfig() {
	}

	private static final int S = 20;

	// ---- healing factor (v0.12.20: flat -- no health tiers, no Rage bonus, no Death Surge halving) ----
	/** Health restored every {@link #REGEN_INTERVAL_TICKS}: a flat 1.5 HP every 5 ticks (6 HP/s). */
	public static final float REGEN_HP = 1.5f;
	public static final int REGEN_INTERVAL_TICKS = 5;
	/** v0.12.40: every HP the healing factor restores is paid from a pool of this many HP (v0.12.41: 250); at 0 it stops healing. */
	public static final float HEAL_POOL_MAX = 250.0f;
	/** The pool only refills after this long without TAKING damage... */
	public static final int HEAL_POOL_REGEN_DELAY_TICKS = 5 * S;
	/** ...at this many HP a second. */
	public static final float HEAL_POOL_REGEN_PER_SECOND = 4.0f; // v0.18.2: 5 -> 4 (a bit over a minute from empty)
	/** v0.18.2: with less than this share of the pool left he heals at {@link #LOW_POOL_HEAL_FACTOR} speed. */
	public static final float LOW_POOL_FRACTION = 0.25f;
	public static final float LOW_POOL_HEAL_FACTOR = 0.5f;

	// ---- open wounds (v0.18.2) ----
	/** One hit of this share of his max health or more tears a wound open... */
	public static final float WOUND_FRACTION = 0.25f;
	/** ...which takes this much healing time to close (it waits while the pool is empty)... */
	public static final int WOUND_TICKS = 5 * S;
	/** ...and until then every HP he heals costs this many times as much. */
	public static final float WOUND_COST_FACTOR = 2.0f;

	// ---- Focus (hold N, v0.18.2) ----
	/** Healing, wounds and skin all mend this many times faster... */
	public static final int FOCUS_SPEED = 3;
	/** ...at this many times the Healing Factor per point. */
	public static final float FOCUS_COST_FACTOR = 2.0f;
	/** Moving further than this from where it started ends it. */
	public static final double FOCUS_MOVE_LIMIT = 0.2;

	// ---- lethal falls (v0.12.43) ----
	/** A fall that would kill him is survived at half a heart: the Healing Factor pool soaks the damage, up to this much. Anything beyond is not taken. */
	public static final float FALL_SURVIVE_MAX_ABSORB = 100.0f; // v0.18.2: the pool must cover the whole price, or it is an ordinary lethal hit
	/** After such a fall: Slowness VI (amplifier 5) for 20 s; his legs show raw flesh for 20 s, then the skin fades back over 20 s. */
	public static final int FALL_SLOW_TICKS = 20 * S;
	public static final int FALL_SLOW_AMPLIFIER = 5;
	public static final int LEG_FLESH_HOLD_TICKS = 20 * S;
	public static final int LEG_FLESH_FADE_TICKS = 20 * S;

	// ---- emergency healing ----
	/** Health (fraction of max) he is left at when the death resurrection fires. */
	public static final float EMERGENCY_HEAL_FRACTION = 0.30f;
	/**
	 * v0.15.18: no cooldown / one-use limit any more -- every lethal hit fires a Death Surge, but each one costs Healing Factor.
	 * v0.18.2: 80 for the first and {@link #SURGE_COST_STEP} more for each one before his skin is whole again (80, 120, 160...).
	 * With less than that in the pool the surge does not fire and he dies normally.
	 */
	public static final float SURGE_HEAL_POOL_COST = 80.0f;
	public static final float SURGE_COST_STEP = 40.0f;
	/** v0.18.2: growing skin back drains this much Healing Factor a second (40 for the whole body); an empty pool only pauses it. */
	public static final float SKIN_POOL_PER_SECOND = 2.0f;
	/** The first part of a Death Surge he cannot take any damage (v0.12.20: 5 s, was 10 s). */
	public static final int EMERGENCY_INVULN_TICKS = 5 * S;
	/** The Death Surge keeps bleeding for this long (the bleed used to be tied to the invulnerability window). */
	public static final int EMERGENCY_BLEED_TICKS = 15 * S;
	/**
	 * v0.15.18: the raw flesh only knits back into skin while he is at FULL health -- this many ticks of full HP in total
	 * (progress 0 -> 1). Dropping below full HP pauses it; it never resets except on a new surge.
	 */
	public static final int SKIN_RECOVERY_TICKS = 20 * S;
	/** The Death Surge debuffs (Slowness III + Blindness + Weakness I), red screen border and shredded suit last until the skin is this far back. */
	public static final float SURGE_DEBUFF_UNTIL = 0.5f;
	/** Deploying the claws tears through his hands: this much damage (armour-bypassing). */
	public static final float CLAW_DEPLOY_DAMAGE = 4.0f;
	/** A damaged suit stays torn this long per damage stage (4 stages: fully repaired 20 s after the last damage). */
	public static final int SUIT_REPAIR_TICKS_PER_STAGE = 5 * S;

	// ---- survivability ----
	public static final float DAMAGE_REDUCTION = 0.35f;
	/** v0.18.2: the bone tier -- lighter skeleton, softer claws. */
	public static final float BONE_DAMAGE_REDUCTION = 0.20f;
	/** v0.18.2: every claw move and claw punch of the bone tier deals this share of the adamantium numbers. */
	public static final float BONE_DAMAGE_FACTOR = 0.80f;
	/** v0.18.2: adamantium claws ignore this share of the target's armour. */
	public static final float ARMOUR_IGNORED = 0.30f;
	public static final float RAGE_DAMAGE_REDUCTION = 0.20f;
	public static final float FALL_REDUCTION = 0.75f;
	public static final double KNOCKBACK_RESISTANCE = 0.75;
	/** Added on top during Rage and Claw Dash -- the attribute is clamped to 1.0 (total immunity). */
	public static final double KNOCKBACK_RESISTANCE_BONUS = 0.25;
	/** Poison / Wither duration multiplier (strong resistance: they last a quarter as long). */
	public static final float POISON_WITHER_DURATION_FACTOR = 0.25f;

	// ---- physique ----
	/**
	 * His strength: +3 to EVERY melee hit, whatever he holds (v0.16.1 -- an {@code ATTACK_DAMAGE} modifier, so it stacks on a
	 * sword's or axe's own damage: bare hand 1 + 3 = 4, iron sword 6 + 3 = 9). Counted once, never per weapon.
	 */
	public static final double MELEE_BONUS_DAMAGE = 3.0;
	/**
	 * Claws out AND an empty hand: the claws' own +8 on top (1 + 3 + 8 = 12). The claws ARE his weapon, so this is the
	 * weapon's damage, not a second strength bonus -- and nothing can be held with them out, so it never meets a sword's.
	 */
	public static final double CLAW_MELEE_BONUS = 8.0;
	/** v0.18.2: bone claws -- 1 + 3 + 5.6 = 9.6, 80% of the adamantium 12. */
	public static final double BONE_CLAW_MELEE_BONUS = 5.6;
	public static final double SPEED_BONUS = 0.0; // v0.12.21: the passive +40% (Speed II-III) is gone; Rage still adds speed
	public static final double JUMP_BONUS = 0.30; // ~2.1 blocks: clears a 2-block wall
	/** Passive strength mining bonus; claws add {@link #CLAW_MINING_BONUS} on top (1.5x total). */
	public static final double STRENGTH_MINING_BONUS = 0.20;
	public static final double CLAW_MINING_BONUS = 0.30;

	// ---- enhanced senses ----
	/** Mobs hunting the Wolverine (targeting him) within this many blocks glow orange -- for his client only. */
	public static final double HUNTER_RADIUS = 40.0;
	/** How often the server refreshes his list of hunters. */
	public static final int HUNTER_SCAN_TICKS = 10;
	/** N key -- Sniff: every living thing within this many blocks is highlighted... */
	public static final double SNIFF_RADIUS = 40.0;
	/** ...for this long. No cooldown; only a tiny anti-spam guard. */
	public static final int SNIFF_TICKS = 20 * S;
	public static final int SNIFF_SPAM_GUARD = 10;

	// ---- Scent Track (Shift+N, v0.18.2) ----
	public static final int TRACK_TICKS = 30 * S;
	/** The trail is lost once the target is further away than this. */
	public static final double TRACK_MAX_BLOCKS = 100.0;
	/** How far he can pick a target by looking at it. */
	public static final double TRACK_AIM_BLOCKS = 48.0;
	/** A player's trail runs this far behind them: it shows where they went, never where they are. */
	public static final int TRACK_PLAYER_LAG_TICKS = 3 * S;
	public static final int TRACK_COOLDOWN = 2 * S;

	/** Wolverine's forward box strikes (the dash, Claw Rush, Barrage) are this wide (blocks). */
	public static final double STRIKE_WIDTH = 3.0;

	// ---- Ability 1: Claw Rush (R, v0.18.2) -- three slashes walking forward ----
	public static final float[] RUSH_DAMAGE = {8.0f, 8.0f, 12.0f};
	/** Ticks after the press each slash bites (the visible contact of the clip in {@code WolverineClawPose}). */
	public static final int[] RUSH_HITS = {4, 10, 17};
	public static final double RUSH_RANGE = 3.5;
	/** Forward push (blocks a tick) given {@link #RUSH_PUSH_LEAD} ticks before each slash lands. */
	public static final double RUSH_PUSH = 0.6;
	public static final int RUSH_PUSH_LEAD = 3;
	public static final int RUSH_COOLDOWN = 2 * S;

	// ---- Ability 2: Impale (G, v0.18.2) -- stab, lift, throw ----
	/** 22 in all: the stab, then the claws tearing out on the throw. */
	public static final float IMPALE_STAB_DAMAGE = 14.0f;
	public static final float IMPALE_THROW_DAMAGE = 8.0f;
	public static final double IMPALE_RANGE = 3.5;
	public static final int IMPALE_STAB_TICK = 4;
	public static final int IMPALE_THROW_TICK = 22;
	public static final double IMPALE_THROW_SPEED = 1.25;
	public static final double IMPALE_THROW_UP = 0.45;
	/** Wider or taller than this is too big to lift (bosses are never lifted). */
	public static final double IMPALE_MAX_WIDTH = 1.6;
	public static final double IMPALE_MAX_HEIGHT = 3.0;
	public static final int IMPALE_COOLDOWN = 7 * S;
	public static final int IMPALE_MISS_COOLDOWN = 2 * S;

	// ---- Ability 4: Berserker Barrage (Z, v0.18.2) -- a planted forward flurry ----
	public static final int BARRAGE_STRIKES = 8;
	public static final float BARRAGE_DAMAGE = 6.0f;
	public static final int BARRAGE_FIRST_HIT = 5;
	public static final int BARRAGE_INTERVAL_TICKS = 3;
	public static final double BARRAGE_RANGE = 4.0;
	public static final int BARRAGE_COOLDOWN = 16 * S;

	// ---- Ability 3: Claw Dash (X) ----
	public static final double DASH_BLOCKS = 21.0;
	public static final float DASH_DAMAGE = 12.0f;
	/** Safety cap only -- the dash normally ends the moment the Wolverine lands. */
	public static final int DASH_MAX_TICKS = 30;
	/** How far in front of the Wolverine a seized enemy is held while he drags it along. */
	public static final double DASH_GRAB_DISTANCE = 1.6;
	/** Ticks of the player's velocity the grabbed entity is placed ahead by, to stay in front despite tick order and latency. */
	public static final double DASH_GRAB_LEAD_TICKS = 2.0;
	public static final double DASH_HIT_RADIUS = 2.0;
	public static final int DASH_COOLDOWN = 6 * S;

	// ---- Ability 6: Berserker Rage (C) -- gated by a rage bar, not a cooldown ----
	public static final int RAGE_TICKS = 30 * S;
	public static final float RAGE_BAR_MAX = 100.0f;
	/** Bar points gained per point of damage the Wolverine takes / deals (not gained while raging). */
	/** Bar points (of 100) gained for every hit he lands or takes -- flat, whatever the damage. */
	public static final float RAGE_PER_HIT = 1.0f;
	/** The Rage bar starts draining after this long without dealing or taking damage... */
	public static final int RAGE_DRAIN_DELAY_TICKS = 10 * S;
	/** ...at this many bar points per tick (5% of the bar per second: a full bar empties in 20 s). */
	public static final float RAGE_DRAIN_PER_TICK = 5.0f / S;
	public static final double RAGE_DAMAGE_BONUS = 0.50;
	public static final double RAGE_SPEED_BONUS = 0.30;

	// ---- Ability 5: Frenzy (V) ----
	public static final int FRENZY_STRIKES = 5;
	public static final float FRENZY_DAMAGE = 8.0f;
	public static final double FRENZY_RANGE = 4.0;
	public static final int FRENZY_INTERVAL_TICKS = 4; // ~0.2 s
	public static final int FRENZY_COOLDOWN = 15 * S;
	/** v0.15.21: every Frenzy strike also catches whoever stands right by its target, for part of the damage. */
	public static final double FRENZY_SPLASH_RADIUS = 2.0;
	public static final float FRENZY_SPLASH_FACTOR = 0.4f;

	// ---- Shift+Z: Adamantium Execution, adamantium tier only -- hold to charge, release to strike ----
	/** Hold the key this long; on release after a full charge the execution fires. */
	public static final int EXECUTION_CHARGE_TICKS = 5 * S;
	/** A charge whose release was never received (GUI opened, etc.) is dropped after this long. */
	public static final int EXECUTION_CHARGE_TIMEOUT = 30 * S;
	public static final float EXECUTION_DAMAGE = 60.0f;
	/** v0.13.4: raised 4 -> 10 -- both the targeting reach and how far the lunge itself can cover, so
	 * "launch directly towards the target" reaches the whole targetable distance, not just the last
	 * couple of blocks of it. */
	public static final double EXECUTION_RANGE = 10.0;
	public static final double EXECUTION_LUNGE_BLOCKS = 10.0;
	public static final int EXECUTION_COOLDOWN = 30 * S;
	/** Cooldown when the strike finds nothing to hit -- no full 30 s penalty for a whiff. */
	public static final int EXECUTION_MISS_COOLDOWN = 8 * S;

	/** v0.13.9: holding right-click with the claws out blocks -- incoming damage cut by this fraction (anything
	 * a shield can't stop, e.g. fall, fire, starvation, magic, still goes through untouched). Replaces the old
	 * right-click off-hand strike; left click now picks a random hand instead. */
	public static final float BLOCK_DAMAGE_REDUCTION = 0.30f;

	// ---- v0.16.1 Shift moves (Sneak + the same key; each has its own cooldown, separate from the base move) ----
	/** Shift+R Rising Uppercut: a low-to-high slash that launches what it hits. */
	public static final float UPPERCUT_DAMAGE = 14.0f;
	public static final double UPPERCUT_RANGE = 3.5;
	public static final double UPPERCUT_WIDTH = 2.5;
	public static final double UPPERCUT_LAUNCH = 0.95;
	public static final int UPPERCUT_COOLDOWN = 4 * S;
	/** Shift+G Whirlwind: two 360-degree spins, each hitting everything around him. */
	public static final float WHIRLWIND_DAMAGE_EACH = 10.0f;
	public static final double WHIRLWIND_RADIUS = 3.5;
	public static final int WHIRLWIND_SPINS = 2;
	public static final int WHIRLWIND_SPIN_TICKS = 8;
	public static final int WHIRLWIND_COOLDOWN = 7 * S;
	/** Shift+X Pounce: leap onto the targeted enemy, pin it (not bosses) and rake it. */
	public static final double POUNCE_RANGE = 14.0;
	public static final double POUNCE_REACH = 2.4;
	public static final int POUNCE_MAX_TICKS = 25;
	public static final int POUNCE_PIN_TICKS = 30;
	public static final int POUNCE_RAKES = 3;
	public static final int POUNCE_RAKE_GAP = 6;
	public static final float POUNCE_RAKE_DAMAGE = 6.0f;
	/** Anything with at least this much max health counts as a boss: hit, never pinned. */
	public static final float POUNCE_BOSS_HEALTH = 150.0f;
	public static final int POUNCE_COOLDOWN = 10 * S;
	/** Shift+C Feral Roar: knockback + Weakness I to everything nearby. Not gated by the rage bar. */
	public static final double ROAR_RADIUS = 6.0;
	public static final double ROAR_KNOCKBACK = 1.2;
	public static final int ROAR_WEAKNESS_TICKS = 5 * S;
	public static final int ROAR_COOLDOWN = 20 * S;
	/** Shift+V Bleed Flurry: six fast slashes in a forward cone, each leaving the target lacerated. */
	public static final int FLURRY_STRIKES = 6;
	public static final int FLURRY_INTERVAL_TICKS = 3;
	public static final float FLURRY_DAMAGE = 5.0f;
	public static final double FLURRY_RANGE = 3.5;
	/** Laceration: this much damage every second for {@link #LACERATE_SECONDS} (one bleed per target per flurry). */
	public static final float LACERATE_DAMAGE = 1.0f;
	public static final int LACERATE_SECONDS = 4;
	public static final int FLURRY_COOLDOWN = 12 * S;
	/** Claw toggle spam guard. */
	public static final int TOGGLE_COOLDOWN = 8;
}
