package com.projecthero.mod.saiyan;

/**
 * v0.18.2 Saiyan forms: every number of the Saiyan core. Times in ticks. Each form's Power %, entry Ki and drain are in
 * {@link SaiyanForm}; the moves' numbers live in {@code saiyan.kit.SaiyanKitConfig}. The whole spec: {@code docs/SAIYAN_DESIGN.md}.
 */
public final class SaiyanConfig {
	private static final int S = 20;
	private static final int MIN = 60 * S;

	// ---------------------------------------------------------------- the body
	public static final double HEALTH_BONUS = 20.0;
	public static final double SPEED_BONUS = 0.30;
	public static final double MELEE_BONUS = 7.0;
	public static final double ATTACK_SPEED_BONUS = 0.30;
	public static final double KNOCKBACK_RESIST = 0.30;
	/** Vanilla 0.42 jumps 1.25 blocks; 0.56 jumps 2.1. */
	public static final double JUMP_BONUS = 0.14;
	/** On vanilla's 3: no fall at all under 20 blocks (no thud, no particles). v0.18.3: taller falls do no damage either ({@code SaiyanDamage}). */
	public static final double SAFE_FALL_BONUS = 17.0;
	/** Regeneration I: 1 HP every 50 ticks (paused under any Kaioken). */
	public static final float REGEN_AMOUNT = 1.0f;
	public static final int REGEN_INTERVAL = 50;
	/** Hunger drains 25% faster (not in Full Power Super Saiyan). */
	public static final float HUNGER_MULT = 1.25f;

	// ---------------------------------------------------------------- Ki
	/**
	 * Before Zenkai's bonus. v0.18.5 (user: "i want the ki bar to be 100 instead of 200 and it can then be raised to 200 via zenkai boosts"):
	 * every Ki number was halved with it (forms' entry and drain, regen, charge, Battle Hunger, skips, dodges), so every form lasts as long
	 * as before. Zenkai is unchanged (+{@link #ZENKAI_STEP} up to +{@link #ZENKAI_MAX}), so 200 at most.
	 */
	public static final float KI_MAX = 100f;
	public static final float KI_REGEN = 2f;
	/** V held: Ki a second in all, natural regen included (50 in 6.25 s, a full 100 bar in 12.5 s). */
	public static final float CHARGE_RATE = 8f; // v0.18.8 (user): was 6.25f
	/** v0.18.2 (user): "when player wears this armour their ki should regen and be charged 30% faster": a full Goku / Vegeta outfit set
	 *  (top, trousers, boots, mixed is fine) multiplies {@link #KI_REGEN} and {@link #CHARGE_RATE} by this. */
	public static final float OUTFIT_KI_BONUS = 1.3f;
	public static final float HUNGER_KI = 1f;
	public static final float HUNGER_FINISH_KI = 2f;
	/** While transformed, Battle Hunger pays at most once in this long: every hit paying would outrun any form's drain. */
	public static final int HUNGER_FORM_GAP = 2 * S;

	// ---------------------------------------------------------------- forms
	public static final int EXHAUSTED = 15 * S;
	/**
	 * v0.18.2 (user): "once you run out of ki and ui sign ends ... you cant transform again for 30 seconds, if you run out of ki and mui ends
	 * then you cant transform again for 1 minute". No form (Kaioken included) until it runs out.
	 */
	public static final int UI_SIGN_LOCKOUT = 90 * S;
	public static final int MASTERED_UI_LOCKOUT = 180 * S;
	/**
	 * v0.18.7 (user: "a 5 minute cooldown after using them and as the timer goes on you should gain access to more and more forms"): after
	 * -Sign-, Mastered UI or Ultra Ego ends, the staged recovery ({@code SaiyanForms.stageMinute}) replaces the two lockouts above, which no
	 * longer apply: a stage opens every {@link #RECOVERY_STAGE} ticks, the top forms with the last one.
	 */
	public static final int RECOVERY_STAGE = 60 * S, RECOVERY_STAGES = 5, RECOVERY = RECOVERY_STAGE * RECOVERY_STAGES;
	/**
	 * v0.18.3 (user): running out of Ki in any other form locks transforming for 30 s; -Sign- 1 min 30 s and Mastered 3 min (above, were 30 s
	 * and 60 s). {@link #EXHAUSTED} (the panting, the slowness) stays 15 s: after it they move and fight normally but can't transform.
	 */
	public static final int KI_OUT_LOCKOUT = 30 * S;
	public static final int ENTRY_INVULNERABLE = S;
	public static final int ENTRY_INVULNERABLE_GAP = 10 * S;
	public static final double ENTRY_SHOCK_RADIUS = 4.0;
	/** Extra Ki for each unmastered form the wheel skips, on top of the climb's own price. */
	public static final float SKIP_KI = 0f; // v0.18.5 (user): transforming is free, skips too. Before: v0.18.2: was 20 (user: "lower the initial transforming ki cost"); v0.18.5: 12 halved with the bar
	/**
	 * v0.18.5 (user): entering -Sign- leaves Ki as it is (was: topped up to 55%); entering Mastered fills the bar (was 60%). Shares of the
	 * current maximum (Zenkai included).
	 */
	public static final float UI_SIGN_KI_FLOOR = 0f, MASTERED_UI_KI_FLOOR = 1.0f;
	/** v0.18.5 (user): Ultra Instinct (-Sign- or Mastered) can only be entered with at least this share of the Ki bar. Not spent. */
	public static final float UI_KI = 0.30f;
	/** Kaioken's burn stops here and never kills. */
	public static final float BURN_FLOOR = 2f;
	public static final int BURN_EVERY = 10;
	/** How long the transformation burst plays (the client's animation). */
	public static final int TRANSFORM_BURST_TICKS = 16;
	/** v0.18.5 Kaioken rework: x2, x3, x4, x10, x20. */
	public static final double[] KAIOKEN_SPEED = { 0.10, 0.20, 0.30, 0.40, 0.50 };
	/**
	 * v0.18.5 Kaioken rework: time at x4 opens x10, time at x10 opens x20. v0.18.7 (user: "to unlock kaioken x10 player must be in kaioken
	 * x4 for 3 minutes and to unlock kaioken x20 player must be in kaioken x10 for 3 minutes"): 3 min each (were 10); then (user: "kaioken x4 for 1 minute 30 seconds ... kaioken x10 for
	 * 1 minute 30 seconds"): 1:30 each. Compiled-in constants, not a config file, so every world gets the new goal at once. Only time in that
	 * exact step counts; it adds up across sessions in the saved progress (tk4 / tk10), so deaths and relogs keep it.
	 */
	public static final long KAIOKEN_X10_TICKS = 90L * S, KAIOKEN_X20_TICKS = 90L * S;
	/** v0.18.5 Kaioken rework: Z held this long steps Kaioken down instead of raising it. */
	public static final int KAIOKEN_HOLD = 8;
	public static final double SSJ_KNOCKBACK_RESIST = 0.50;
	public static final double SSJ4_ARMOR = 8.0;
	public static final int SSJ4_HEAL_EVERY = 2 * S;
	public static final double SSJ4_HEAL_RANGE = 4.0;
	/** v0.18.2 (user): "Super Saiyan god should heal 1 hp every 1.25 seconds please" (was 3 s). */
	public static final int SSG_HEAL_EVERY = 25;
	public static final double SSG_HIDE_RANGE = 16.0;
	public static final double SSG_ARMOR_IGNORE = 0.40;
	/** What cooldowns are multiplied by in Blue, and in Blue Kaioken. */
	public static final float SSB_COOLDOWN = 0.85f;
	public static final float SSBK_COOLDOWN = 0.60f;
	public static final float SSJ2_CRIT = 0.15f;
	public static final int SSJ2_CHAIN = 3;
	public static final double SSJ2_CHAIN_RANGE = 4.0;
	public static final float SSJ2_CHAIN_SHARE = 0.40f;

	// ---------------------------------------------------------------- unlocks
	public static final float SSJ_UNLOCK_HEALTH = 0.25f;
	public static final double SSJ_LOSS_RANGE = 16.0;
	public static final float AWAKEN_KI = 50f; // v0.18.5: halved with the bar (was 100 of 200)
	/** v0.18.5: time as a Saiyan (any form) before Super Saiyan can awaken. */
	public static final long SSJ_SAIYAN_TICKS = 15L * MIN;
	/** v0.18.5 (user, "1 minute"): time in Super Saiyan before its kills count toward Full Power; then {@link #FULL_KILLS} kills in it. */
	public static final long FULL_POWER_TICKS = 1L * MIN;
	public static final int FULL_KILLS = 100;
	/** v0.18.5: time in Super Saiyan before the Wither's fall unlocks Super Saiyan 2. */
	public static final long SSJ2_TICKS = 15L * MIN;
	/** v0.18.5: time in Super Saiyan 2, then {@link #SSJ3_CHARGE} of charging (V) without a break in it, unlocks Super Saiyan 3. */
	public static final long SSJ3_TICKS = 30L * MIN;
	public static final int SSJ3_CHARGE = 60 * S;
	/** v0.18.5: time in Blue unlocks Blue Kaioken (was: Kaioken III used once). */
	public static final long SSB_KAIOKEN_TICKS = 15L * MIN;
	/**
	 * v0.18.5 flickers (SSJ into 2, 2 into 3, God into Blue, only while the next form is locked): charge at full Ki this long without a
	 * break, and the next form takes over for {@link #FLICKER_TICKS}, then they drop to Base and wait {@link #FLICKER_COOLDOWN}.
	 */
	public static final int FLICKER_CHARGE = 20 * S, FLICKER_TICKS = 20 * S, FLICKER_COOLDOWN = 60 * S;
	/** v0.18.5: time in God before a stronger foe's hit to half health awakens Blue (saiyan.scene.BlueAwakening). */
	public static final long SSB_TICKS = 30L * MIN;
	/** v0.18.5: Blue awakens when a stronger foe's hit leaves them at or under this share of max health. */
	public static final float SSB_HEALTH = 0.50f;
	public static final double WITHER_RANGE = 64.0;
	public static final int MASTERED_DODGES = 500; // v0.18.5 (user; was 100)
	/** v0.18.5 (user): Ultra Instinct (-Sign- or Mastered) can only be entered at or below this share of max health (was under 30%). */
	public static final float UI_HEALTH = 0.38f;
	// v0.18.5: the God ritual (5 helpers within 20 blocks of a Ritual Beacon) lives in saiyan.scene.GodRitual; its gates in SaiyanUnlocks.

	// ---------------------------------------------------------------- Zenkai
	public static final float ZENKAI_HEALTH = 0.10f;
	public static final int ZENKAI_STEP = 5;
	public static final int ZENKAI_MAX = 100;
	public static final int ZENKAI_COOLDOWN = 10 * MIN;
	/** This long without a blow either way and the fight is over. */
	public static final int COMBAT_OVER = 10 * S;

	// ---------------------------------------------------------------- a stronger enemy (the Ultra Instinct trial)
	public static final float STRONG_HEALTH_RATIO = 1.5f;
	public static final int STRONG_WINDOW = 10 * S;

	// ---------------------------------------------------------------- the tail and the Great Ape
	public static final int TAIL_REGROW = 24000;
	public static final int MOON_LOOK = 3 * S;
	public static final int MOON_RESIST = 5 * MIN;
	public static final double APE_ARMOR = 10.0;
	/** v0.18.5 (user): every ape lasts 3 minutes. */
	public static final int APE_TICKS = 3 * MIN;
	public static final int APE_COOLDOWN = 5 * MIN;
	public static final int GOLDEN_APE_TICKS = 3 * MIN;
	public static final int GOLDEN_APE_COOLDOWN = 10 * MIN;
	// v0.18.5 the fight for control (SaiyanApeControl): the beast surges right after the change, then every SURGE_EVERY.
	// v0.18.7 (user: "having it be based on audio isnt good, make it something else ape themed"; picked Chain Break, Easy): each surge
	// is CHAINS chains on the beast's wrists to break in SURGE_TICKS. A and D in turn strain the left arm, then the right: each press on
	// the other side from the last adds CHAIN_PULL to the chain's strain (100 breaks it; the same side twice adds nothing). A lock on
	// the chain flashes a warning for LOCK_WARN ticks, then glows red for LOCK_RED; a press while it's red (LOCK_GRACE ticks of lag
	// allowed) snaps the chain back CHAIN_SNAP and keeps the lock red LOCK_EXTEND more ticks. Calm spells last LOCK_CALM_MIN..MAX.
	// Tuned in a simulation of a careful player (3-3.5 presses a second, human reaction and lag): wins ~90%; ignoring the lock ~30%.
	public static final int SURGE_FIRST = 2 * S;
	public static final int SURGE_EVERY = 60 * S;
	public static final int SURGE_TICKS = 12 * S;
	public static final int CHAINS = 3;
	public static final float CHAIN_PULL = 18f, CHAIN_SNAP = 34f;
	public static final int LOCK_FIRST = 30, LOCK_CALM_MIN = 30, LOCK_CALM_MAX = 55, LOCK_WARN = 8, LOCK_RED = 12, LOCK_GRACE = 3, LOCK_EXTEND = 8;
	/** Presses closer together than this (ticks) count once. */
	public static final int CHAIN_PRESS_GAP = 2;
	/** A rampaging ape hunts anything alive this close (players and pets included). */
	public static final double APE_RAMPAGE_RANGE = 40.0;
	public static final double APE_WARN_RANGE = 64.0;
	/** The Power Ball minigame: a loss means no change and this wait. */
	public static final int POWER_BALL_COOLDOWN = 15 * S;
	public static final int POWER_BALL_HITS = 3;
	/** v0.18.5 (user): the thrown Power Ball's health. Shot down before it bursts, the change is off and the cooldown above starts. */
	public static final float POWER_BALL_HP = 50f;
	/** Golden: this many Great Ape changes (plus Full Power and Super Saiyan 3); SSJ4: the Golden change after this many. */
	public static final int GOLDEN_APES = 5;
	public static final int SSJ4_GOLDENS = 5;
	/** Once Golden has been reached: a Great Ape holding Shift+V this long turns Golden. */
	public static final int APE_GOLD_CHARGE = 20 * S;

	// ---------------------------------------------------------------- flight
	public static final int FLIGHT_TOGGLE_COOLDOWN = 10;
	public static final int FLIGHT_LIFTOFF_GRACE = 10;

	/** How often the server re-sends the Ki bar while it only ticks (everything else goes at once). */
	public static final int SYNC_INTERVAL = 5;
	/** ...and the mastery clocks, when the bar itself isn't moving. */
	public static final int SLOW_SYNC_INTERVAL = 100;

	private SaiyanConfig() {
	}
}
