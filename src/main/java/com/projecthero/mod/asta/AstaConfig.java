package com.projecthero.mod.asta;

/**
 * Asta's numbers (see {@code docs/ASTA_DESIGN.md}). v0.18.8 revamp (user: "make the base forms weak and the transformations strong
 * similar to saiyan"): Base fights like a Super Soldier, each Black Form is a step up and Devil Union is the A tier. Every form is earned
 * through its own requirement ({@link AstaUnlocks}); the training counter is gone. Damage per move per form: {@link AstaDamageTable}.
 */
public final class AstaConfig {
	private AstaConfig() {
	}

	// ---------------------------------------------------------------- body
	/** Extra max health (like the other tough fighters). */
	public static final double HEALTH_BONUS = 20.0;
	public static final double SPEED_BONUS = 0.15;
	/** evolved Black Form (two wings) moves faster still. */
	public static final double FULL_SPEED_BONUS = 0.15;

	// ---------------------------------------------------------------- toughness (the share of a hit that lands), v0.18.8
	/** Base: like a Super Soldier, 30% less. */
	public static final float BASE_TAKEN = 0.7f;
	/** Black Form (one wing): 45% less. */
	public static final float BLACK_TAKEN = 0.55f;
	/** Black Form evolved (two wings): 55% less. */
	public static final float EVOLVED_TAKEN = 0.45f;
	/** Devil Union, the A tier: 60% less (was 70% in v0.18.7). */
	public static final float UNION_TAKEN = 0.4f;
	/** A magic hit in a Black form lands at this share instead (one combined factor): 0.2 with one wing. */
	public static final float BLACK_MAGIC_TAKEN = 0.2f;
	/** ... 0.15 in the evolved two-wing form. */
	public static final float EVOLVED_MAGIC_TAKEN = 0.15f;
	/** ... and Devil Union keeps the evolved form's 0.15 (my pick: the Devil's own anti-magic never gets weaker). */
	public static final float UNION_MAGIC_TAKEN = 0.15f;

	// ---------------------------------------------------------------- stamina
	public static final float STAMINA_MAX = 100f;
	/** A second, in Base. */
	public static final float STAMINA_REGEN = 9f;
	public static final float PARTIAL_DRAIN = 1.5f;
	public static final float FULL_DRAIN = 3.0f;
	/** v0.18.8: Devil Union lasts as long as his stamina: 4 a second on top of the moves and flight (about 25 s from a full bar). */
	public static final float UNION_DRAIN = 4.0f;
	/** Anti-magic flight a second. */
	public static final float FLIGHT_DRAIN = 1.0f;
	/** A Black form or Devil Union can't be entered with less than this. */
	public static final float FORM_MIN_STAMINA = 20f;

	// ---------------------------------------------------------------- unlocks (v0.18.8, Saiyan-style; AstaUnlocks)
	/** Demon-Dweller: magic attacks cancelled with Demon-Slayer drawn (a spell parried or sliced, a magic shield broken). */
	public static final int DWELLER_CANCELS = 25;
	/** Black Form: kills as Asta, then under this share of his health in a boss fight. */
	public static final int BLACK_KILLS = 100;
	public static final float BLACK_HEALTH = 0.25f;
	/** How long after trading blows with a boss he still counts as in a boss fight. */
	public static final int BOSS_FIGHT_TICKS = 15 * 20;
	/** Black Form evolved: time in the Black Form, then anti-magic hits (magic mobs, spells, shields). */
	public static final int EVOLVED_BLACK_TICKS = 20 * 60 * 20;
	public static final int EVOLVED_ANTI_MAGIC = 300;
	/** Demon-Slayer Katana: parries, any form (one a parry window). */
	public static final int KATANA_PARRIES = 200;
	/** Devil Union: time in the evolved Black Form, then the Inner Devil fight. */
	public static final int UNION_EVOLVED_TICKS = 30 * 60 * 20;
	/** At most one anti-magic hit counted every this many ticks (multi-hit moves don't farm it). */
	public static final int ANTI_MAGIC_GAP = 5;
	/** v0.18.7 training thresholds, only read to migrate an old save (AstaState). */
	public static final int OLD_PARTIAL = 150, OLD_KATANA = 300, OLD_FULL = 450, OLD_DEVIL = 700;

	// ---------------------------------------------------------------- Devil Union
	/** v0.18.8: after Devil Union ends (stamina out, or he leaves it). Was 3 minutes after a fixed 30 s. */
	public static final int UNION_COOLDOWN = 90 * 20;
	/** v0.18.10 the transformation orb: 2 s inside the black sphere, then the burst pushes anyone within 4 blocks back a little (no harm). */
	public static final int ORB_TICKS = 40;
	public static final float ORB_PUSH = 0.5f;
	public static final double ORB_PUSH_RADIUS = 4.0;
	/** After losing the Inner Devil fight. */
	public static final int HEART_RETRY = 5 * 60 * 20;

	// ---------------------------------------------------------------- damage
	public static final float CAP = 60f;
	/** Demon-Dweller's stored magic. */
	public static final float STORED_MAX = 60f;
	/** The share of a magic hit Demon-Dweller soaks up into {@code stored}. */
	public static final float DWELLER_SOAK = 0.5f;

	// ---------------------------------------------------------------- stamina costs
	public static final float COST_COMBO = 3f, COST_THRUST = 10f, COST_SLASH = 12f, COST_RETURN = 8f, COST_TOSS = 14f, COST_LEAP = 8f,
			COST_DODGE = 8f, COST_PARRY = 6f, COST_SMASH = 18f, COST_CLEANSE = 12f, COST_CLEAVE = 30f, COST_RUSH = 35f, COST_BLINK = 25f;

	// ---------------------------------------------------------------- cooldowns (ticks; the sword scales them, except the parry)
	/** v0.18.8 (user): the parry has a 5 s cooldown (was 25 ticks), the same with every sword. The dodge keeps its own 30. */
	public static final int CD_COMBO = 6, CD_THRUST = 40, CD_SLASH = 30, CD_RETURN = 60, CD_TOSS = 70, CD_LEAP = 30, CD_DODGE = 30,
			CD_PARRY = 100, CD_SMASH = 80, CD_SWITCH = 10, CD_CLEANSE = 200, CD_CLEAVE = 200, CD_RUSH = 300, CD_BLINK = 240;
	public static final int PARRY_WINDOW = 10;
	/** Hold G / hold Z: how long (ticks) a hold takes to count. */
	public static final int HOLD_TICKS = 6;
}
