package com.projecthero.mod.spin;

/**
 * v0.17.3 the Spin (the Spin): every number of the power in one place. The design ({@code docs/SPIN_DESIGN.md}) fixes the
 * damage, costs and durations; the rest (cooldowns where none is given, ranges, speeds, the Perfect Spin window) are chosen here.
 * Times are in ticks.
 */
public final class SpinConfig {
	private SpinConfig() {
	}

	// ---------------------------------------------------------------- passives
	/** No extra hearts: the player keeps 20 health (user, 2026-11-12). */
	public static final double HEALTH_BONUS = 0.0;
	/** +15% movement speed (of the base). */
	public static final double SPEED_BONUS = 0.15;
	/** +11 melee damage: a 12 punch (v0.17.7 City tier; was +4, a 5 punch). */
	public static final double MELEE_BONUS = 11.0;
	/** 40% of every incoming hit taken away (v0.17.7 City tier; was 15%). */
	public static final float DAMAGE_RESIST = 0.40f;
	/** Passive Regeneration I (user, 2026-11-12): 1 health every 50 ticks, the same pace as the vanilla effect. */
	public static final int REGEN_EVERY_TICKS = 50;

	// ---------------------------------------------------------------- the Spin bar
	public static final float SPIN_MAX = 100f;
	/** 4 Spin a second. */
	public static final float SPIN_REGEN_PER_TICK = 4f / 20f;
	/**
	 * v0.17.4 (user: "make spin charge 30% faster when wearing the suit please and also when riding a horse"): the bar refills 30% faster in
	 * Gyro's suit (GyroSuitItem#suitWorn) and 30% faster on a horse; the two add up (+60%, 6.4 a second, with both).
	 */
	public static final float SUIT_SPIN_REGEN_BONUS = 0.30f, RIDING_SPIN_REGEN_BONUS = 0.30f;
	/** How often the bar is re-sent to the clients (it ticks in place on the server). */
	public static final int SYNC_INTERVAL = 5;

	// ---------------------------------------------------------------- riding
	/** On a horse every Spin move hits 30% harder... */
	public static final float RIDING_DAMAGE_MULT = 1.3f;
	/** v0.17.7 City tier: no single Spin hit goes past this after the riding bonus (boss caps still apply on top). */
	public static final float MAX_HIT = 30f;
	/** ...and the Golden Rectangle closes twice as fast. */
	public static final int RIDING_CHARGE_DIVISOR = 2;

	// ---------------------------------------------------------------- the balls
	public static final int BALLS = 2;
	public static final double BALL_RANGE = 30.0;
	/** Blocks a tick outbound (24 blocks a second). */
	public static final double BALL_SPEED = 1.2;
	/** Blocks a tick on the way back (it speeds up to this). */
	public static final double BALL_RETURN_SPEED = 1.5;
	/** Caught when it comes this close to the hand. */
	public static final double BALL_CATCH_DISTANCE = 1.4;
	/**
	 * v0.17.3 tester note ("improve the ball hitbox"): a creature's box is grown by this much on every side when the ball's
	 * path is tested against it (vanilla projectiles use 0.3), so a ball that grazes a mob hits it.
	 */
	public static final double BALL_HIT_MARGIN = 0.45;
	/** A ball that somehow never comes back is caught anyway after this long. */
	public static final int BALL_MAX_LIFE = 200;
	/** Twin Balls: the sideways speed each ball starts with, so they curve in from either side. */
	public static final double TWIN_SIDE_SPEED = 0.55;
	/** Twin Balls: how hard the balls steer back onto the aim point each tick. */
	public static final double TWIN_STEER = 0.22;

	// ---------------------------------------------------------------- the ball items
	/** A destroyed ball (lava, the void) reappears in his inventory after 30 s. */
	public static final int BALL_RESPAWN_TICKS = 30 * 20;
	/** R with an empty main hand recalls a dropped ball lying within this range (further off, or in a chest, it is remade). */
	public static final double RECALL_RANGE = 96.0;
	/** A recalled ball starts its flight home at most this far from him (so it is where entities tick). */
	public static final double RECALL_FLIGHT_MAX = 24.0;
	/** How far round him a thrown ball is looked for when checking for a stuck or lost one. */
	public static final double STUCK_BALL_SEARCH = 96.0;

	// ---------------------------------------------------------------- curving after the look (R / Shift+R, outbound only)
	/** With no creature to home on, the ball bends toward the crosshair line at most this much a tick. */
	public static final double CURVE_LOOK_TURN_DEG = 6.0;
	/** ...easing in: each tick it turns this share of the angle still to go (capped by the line above). */
	public static final double CURVE_EASE = 0.6;
	/** Homing onto a creature under the crosshair: the sharpest turn a tick (turning circle ~6.9 blocks at 24 blocks/s). */
	public static final double CURVE_HOMING_TURN_DEG = 10.0;
	/** Twin Balls swoop harder (they start 28 degrees off to either side). */
	public static final double TWIN_TURN_DEG = 12.0;
	/** The most an R ball may turn over its whole flight out. */
	public static final double CURVE_MAX_TOTAL_DEG = 120.0;
	/** Twin Balls get this much on top for their own swoop in. */
	public static final double TWIN_SWOOP_DEG = 60.0;
	/** No steering while the thrower looks further than this from the ball (turning round never drags it back). */
	public static final double CURVE_LOOK_CONE_DEG = 70.0;
	/** ...except while the ball is still this close to his eyes (it starts at the hand, off to the side). */
	public static final double CURVE_NEAR = 3.0;
	/** A look goal more than this off the ball's heading is ignored (no U-turns). */
	public static final double CURVE_GIVE_UP_DEG = 100.0;
	/** The look goal: the point on the crosshair line this far beyond the ball's own distance. */
	public static final double CURVE_LEAD = 5.0;
	/** A creature counts as "aimed at" within this cone of the crosshair, or the cone of its body plus {@link #CURVE_AIM_SLACK}. */
	public static final double CURVE_AIM_CONE_DEG = 4.0;
	public static final double CURVE_AIM_SLACK = 0.6;
	/** A creature already homed on keeps the lock this much further off the crosshair (no flicker at the edge). */
	public static final double CURVE_KEEP_EXTRA_DEG = 4.0;
	/** Homing only onto creatures it reaches within this much turn. */
	public static final double CURVE_MAX_HOMING_TURN_DEG = 90.0;
	/** The reach check plans with this share of the real turn rate (a safety margin, so a planned curve always lands). */
	public static final double CURVE_REACH_MARGIN = 0.85;

	// ================================================================ v0.17.7 revamp (user-approved layout; every damage number is a
	// placeholder the user sets later). R Steel Ball / Shift+R Wrecking Ball, G Spin Touch / Shift+G Spin Quake, hold Z Golden Spin /
	// hold Shift+Z Ball Breaker, X Spin Step / Shift+X Valkyrie, V Spin Scan / Shift+V Spin Heal, hold C Spin Shield / Shift+C Face Spin.

	// ---------------------------------------------------------------- R: Steel Ball
	public static final float BALL_DAMAGE = 12f; // v0.17.7 City tier: was 10
	/** v0.17.5 (user): the ball hits what it passes through on the way home too, as hard as on the way out (once per creature per throw). */
	public static final float BALL_RETURN_DAMAGE = 12f; // v0.17.7 City tier: was 10
	public static final float BALL_COST = 15f;
	public static final int BALL_COOLDOWN = 10;
	/** A ball hit spins the target for 3 s. */
	public static final int SPIN_TICKS = 60;

	// ---------------------------------------------------------------- Shift+R: Wrecking Ball
	public static final float WRECK_COST = 30f;
	public static final int WRECK_COOLDOWN = 6 * 20;
	/** The ball's own hit when it lands. */
	public static final float WRECK_BALL_DAMAGE = 12f;
	/** Studs that pop off the ball and orbit the target... */
	public static final int WRECK_STUDS = 6;
	/** ...for this long... */
	public static final int WRECK_ORBIT_TICKS = 16;
	/** ...then pelt its left side one after another, this many ticks apart... */
	public static final int WRECK_PELT_GAP = 3;
	/** ...for this much each. */
	public static final float WRECK_STUD_DAMAGE = 3f;
	/** The first stud takes the target's left side away for this long (mobs veer and stumble; players' screens blur and wobble). */
	public static final int WRECK_DISORIENT_TICKS = 5 * 20;
	/** A disoriented mob's heading drifts right this much a tick... */
	public static final float WRECK_VEER_DEG = 9f;
	/** ...and it stumbles sideways every this many ticks, this hard. */
	public static final int WRECK_STUMBLE_EVERY = 8;
	public static final double WRECK_STUMBLE_PUSH = 0.28;
	/** A target this far to a disoriented mob's left (dot of the way to it with the mob's left side) is out of sight: it loses it. */
	public static final double WRECK_BLIND_DOT = 0.25;

	// ---------------------------------------------------------------- G: Spin Touch
	public static final float TOUCH_DAMAGE = 11f;
	public static final float TOUCH_COST = 20f;
	public static final double TOUCH_REACH = 4.0;
	/** The twisted muscles: Slowness III for 3 s. */
	public static final int TOUCH_SLOW_TICKS = 3 * 20;
	public static final int TOUCH_SLOW_AMP = 2;
	/** A mob's dropped held item can't be picked back up for this long. Players are never made to drop anything. */
	public static final int TOUCH_DROP_PICKUP_DELAY = 40;
	public static final int TOUCH_COOLDOWN = 20;

	// ---------------------------------------------------------------- Shift+G: Spin Quake (a cone)
	public static final float QUAKE_DAMAGE = 14f;
	public static final float QUAKE_COST = 25f;
	/** The cone: this long... */
	public static final double QUAKE_RANGE = 8.0;
	/** ...and this wide either side of the look (degrees). */
	public static final double QUAKE_CONE_DEG = 35.0;
	/** Thrown up this hard... */
	public static final double QUAKE_LAUNCH = 0.9;
	/** ...and spun this long. */
	public static final int QUAKE_SPIN_TICKS = 40;
	public static final int QUAKE_COOLDOWN = 3 * 20;
	public static final int QUAKE_BALL_TICKS = 10;

	// ---------------------------------------------------------------- hold Z: Golden Spin
	public static final float GOLDEN_DAMAGE = 12f; // v0.17.7 City tier: was 35 (a non-Perfect release throws a plain Steel Ball instead)
	/** Perfect Spin: double -- 24 through armour. */
	public static final float GOLDEN_PERFECT_DAMAGE = 2f * GOLDEN_DAMAGE;
	public static final float GOLDEN_COST = 50f;
	public static final int GOLDEN_COOLDOWN = 12 * 20;
	public static final double GOLDEN_RANGE = 40.0;
	/** The line's half-width (how close to the line a creature must be). */
	public static final double GOLDEN_WIDTH = 0.6;
	/** The Golden Rectangle closes onto the crosshair after this long (half on a horse). */
	public static final int GOLDEN_CHARGE_TICKS = 30;
	/** Release within this many ticks either side of the close = Perfect Spin (7 ticks, about a third of a second). */
	public static final int PERFECT_WINDOW = 3;
	/** Held this long past the close, the ball goes on its own (not Perfect). */
	public static final int CHARGE_OVERHOLD = 40;

	// ---------------------------------------------------------------- the Perfect streak (passive)
	/** Each Perfect Spin in a row refunds this much Spin... */
	public static final float STREAK_REFUND = 10f;
	/** ...and the next Golden Spin's rectangle closes this many ticks sooner per Perfect in the streak... */
	public static final int STREAK_STEP_TICKS = 3;
	/** ...counting at most this many (30 -> 15 ticks on foot). A miss resets the streak. */
	public static final int STREAK_MAX = 5;
	/** The rectangle never closes faster than this (the Perfect window must still fit). */
	public static final int STREAK_MIN_CHARGE = 2 * PERFECT_WINDOW + 1;

	// ---------------------------------------------------------------- hold Shift+Z: ULTIMATE Ball Breaker
	/**
	 * v0.18.3 rework (user: "Player throws the steel ball and if it hits the target then it spawns in ball breaker, make ball breaker as
	 * big as the steel ball please, then ball breaker explodes in energy and the target takes 500 damage"). Hold Shift+Z to wind up (the
	 * Golden Rectangle, no bonus for a Perfect), let go to throw the ball. On a hit, the tiny figure explodes for this much damage through
	 * armour, to that one target only, bosses included (no cap). Flat: no Perfect doubling.
	 */
	public static final float BREAKER_DAMAGE = 150f; // v0.18.3: the user lowered it from 500 to 150
	/** It takes the whole bar, and only starts charging with a FULL bar. A miss still spends it (and starts the cooldown). */
	public static final float BREAKER_COST = SPIN_MAX;
	public static final int BREAKER_COOLDOWN = 3 * 60 * 20;
	/** How far the thrown ball flies before it turns back. */
	public static final double BREAKER_RANGE = 30.0;
	/** The golden ball flies a little faster than R's (blocks a tick). */
	public static final double BREAKER_BALL_SPEED = 1.5;
	/** From the hit to the explosion: the tiny figure bursts out of the ball, spins, strikes, then explodes. */
	public static final int BREAKER_STRIKE_DELAY = 20;
	/** Withered (the old Ball Breaker's mark, unused by it since v0.18.3): Weakness II and Slowness III for 10 s (and the grey, cracked look). */
	public static final int AGING_TICKS = 10 * 20;
	public static final int AGING_WEAKNESS_AMP = 1;
	public static final int AGING_SLOW_AMP = 2;

	// ---------------------------------------------------------------- X: Spin Step
	public static final float STEP_COST = 10f;
	/** A low skating dash: this many blocks a tick along the ground... */
	public static final double STEP_SPEED = 1.4;
	/** ...for this long (about 11 blocks). On a horse, the horse skates. */
	public static final int STEP_TICKS = 8;
	public static final int STEP_COOLDOWN = 20;
	/** No fall damage until he lands (or this long at most). */
	public static final int STEP_SAFE_TICKS = 40;

	// ---------------------------------------------------------------- Shift+X: Valkyrie
	public static final int VALKYRIE_DEAD_COOLDOWN = 60 * 20;
	public static final int VALKYRIE_WHISTLE_COOLDOWN = 3 * 20;
	/** Vanilla's best horse is 0.3375; Valkyrie runs at 0.42 (about 17 blocks a second). */
	public static final double VALKYRIE_SPEED = 0.42;
	public static final double VALKYRIE_HEALTH = 40.0;
	public static final double VALKYRIE_JUMP = 1.0;
	/** Further than this she is brought round behind you first (another dimension: a fresh Valkyrie comes, the old one leaves). */
	public static final double VALKYRIE_FETCH_DISTANCE = 48.0;
	/** Her path-finding reach while she runs to you (vanilla horses only plan ~16 blocks ahead). */
	public static final double VALKYRIE_FOLLOW_RANGE = 64.0;
	/** She runs in for at most this long, then she is brought next to you and you are put in the saddle anyway. */
	public static final int VALKYRIE_GALLOP_TICKS = 100;
	/** Stuck: no block closer in this long, and she is brought next to you. */
	public static final int VALKYRIE_STUCK_TICKS = 30;
	/** Hold Shift+X this long (while she is out) to send her away. */
	public static final int VALKYRIE_DISMISS_HOLD = 20;
	/** Sent away: Call Valkyrie waits 10 s. */
	public static final int VALKYRIE_DISMISS_COOLDOWN = 10 * 20;
	/** Sent away, she runs off for this long (sooner once out of his sight and 16+ blocks off), then is gone. */
	public static final int VALKYRIE_LEAVE_TICKS = 40;
	public static final String VALKYRIE_LEAVING_TAG = "projecthero_valkyrie_leaving";
	public static final String VALKYRIE_TAG = "projecthero_valkyrie";

	// ---------------------------------------------------------------- V: Spin Scan
	public static final float SCAN_COST = 15f;
	public static final double SCAN_RADIUS = 40.0;
	/** Mobs (not players) within the radius glow through walls for him this long. */
	public static final int SCAN_GLOW_TICKS = 6 * 20;
	/** The ball spins on the ground this long, then hops back to the hand. */
	public static final int SCAN_BALL_TICKS = 40;
	public static final int SCAN_COOLDOWN = 8 * 20;

	// ---------------------------------------------------------------- Shift+V: Spin Heal
	public static final float HEAL_COST = 25f;
	/** 6 hearts over 3 s. */
	public static final float HEAL_TOTAL = 12f;
	public static final int HEAL_TICKS = 60;
	public static final int HEAL_COOLDOWN = 15 * 20;
	/** The player he looks at within this range is healed instead of him. */
	public static final double HEAL_AIM_RANGE = 16.0;

	// ---------------------------------------------------------------- hold C: Spin Shield
	/** Paid when it goes up... */
	public static final float SHIELD_COST = 10f;
	/** ...then this much a tick while held (10 a second); it drops when the bar runs dry. */
	public static final float SHIELD_DRAIN_PER_TICK = 0.5f;
	/** It drops on its own after this long. */
	public static final int SHIELD_MAX_TICKS = 10 * 20;
	/** Projectiles within this range of his chest... */
	public static final double SHIELD_DEFLECT_RADIUS = 3.0;
	/** ...and in front of him (dot of his flat look with the flat way to the projectile above this) are knocked back. */
	public static final double SHIELD_FRONT_DOT = 0.0;
	/** Knocked back at least this fast. */
	public static final double SHIELD_DEFLECT_SPEED = 1.0;
	/** The ball spins this far in front of his chest. */
	public static final double SHIELD_BALL_FORWARD = 0.9;
	/** After the shield drops. */
	public static final int SHIELD_COOLDOWN = 20;

	// ---------------------------------------------------------------- Shift+C: Face Spin
	public static final float FACE_COST = 20f;
	public static final int FACE_TICKS = 20 * 20;
	public static final int FACE_COOLDOWN = 5 * 20;
	/** Mobs this close that can see him when he strikes become witnesses (they may target him again). */
	public static final double FACE_WITNESS_RANGE = 24.0;
}
