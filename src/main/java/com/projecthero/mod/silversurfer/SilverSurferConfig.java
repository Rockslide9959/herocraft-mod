package com.projecthero.mod.silversurfer;

/**
 * v0.17.1: every Silver Surfer number in one place (ticks unless noted; damage in half-hearts).
 * v0.18.8 revamp (user): S tier like Thor / Kryptonian / Adam Warlock -- moves 22-30, the ultimate's finale 60, no single hit
 * over 60; every cost about 40% lower; a flat 4 a second refill; defence moved to C, the strong moves and the ultimate to Z.
 */
public final class SilverSurferConfig {
	private SilverSurferConfig() {
	}

	// ---------------------------------------------------------------- the Power Cosmic
	public static final float COSMIC_MAX = 100f;
	/** v0.18.8 (user): one flat refill a second everywhere (was 6 under open sky, 1.5 covered). */
	public static final float COSMIC_REGEN = 4f;
	/** Sprint-surfing burns this much a second, the boost double (cruising is free). */
	public static final float SPRINT_SURF_COST_PER_SECOND = 0.5f; // v0.18.8: was 1
	/** Cosmic Awareness burns this much a second while it is on. */
	public static final float AWARENESS_COST_PER_SECOND = 0.25f; // v0.18.8: was 0.5

	// ---------------------------------------------------------------- flight (blocks / second)
	/** Light-Speed (Shift+X), blocks a second. */
	public static final double LIGHT_SPEED_BPS = 150.0;
	public static final double VERTICAL_BPS = 20.0;
	/** Fraction of the gap to the wanted velocity closed a tick (high speeds want a quick, firm response). */
	public static final double FLIGHT_ACCELERATION = 0.14;
	public static final double FLIGHT_REVERSE = 0.30;
	public static final double FLIGHT_IDLE = 0.22;

	// ---------------------------------------------------------------- R: Power Cosmic Blast (tap bolt / hold beam)
	public static final float BOLT_DAMAGE = 24f; // v0.18.8: was 15f
	public static final float BOLT_COST = 2f; // v0.18.8: was 4
	public static final int BOLT_COOLDOWN = 12;
	public static final double BOLT_SPEED = 3.0;
	public static final double BOLT_RANGE = 48.0;
	/** Holding R this long turns the tap into the channelled beam. */
	public static final int BEAM_HOLD_TICKS = 8;
	public static final float BEAM_DAMAGE = 4.5f; // v0.18.8 (user): 18 a second (4.5 every 5 ticks); was 5f
	public static final int BEAM_INTERVAL = 5;
	public static final float BEAM_COST_PER_SECOND = 5f; // v0.18.8: was 8
	public static final int BEAM_MAX_TICKS = 100;
	public static final double BEAM_RANGE = 40.0;
	public static final int BEAM_COOLDOWN = 30;

	// ---------------------------------------------------------------- Shift+R: Cosmic Barrage
	public static final int BARRAGE_ORBS = 6; // v0.18.8: was 8
	public static final float BARRAGE_DAMAGE = 22f; // v0.18.8: was 12f
	public static final float BARRAGE_COST = 15f; // v0.18.8: was 25
	public static final int BARRAGE_COOLDOWN = 200;
	public static final double BARRAGE_RANGE = 32.0;
	public static final double BARRAGE_SPEED = 1.1;
	public static final int BARRAGE_LIFE = 80;

	// ---------------------------------------------------------------- G: Board Strike
	public static final float BOARD_DAMAGE = 26f; // v0.18.8: was 20f
	public static final int BOARD_CHAIN = 5;
	public static final double BOARD_CHAIN_RANGE = 9.0;
	public static final double BOARD_RANGE = 24.0;
	public static final double BOARD_SPEED = 1.6;
	public static final int BOARD_MAX_LIFE = 120;
	public static final float BOARD_COST = 8f; // v0.18.8: was 15
	public static final int BOARD_COOLDOWN = 120;
	/** In flight: the ram charge. */
	public static final float RAM_DAMAGE = 28f; // v0.18.8: was 20f
	public static final int RAM_TICKS = 10;
	public static final double RAM_SPEED = 3.5;

	// ---------------------------------------------------------------- hold G: Board Orbit (v0.18.8, new)
	/** Holding G (or Z) this long turns the tap into the hold move. */
	public static final int HOLD_TICKS = 8;
	public static final int ORBIT_TICKS = 100;
	public static final float ORBIT_DAMAGE = 22f;
	/** Each creature can be cut once every this many ticks. */
	public static final int ORBIT_HIT_INTERVAL = 10;
	/** The board's circle around him (blocks) and how far past it a creature still gets cut. */
	public static final double ORBIT_RADIUS = 2.6;
	public static final double ORBIT_REACH = 1.4;
	/** Radians a tick (about 1.4 turns a second). */
	public static final double ORBIT_SPIN = 0.45;
	/** v0.18.8 (user): "pull them in" -- creatures out to this far are drawn in to the saw's ring (never shoved out). */
	public static final double ORBIT_PULL_RANGE = 7.0;
	/** Blocks a tick at most the pull draws a creature inward (gentle; scaled down as it reaches the ring). */
	public static final double ORBIT_PULL = 0.18;
	public static final float ORBIT_COST = 15f;
	public static final int ORBIT_COOLDOWN = 200;

	// ---------------------------------------------------------------- Shift+G: Transmutation
	public static final int STATUE_TICKS = 240; // v0.17.1 (user): was 100
	/** Players (when hard crowd control on players is allowed) are only held half as long. */
	public static final int STATUE_PLAYER_TICKS = 50;
	public static final float SHATTER_BONUS = 24f; // v0.18.8: was 16
	public static final float BOSS_TRANSMUTE_DAMAGE = 22f; // v0.18.8: was 6
	public static final double TRANSMUTE_RANGE = 32.0;
	public static final float TRANSMUTE_COST = 18f; // v0.18.8: was 30
	public static final int TRANSMUTE_COOLDOWN = 360;

	// ---------------------------------------------------------------- X: Cosmic Dash
	public static final double DASH_DISTANCE = 150.0; // v0.17.1 (user): was 30.0
	public static final float DASH_DAMAGE = 22f; // v0.18.8: was 9
	public static final float DASH_COST = 8f; // v0.18.8: was 15
	public static final int DASH_COOLDOWN = 80;

	// ---------------------------------------------------------------- Shift+X: Light-Speed
	/** Three seconds -- 450 blocks, capped so the burst can't outrun chunk loading for long. */
	public static final int LIGHT_SPEED_TICKS = 60;
	public static final float LIGHT_SPEED_COST = 20f; // v0.18.8: was 35
	public static final int LIGHT_SPEED_COOLDOWN = 400;
	/** What anything in the way takes (once per burst). */
	public static final float LIGHT_SPEED_RAM_DAMAGE = 22f; // v0.18.8: was 8

	// ---------------------------------------------------------------- C: Cosmic Barrier (hold; v0.18.8: moved from Z)
	public static final float BARRIER_HP = 40f;
	public static final float BARRIER_COST_PER_SECOND = 2f; // v0.18.8: was 4
	public static final int BARRIER_MAX_TICKS = 160;
	public static final int BARRIER_COOLDOWN = 120;
	public static final int BARRIER_BREAK_COOLDOWN = 240;
	/** Cosine of the half-angle in front of him the barrier covers. */
	public static final double BARRIER_ARC = 0.0;
	public static final double REFLECT_RANGE = 3.5;
	/** v0.18.8: letting go fires what the barrier soaked (the hits as they came in) back as a forward blast, at most this. */
	public static final float BARRIER_BLAST_MAX = 30f;
	public static final double BARRIER_BLAST_RANGE = 12.0;
	/** Cosine of the blast cone's half-angle (about 35 degrees). */
	public static final double BARRIER_BLAST_ARC = 0.82;

	// ---------------------------------------------------------------- Shift+C: Molecular Phase (v0.18.8: moved from Shift+Z)
	public static final int PHASE_TICKS = 300; // v0.17.1 (user): a HOLD now -- at most 15 s held (was a fixed 4 s)
	/** v0.17.1: holding the phase drains this much Power Cosmic a second (on top of PHASE_COST to start it). */
	public static final float PHASE_COST_PER_SECOND = 2f; // v0.18.8: was 4
	public static final float PHASE_COST = 18f; // v0.18.8: was 30
	public static final int PHASE_COOLDOWN = 320;

	// ---------------------------------------------------------------- V: Cosmic Awareness (toggle) / Shift+V Healing Touch
	public static final double AWARENESS_RANGE = 100.0;
	public static final int AWARENESS_ORE_RADIUS = 24;
	public static final int AWARENESS_COOLDOWN = 20;
	public static final float HEAL_AMOUNT = 10f;
	public static final double HEAL_RADIUS = 8.0;
	public static final float HEAL_COST = 18f; // v0.18.8: was 30
	public static final int HEAL_COOLDOWN = 500;

	// ---------------------------------------------------------------- Z: Cosmic Nova / hold Z Gravity Well / Shift+Z Herald's Meteor Storm (v0.18.8: moved from C)
	public static final double NOVA_RADIUS = 10.0;
	public static final float NOVA_DAMAGE_CENTRE = 28f; // v0.18.8: was 18
	public static final float NOVA_DAMAGE_EDGE = 22f; // v0.18.8: was 9
	public static final float NOVA_COST = 25f; // v0.18.8: was 45
	public static final int NOVA_COOLDOWN = 500;
	/** v0.18.8 (new): hold Z -- a point that drags enemies in for 3 s, then collapses on them. */
	public static final int WELL_TICKS = 60;
	public static final double WELL_RANGE = 32.0;
	public static final double WELL_RADIUS = 9.0;
	/** Blocks a tick the pull drags a creature toward the point (scaled down when it is close). */
	public static final double WELL_PULL = 0.35;
	public static final float WELL_DAMAGE = 30f;
	public static final float WELL_COST = 25f;
	public static final int WELL_COOLDOWN = 400;
	public static final int METEOR_TICKS = 100;
	public static final int METEOR_INTERVAL = 4;
	public static final float METEOR_DAMAGE = 22f; // v0.18.8: was 20f
	public static final double METEOR_RADIUS = 2.5;
	public static final double METEOR_SPREAD = 6.0;
	public static final double METEOR_RANGE = 48.0;
	public static final float METEOR_COST = 35f; // v0.18.8: was 50
	public static final int METEOR_COOLDOWN = 800;
	/** v0.18.8 (new): the storm ends with one giant meteor -- the kit's biggest hit, never over 60. */
	public static final float GIANT_METEOR_DAMAGE = 60f;
	public static final double GIANT_METEOR_RADIUS = 5.0;

	// ---------------------------------------------------------------- bosses
	public static final float BOSS_HEALTH_THRESHOLD = 300f;
	/** A single hit never takes more than this fraction of a boss's max health. */
	public static final float BOSS_MAX_FRACTION_PER_HIT = 0.08f;

	/** Regeneration is topped up to {@link #REGEN_TICKS} once it runs below this: 50 ticks apart, so Regeneration I heals on its normal beat. */
	public static final int REGEN_REFRESH = 60;
	public static final int REGEN_TICKS = REGEN_REFRESH + 50;
	/** v0.18.11 (user: "lower his regen to regen 1 all the time"): Regeneration I (amplifier 0; was II since v0.17.1). */
	public static final int REGEN_AMPLIFIER = 0;
	/** v0.18.11 (user: "lower his damage shrug to 80%"): the same cut as the other S-tier powers (was 90% since v0.17.1). */
	public static final float DAMAGE_TAKEN = com.projecthero.mod.combat.HeroToughness.DAMAGE_TAKEN_FACTOR;
	/** v0.18.8: +14 melee (was +10). */
	public static final double MELEE_BONUS = 14.0;
}
