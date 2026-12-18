package com.projecthero.mod.arthur;

/**
 * v0.18.2 Arthur Pendragon (the Prototype Saber): every number of the power in one place ({@code docs/ARTHUR_PENDRAGON_DESIGN.md}).
 * Ticks unless said otherwise; mana is the 0..100 bar.
 */
public final class ArthurConfig {
	private ArthurConfig() {
	}

	public static final int S = 20;

	// ---------------------------------------------------------------- passives
	/** 20 + 20 = 40 health. */
	public static final double HEALTH_BONUS = 20.0;
	/** Off every hit out of the form. */
	public static final float DAMAGE_RESIST = 0.15f;
	/** v0.18.7 (user: "80% damage shrug"): off every hit in the form, instead of {@link #DAMAGE_RESIST} (a 20 hit lands as 4). */
	public static final float FORM_DAMAGE_RESIST = 0.80f;
	/** v0.18.7: the form's natural armour, a full diamond set (3 + 8 + 6 + 3) and its toughness (2 x 4). The uniform adds nothing. */
	public static final double FORM_ARMOUR = 20.0;
	public static final double FORM_TOUGHNESS = 8.0;
	/** Magic Resistance: off magic / indirect magic / dragon breath / sonic boom / lightning. */
	public static final float MAGIC_RESIST = 0.50f;
	/** Riding: his hits from the saddle. */
	public static final float RIDING_BONUS = 1.25f;
	/** Gigantic Beast Hunt: against bosses and big creatures. */
	public static final float GIANT_BONUS = 1.35f;
	public static final float GIANT_HEALTH = 100f;
	public static final float GIANT_HEIGHT = 2.5f;
	/** Instinct: one free projectile sidestep this often. */
	public static final int INSTINCT_DODGE_COOLDOWN = 12 * S;
	/** Instinct: a projectile this close and closing sounds the warning. */
	public static final double INSTINCT_WARN_RANGE = 14.0;

	// ---------------------------------------------------------------- mana (Meter)
	public static final float MANA_MAX = 100f;
	public static final float MANA_REGEN = 4f;
	/** While any seal is open. */
	public static final float MANA_REGEN_SEALED_OPEN = 6f;
	public static final int SYNC_INTERVAL = 5;
	/** v0.18.5: the H transform -- the knight's armour forms from the feet up in a swirl of wind (and dissolves head-down), ticks. */
	public static final int FORM_TICKS = 30;

	// ---------------------------------------------------------------- the 13 Seals
	public static final int SEALS = 13;
	/** Excalibur needs this many open. */
	public static final int EXCALIBUR_SEALS = 7;
	/** Resolve per seal after the first. */
	public static final float SEAL_RESOLVE = 40f;
	public static final float RESOLVE_PER_SECOND = 1f;
	public static final float RESOLVE_PER_DAMAGE_DEALT = 0.5f; // 1 filled the seals in one lance at a group (film run 2026-12-05)
	public static final float RESOLVE_BOSS_MULT = 2f;
	public static final float RESOLVE_PER_DAMAGE_TAKEN = 1.5f;
	/** A big fight lingers this long after the last check that found one. */
	public static final int FIGHT_LINGER = 30 * S;
	/** Big-fight checks this often. */
	public static final int FIGHT_CHECK_INTERVAL = 10;
	/** A boss this close starts a big fight. */
	public static final double BOSS_RANGE = 48.0;
	/** Boss: c:bosses, or at least this much max health. */
	public static final float BOSS_HEALTH = 150f;
	/** After the fight the seals close one per this many ticks. */
	public static final int SEAL_CLOSE_INTERVAL = S;

	// ---------------------------------------------------------------- left click: the Knight's Combo (v0.18.5; was R)
	public static final float SLASH_DAMAGE_1 = 9f;
	public static final float SLASH_DAMAGE_2 = 9f;
	public static final float SLASH_DAMAGE_3 = 11f;
	/** The 4th hit: the lunging thrust (a narrower arc, longer reach, a knock-back). */
	public static final float SLASH_DAMAGE_4 = 15f;
	public static final double SLASH_THRUST_ARC_DEG = 40.0;
	public static final double SLASH_THRUST_REACH = 1.5;
	/** Sprinting into the first hit lunges him forward (horizontal speed) with this much more reach. */
	public static final double SLASH_LUNGE_SPEED = 1.15;
	public static final double SLASH_LUNGE_REACH = 2.0;
	public static final double SLASH_REACH = 4.0;
	public static final double SLASH_ARC_DEG = 100.0;
	/** The next press within this window continues the combo. */
	public static final int SLASH_COMBO_WINDOW = 24;
	public static final int SLASH_COOLDOWN = 8;
	public static final int SLASH_FINISHER_COOLDOWN = 20;

	// ---------------------------------------------------------------- Invisible Air (V)
	public static final float AIR_DAMAGE = 2f;
	public static final double AIR_REACH = 1.0;
	public static final int AIR_TOGGLE_COOLDOWN = 10;
	/** After Strike Air releases the wind it can't be raised again for this long. */
	public static final int AIR_RELEASED_TICKS = 10 * S;

	// ---------------------------------------------------------------- Shift+R: Strike Air
	public static final float STRIKE_AIR_COST = 20f;
	public static final float STRIKE_AIR_DAMAGE = 14f;
	public static final float GUST_DAMAGE = 8f;
	public static final double STRIKE_AIR_RANGE = 10.0;
	public static final double STRIKE_AIR_CONE_DEG = 40.0;
	public static final double STRIKE_AIR_PUSH = 2.2;
	public static final double GUST_PUSH = 1.0;
	public static final int STRIKE_AIR_COOLDOWN = 8 * S;

	// ---------------------------------------------------------------- right click: Knight's Guard / Instinct Parry (v0.18.5; was G)
	/** The parry costs this much when it lands (a window only opens with the mana for it). */
	public static final float COUNTER_COST = 10f;
	/** Raising the guard opens a parry window this long (twice as long from 10 open seals). */
	public static final int COUNTER_WINDOW = 5;
	public static final float COUNTER_DAMAGE = 16f;
	public static final int COUNTER_STAGGER = S;
	/** After a parry lands. */
	public static final int COUNTER_COOLDOWN = 4 * S;
	/** After a window passes with no hit, before raising the guard opens another (no parry spam). */
	public static final int PARRY_RETRY = S;
	/** Held guard: this much off hits from the front (a 120-degree arc). */
	public static final float GUARD_REDUCTION = 0.60f;
	public static final double GUARD_ARC_DEG = 120.0;
	/** The guard breaks after taking this much (raw) in hits; it drains 4 a second while nothing hits it. */
	public static final float GUARD_BREAK = 30f;
	public static final float GUARD_RECOVER = 4f;
	public static final int GUARD_BROKEN_TICKS = 3 * S;

	// ---------------------------------------------------------------- Shift+R: Wind Blade (v0.18.5)
	public static final float WIND_BLADE_COST = 12f;
	public static final float WIND_BLADE_DAMAGE = 10f;
	public static final double WIND_BLADE_RANGE = 18.0;
	/** Blocks a tick. */
	public static final double WIND_BLADE_SPEED = 1.5;
	public static final double WIND_BLADE_RADIUS = 1.2;
	public static final int WIND_BLADE_CHARGES = 2;
	/** 3 charges from 5 open seals (Gale). */
	public static final int WIND_BLADE_CHARGES_GALE = 3;
	/** One charge comes back every this many ticks. */
	public static final int WIND_BLADE_RECHARGE = 5 * S;
	/** Between two throws. */
	public static final int WIND_BLADE_COOLDOWN = 8;

	// ---------------------------------------------------------------- Shift+G: Giant-Slayer (v0.18.5)
	public static final float GIANT_SLAYER_COST = 30f;
	public static final int GIANT_SLAYER_WINDUP = 16;
	public static final float GIANT_SLAYER_DAMAGE = 24f;
	/** Times this against bosses and big creatures, before Gigantic Beast Hunt's 1.35 (so about 48). */
	public static final float GIANT_SLAYER_GIANT_MULT = 1.5f;
	public static final double GIANT_SLAYER_LENGTH = 3.5;
	public static final double GIANT_SLAYER_WIDTH = 1.3;
	/** From 10 open seals (Holy Swordsman) a wave of light runs on this far for half the damage. */
	public static final double GIANT_SLAYER_WAVE = 10.0;
	public static final int GIANT_SLAYER_COOLDOWN = 18 * S;

	// ---------------------------------------------------------------- v0.18.7: Caliburn -> Excalibur -> Avalon (the Fate unlock order)
	/** Caliburn shatters when this many Seals are open (the Gale milestone). */
	public static final int CALIBURN_BREAK_SEALS = 5;
	/** Caliburn's attack bonus over the gold tier: 1 + 0 + 8 = 9 attack damage (Excalibur 12). */
	public static final int CALIBURN_DAMAGE_BONUS = 8;
	/** Moves Caliburn can't do (the Excalibur beam needs 7 Seals anyway): the Red Dragon and Giant-Slayer. */
	public static final java.util.Set<String> CALIBURN_LOCKED = java.util.Set.of("excalibur", "red_dragon", "giant_slayer");
	/** Caliburn's sword moves deal this much of Excalibur's damage. */
	public static final float CALIBURN_MULT = 0.75f;
	/** The fragments need at least this many connected open water-source surface blocks (5x5): a lake or the sea. */
	public static final int LAKE_MIN_SURFACE = 25;
	/** How far (blocks) from him thrown fragments are watched. */
	public static final double FRAGMENT_RANGE = 48.0;
	/** The Lady of the Lake's scene: the hand rises (0-40), holds Excalibur up, the sword flies to him at {@link #LADY_GIVE_AT}, it sinks. */
	public static final int LADY_SCENE_TICKS = 110;
	public static final int LADY_GIVE_AT = 62;
	/** Avalon heals this much every {@link #AVALON_HEAL_INTERVAL} ticks while hurt. */
	public static final float AVALON_HEAL = 1f;
	public static final int AVALON_HEAL_INTERVAL = 2 * S;
	/** Avalon turns a killing blow aside once per 10 minutes: he is left on this much health and untouchable for 4 s. */
	public static final int AVALON_COOLDOWN = 10 * 60 * S;
	public static final int AVALON_UNTOUCHABLE = 4 * S;
	public static final float AVALON_SAVE_HEALTH = 10f;

	// ---------------------------------------------------------------- the 13 Seals' milestones (v0.18.5)
	/** Blade of Light: the Knight's Combo +15% and a gold trail. */
	public static final int SEALS_LIGHT = 3;
	public static final float LIGHT_MULT = 1.15f;
	/** Gale: Wind Blade's 3rd charge, Strike Air reaches 13 blocks. */
	public static final int SEALS_GALE = 5;
	public static final double STRIKE_AIR_RANGE_GALE = 13.0;
	/** Holy Swordsman: Giant-Slayer's wave of light, the parry window doubles. */
	public static final int SEALS_HOLY = 10;
	/** Full Release (all 13): every move +20%, mana twice as fast, the armour glows gold. */
	public static final float FULL_RELEASE_MULT = 1.20f;

	// ---------------------------------------------------------------- Shift+G: Mana Burst Smash
	public static final float SMASH_COST = 25f;
	public static final float SMASH_DAMAGE = 14f;
	public static final double SMASH_RADIUS = 4.0;
	public static final double SMASH_LEAP = 0.95;
	public static final double SMASH_DROP = -2.2;
	/** Gives up waiting for the landing after this long. */
	public static final int SMASH_MAX_TICKS = 4 * S;
	public static final int SMASH_COOLDOWN = 10 * S;

	// ---------------------------------------------------------------- X: Mana Burst Thrust
	public static final float THRUST_COST = 15f;
	public static final float THRUST_DAMAGE = 8f;
	public static final double THRUST_DISTANCE = 8.0;
	public static final int THRUST_TICKS = 6;
	public static final int THRUST_COOLDOWN = 3 * S;

	// ---------------------------------------------------------------- Shift+X: Dazzling Journey
	public static final float JOURNEY_COST = 20f;
	public static final double JOURNEY_FORWARD = 1.6;
	public static final double JOURNEY_UP = 1.1;
	public static final int JOURNEY_GLIDE = 3 * S;
	public static final int JOURNEY_CRASH_WINDOW = 4 * S;
	public static final float JOURNEY_DAMAGE = 10f;
	public static final double JOURNEY_RADIUS = 3.0;
	public static final int JOURNEY_COOLDOWN = 8 * S;

	// ---------------------------------------------------------------- Z: Rhongomyniad
	public static final float LANCE_COST = 35f;
	public static final int LANCE_CHARGE = 15;
	public static final int LANCE_HOLD = 2 * S;
	public static final double LANCE_RANGE = 40.0;
	public static final double LANCE_RANGE_SEALED = 24.0;
	public static final double LANCE_WIDTH = 1.2;
	public static final float LANCE_DAMAGE = 5f;
	public static final float LANCE_DAMAGE_PER_SEAL = 0.8f;
	public static final int LANCE_HIT_INTERVAL = 5;
	public static final float PILLAR_DAMAGE = 10f;
	public static final float PILLAR_DAMAGE_PER_SEAL = 1f;
	public static final double PILLAR_RADIUS = 3.0;
	public static final int LANCE_COOLDOWN = 25 * S;

	// ---------------------------------------------------------------- Shift+Z: Excalibur
	public static final float EXCALIBUR_COST = 60f;
	public static final int EXCALIBUR_CHARGE = 30;
	public static final int EXCALIBUR_HOLD = 3 * S;
	public static final double EXCALIBUR_RANGE = 64.0;
	public static final double EXCALIBUR_RANGE_FULL = 96.0;
	public static final double EXCALIBUR_WIDTH = 2.5;
	public static final double EXCALIBUR_WIDTH_FULL = 4.0;
	public static final float EXCALIBUR_DAMAGE = 6f;
	public static final float EXCALIBUR_DAMAGE_PER_SEAL = 1.5f;
	public static final float EXCALIBUR_FULL_MULT = 1.25f;
	public static final int EXCALIBUR_HIT_INTERVAL = 5;
	public static final int EXCALIBUR_COOLDOWN = 60 * S;

	// ---------------------------------------------------------------- C: Sign of the Red Dragon
	public static final float DRAGON_COST = 50f;
	public static final int DRAGON_CHARGE = S;
	public static final float DRAGON_DAMAGE = 30f;
	public static final float DRAGON_DAMAGE_PER_SEAL = 3f;
	public static final double DRAGON_REACH = 6.0;
	public static final double DRAGON_WAVE = 8.0;
	public static final int DRAGON_COOLDOWN = 45 * S;

	// ---------------------------------------------------------------- Shift+C: Mana Burst
	public static final float BURST_COST = 30f;
	public static final float BURST_DAMAGE = 10f;
	public static final double BURST_RADIUS = 5.0;
	public static final double BURST_PUSH = 1.4;
	public static final int BURST_TICKS = 8 * S;
	public static final float BURST_MULT = 1.30f;
	public static final int BURST_COOLDOWN = 20 * S;

	// ---------------------------------------------------------------- Shift+V: Charisma (Rally)
	public static final float RALLY_COST = 25f;
	public static final double RALLY_RADIUS = 16.0;
	public static final int RALLY_TICKS = 15 * S;
	public static final int RALLY_COOLDOWN = 40 * S;
}
