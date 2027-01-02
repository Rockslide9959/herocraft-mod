package com.projecthero.mod.sentry;

/**
 * v0.17.5 Sentry &amp; the Void: every number (listed again in {@code docs/SENTRY_VOID_REFERENCE.md}). Damage is pitched at
 * Kryptonian / Thor parity (Kryptonian punch 32, Solar Flare 120): A Million Suns and Erase are the two big hitters. Ticks unless
 * named otherwise; meters are 0..100.
 */
public final class SentryConfig {
	private SentryConfig() {
	}

	// ---------------------------------------------------------------- meters
	public static final float SUN_MAX = 100f;
	public static final float VOID_MAX = 100f;
	/** Sun gained a second: direct sunlight, daytime shade, night under the sky, the dark (none). */
	public static final float SUN_DIRECT_PER_SECOND = 6.0f;
	public static final float SUN_SHADE_PER_SECOND = 2.0f;
	public static final float SUN_NIGHT_PER_SECOND = 0.5f;
	public static final float SUN_DARK_PER_SECOND = 0.0f;

	/**
	 * Round 3 (2026-11-18, user: "only make the players void bar increase when they use their powers, being out at night shouldnt do that
	 * ... sleeping lowers void bar a lot and doing tasks like fishing and stuff should also make it drain faster, void bar should drain
	 * slowly by default"): the Void rises only from the powers (each move's own gain, and being merged with the Void). Night, the dark,
	 * heavy hits and kills feed nothing any more. Out of the merged form it drains slowly on its own, a little faster in direct sunlight.
	 */
	public static final float VOID_DRAIN_PER_SECOND = -0.05f;
	/** On top of the drain in direct sunlight (so -0.3 a second in all). */
	public static final float VOID_DAYLIGHT_PER_SECOND = -0.25f;
	/** In bed: this a second while asleep... */
	public static final float VOID_SLEEP_PER_SECOND = -1.0f;
	/** ...and a night slept through (woken by the morning) takes this much more at once. */
	public static final float VOID_NIGHT_SLEPT = -40f;
	/** Calm everyday tasks: a bobber out in the water drains this much more a second... */
	public static final float VOID_FISHING_PER_SECOND = -0.15f;
	/** ...and each finished task takes a chunk: a fish (or anything) reeled in, a ripe crop harvested, a trade, animals bred, a disc played. */
	public static final float VOID_TASK_FISH = -2.0f;
	public static final float VOID_TASK_HARVEST = -0.4f;
	public static final float VOID_TASK_TRADE = -1.5f;
	public static final float VOID_TASK_BREED = -1.5f;
	public static final float VOID_TASK_MUSIC = -1.0f;
	/** Merged with the Void (Void Form) it climbs this a second on its own (was 1.0). */
	public static final float VOID_FORM_PER_SECOND = 0.5f;
	/** Every Void gain (passive and per event) is multiplied by this while merged with the Void... */
	public static final float MERGED_VOID_GAIN = 1.5f;
	/** ...and by this while the Sentry Suit (top + trousers) is worn; the suit also multiplies the Sun gained a second by {@link #SUIT_SUN_GAIN}. */
	public static final float SUIT_VOID_GAIN = 0.6f;
	public static final float SUIT_SUN_GAIN = com.projecthero.mod.combat.HeroNaturalArmour.SUIT_REGEN_MULTIPLIER; // v0.18.7 S tier: +30% (was x1.5)
	// (round 3: heavy hits taken and kills no longer feed the Void -- only the powers do)
	/** The thresholds. */
	public static final float VOID_WHISPERS = 50f;
	public static final float VOID_MISFIRE = 75f;
	public static final float VOID_DIMMING = 90f;
	/** Above {@link #VOID_MISFIRE}: the chance a Sentry key misfires into a Void move. */
	public static final float MISFIRE_CHANCE = 0.12f;
	/** How often the meters are re-sent while they tick in place. */
	public static final int SYNC_INTERVAL = 10;

	// ---------------------------------------------------------------- the body
	/** v0.17.5 rework (user: "Make his max hp 40"): +20 on the base 20 = 40, merged with the Void too (its buffs are damage and cooldowns). */
	public static final double SENTRY_HEALTH_BONUS = 20.0;
	public static final double VOID_HEALTH_BONUS = 20.0;
	/** Damage taken is cut by this (Kryptonian: 80%). */
	public static final float SENTRY_RESIST = com.projecthero.mod.combat.HeroToughness.DAMAGE_RESIST; // v0.18.7: 80%, as Thor (was 70%)
	public static final float VOID_RESIST = com.projecthero.mod.combat.HeroToughness.DAMAGE_RESIST; // v0.18.7: 80% (was 75%)
	public static final double SENTRY_MELEE_BONUS = 12.0;
	public static final double VOID_MELEE_BONUS = 16.0;
	public static final double SPEED_BONUS = 0.30;
	/** Sun-fed healing: 1 HP every this many ticks while Sun &gt; 0 (costs {@link #REGEN_SUN} each). */
	public static final int REGEN_INTERVAL = 40;
	public static final float REGEN_SUN = 0.5f;

	// ---------------------------------------------------------------- Sentry kit (moveset 2, 2026-11-18)
	/**
	 * R Golden Fury: a five-hit flying combo (v0.18.11: right, left, knee, uppercut, the Haymaker). A target out past arm's reach (up to {@link #FURY_LUNGE_RANGE}) is closed on with a
	 * golden lunge; the last hit is the Haymaker that launches it far (a launched creature that slams into a wall takes
	 * {@link #FURY_IMPACT_DAMAGE} more: "through the mountain").
	 */
	public static final float FURY_DAMAGE = 27f;
	/** The knee and the uppercut. */
	public static final float FURY_HEAVY_DAMAGE = 30f;
	public static final float FURY_HAYMAKER_DAMAGE = 42f;
	public static final double FURY_UPPERCUT_LIFT = 0.42;
	/** How far each of the first four blows drives the target back (it stays within reach of the next), and from how far a lunge booms. */
	public static final double FURY_STAGGER = 0.22;
	public static final double FURY_BOOM_RANGE = 6.0;
	public static final double FURY_REACH = 4.5;
	public static final double FURY_LUNGE_RANGE = 9.0;
	public static final double FURY_LAUNCH_SPEED = 3.0;
	public static final double FURY_LAUNCH_LIFT = 0.75;
	public static final int FURY_LAUNCH_TICKS = 30;
	public static final float FURY_IMPACT_DAMAGE = 15f;
	public static final int FURY_COOLDOWN = 8;
	public static final int FURY_COMBO_WINDOW = 30;
	public static final float FURY_COST = 2f;

	/**
	 * Hold G Solar Gaze (round 3, user: "Make Solar Gaze his G move, remove the time limit on it, dont make it auto track, nerf its damage to
	 * make it as powerful as supermans heat vision"): the Kryptonian's Heat Vision numbers -- 4 every 5 ticks (16 a second), 32 blocks,
	 * 5 s of fire, blocks set alight once a second (griefing rule) -- held as long as he likes (it ends when the Sun runs out), exactly
	 * along his look (an exact ray, no snapping onto creatures near it). The colour still heats to orange after {@link #GAZE_HOT_TICKS}
	 * (looks only).
	 */
	public static final float GAZE_DAMAGE = 5f;
	public static final int GAZE_DAMAGE_INTERVAL = 5;
	public static final int GAZE_FIRE_SECONDS = 5;
	public static final int GAZE_HOT_TICKS = 40;
	public static final double GAZE_RANGE = 32.0;
	public static final float GAZE_COST_PER_SECOND = 5f;
	public static final int GAZE_COOLDOWN = 60;
	public static final float GAZE_CLASH_POWER = 1.5f;
	public static final float GAZE_VOID_PER_SECOND = 0.17f;

	/**
	 * Hold Shift+G, Light and Shadow (v0.18.11, instead of Disassemble; user: "either nerf or replace"): a double of light and one of
	 * shadow leap off him, stand either side of the marked spot from {@link #TWIN_OUT_TICKS}, dive at {@link #TWIN_DIVE_TICKS} and meet at
	 * {@link #TWIN_HIT_TICKS}. The spot never moves, so whoever walks out of the ring is safe. Each does half the damage; a player never
	 * loses more than {@link #TWIN_PLAYER_SHARE} of their full health to it.
	 */
	public static final double TWIN_RANGE = 20.0;
	public static final double TWIN_RADIUS = 3.5;
	public static final int TWIN_OUT_TICKS = 11;
	public static final int TWIN_DIVE_TICKS = 20;
	public static final int TWIN_HIT_TICKS = 24;
	public static final float TWIN_DAMAGE = 24f;
	public static final float TWIN_PLAYER_SHARE = 0.5f;
	public static final float TWIN_COST = 14f;
	public static final float TWIN_VOID = 1.0f;
	public static final int TWIN_COOLDOWN = 140;

	/** Shift+G Skyward Hurl: grab the creature in reach and throw it straight up into the sky (the fall does the rest). */
	public static final double HURL_REACH = 6.0;
	public static final float HURL_DAMAGE = 20f;
	public static final double HURL_SPEED = 3.2;
	/** A boss (not liftable) is slammed instead: this much, and Slowness III for {@link #HURL_BOSS_SLOW_TICKS}. */
	public static final float HURL_BOSS_DAMAGE = 38f;
	public static final int HURL_BOSS_SLOW_TICKS = 60;
	public static final float HURL_COST = 14f;
	public static final int HURL_COOLDOWN = 200;

	/** Z Sunfall: from the ground he leaps up first; then a fist-first dive and a sonic-boom slam (inner hit, then the outer ring). */
	public static final double SUNFALL_LEAP = 1.5;
	public static final int SUNFALL_LEAP_TICKS = 14;
	public static final double SUNFALL_SPEED = 2.8;
	public static final int SUNFALL_MAX_TICKS = 60;
	public static final float SUNFALL_DAMAGE = 42f;
	public static final double SUNFALL_RADIUS = 6.0;
	public static final float SUNFALL_RING_DAMAGE = 15f;
	public static final double SUNFALL_RING_RADIUS = 11.0;
	public static final float SUNFALL_COST = 12f;
	public static final int SUNFALL_COOLDOWN = 140;

	/** Shift+Z A Million Suns: a 4 s wind-up rising into the air (damage taken halved meanwhile), then the explosion of light. */
	public static final int SUNS_CHARGE_TICKS = 80;
	public static final float SUNS_CHARGE_RESIST = 0.5f;
	public static final float SUNS_DAMAGE = 200f;
	public static final float SUNS_EDGE_DAMAGE = 90f;
	public static final double SUNS_RADIUS = 14.0;
	public static final float SUNS_COST = 60f;
	public static final float SUNS_VOID = 8f;
	public static final int SUNS_COOLDOWN = 1200;

	/** C Golden Guardian: heals and shields allies; the undead in the light burn. */
	public static final double GUARDIAN_RADIUS = 10.0;
	public static final float GUARDIAN_HEAL = 8f;
	public static final int GUARDIAN_REGEN_TICKS = 120;
	public static final int GUARDIAN_ABSORB_TICKS = 200;
	public static final float GUARDIAN_UNDEAD_DAMAGE = 15f;
	public static final float GUARDIAN_COST = 20f;
	public static final float GUARDIAN_VOID = -8f;
	public static final float GUARDIAN_VOID_PER_ALLY = -1f;
	public static final int GUARDIAN_COOLDOWN = 240;

	/**
	 * Shift+R Solar Flare (round 3, new; user: "Make shift+R an aoe ability"): a burst of sunlight all round him -- {@link #FLARE_DAMAGE} at
	 * the centre falling to {@link #FLARE_EDGE_DAMAGE} at {@link #FLARE_RADIUS}, thrown back and dazzled (Blindness for mobs, a short
	 * Glowing), the undead burn x{@link #FLARE_UNDEAD} and catch fire.
	 */
	public static final double FLARE_RADIUS = 8.0;
	public static final float FLARE_DAMAGE = 30f;
	public static final float FLARE_EDGE_DAMAGE = 15f;
	public static final float FLARE_UNDEAD = 1.5f;
	public static final int FLARE_BLIND_TICKS = 60;
	public static final double FLARE_KNOCKBACK = 1.6;
	public static final float FLARE_COST = 18f;
	public static final float FLARE_VOID = 0.6f;
	public static final int FLARE_COOLDOWN = 200;

	/**
	 * Shift+V Golden Sense (round 3, new utility replacing Calm): his senses flare -- every creature within {@link #SENSE_RADIUS} glows
	 * (seen through walls) for {@link #SENSE_TICKS}, and he gets Night Vision for {@link #SENSE_NIGHT_VISION_TICKS}.
	 */
	public static final double SENSE_RADIUS = 40.0;
	public static final int SENSE_TICKS = 200;
	public static final int SENSE_NIGHT_VISION_TICKS = 1200;
	public static final float SENSE_COST = 10f;
	public static final int SENSE_COOLDOWN = 600;

	/** V Molecular Shield (round 3: V; was Shift+C): a golden aura; projectiles turn to light (feeding Sun), hits taken are cut further, melee is deflected. */
	public static final double MSHIELD_RADIUS = 3.5;
	public static final int MSHIELD_TICKS = 160;
	public static final float MSHIELD_SUN_PER_PROJECTILE = 2f;
	public static final float MSHIELD_RESIST = 0.4f;
	public static final float MSHIELD_DEFLECT_DAMAGE = 7.5f;
	public static final float MSHIELD_COST = 15f;
	public static final int MSHIELD_COOLDOWN = 400;

	/** A take-off this soon after a landing is ignored (vanilla double-tap can drop flight the same tick). */
	public static final int FLIGHT_TOGGLE_DEBOUNCE = 6;
	public static final double DASH_BLOCKS = 18.0;
	public static final float DASH_DAMAGE = 17f;
	public static final float DASH_COST = 5f;
	public static final int DASH_COOLDOWN = 80;
	/**
	 * Round 3 (user: "if sonic boom is used while flying it does something different, makes player fly 50% faster for 30 seconds"): X while
	 * flying is the Flight Boost -- flight speed x{@link #BOOST_SPEED} for {@link #BOOST_TICKS}, a sonic boom as it starts and a golden
	 * contrail behind him; its cooldown runs from the start (so 15 s after it ends).
	 */

	/** Round 3: the superhero landing (fast flight touchdown, the shared {@code HeroLanding}): an impact around him, by its strength 0..1. */
	public static final float LANDING_DAMAGE = 10f;
	public static final float LANDING_DAMAGE_PER_STRENGTH = 17f;
	public static final double LANDING_RADIUS = 3.0;
	public static final double LANDING_RADIUS_PER_STRENGTH = 2.5;
	public static final int FLIGHT_LIFTOFF_GRACE = 10;

	/** H Let It Out (round 3: H; was Shift+V): locked this long after the Void is thrown out of a takeover. (v0.17.5 rework: no Void gate any more, the trial replaces it.) */
	public static final int LET_OUT_LOCK_TICKS = 6000;
	/** The trial ("Hold the Light" minigame): it lasts this long on the client... */
	public static final int TRIAL_TICKS = 160;
	/** ...a win counts only this far in on the server clock (nobody honest fills the bar faster)... */
	public static final int TRIAL_MIN_WIN_TICKS = 50;
	/** ...and with no report this long after it should have ended, it counts as lost. */
	public static final int TRIAL_GRACE_TICKS = 100;
	/** A lost trial: the Void jumps by this (flat: not scaled by the suit or merging). */
	public static final float TRIAL_LOSE_VOID = 15f;
	/** Merged with the Void: every hit does this much more, and the Void moves recharge this much faster (cooldown x). */
	public static final float MERGED_DAMAGE = 1.5f; // round 3 (user: "50% more damage"; was 1.25)
	public static final float MERGED_COOLDOWN = 0.75f;
	/** The suit fades between the Sentry and the Void suit over this many ticks. */
	public static final int FORM_FADE_TICKS = 50;

	// ---------------------------------------------------------------- moveset 3 (v0.18.11): the new moves
	/** A key with a tap and a hold: down this long is a hold (V, the heal: a little longer). */
	public static final int HOLD_TICKS = 5;
	public static final int HOLD_TICKS_HEAL = 8;
	/** Most blocks one slam breaks (griefing rule). */
	public static final int SLAM_CRATER_BLOCKS = 8;

	/** R within {@link #CHASE_WINDOW} of a Haymaker that launched something, Chase: after it, and back into the ground with it. */
	public static final int CHASE_WINDOW = 40;
	public static final double CHASE_RANGE = 48.0;
	public static final double CHASE_SPEED = 3.4;
	public static final int CHASE_TICKS = 30;
	public static final float CHASE_DAMAGE = 34f;
	public static final double CHASE_SPIKE_SPEED = 2.6;
	/** Where it hits the ground: this to it and to everyone within {@link #CHASE_GROUND_RADIUS}. */
	public static final float CHASE_GROUND_DAMAGE = 15f;
	public static final double CHASE_GROUND_RADIUS = 4.0;
	public static final float CHASE_COST = 4f;
	public static final float CHASE_VOID = 0.3f;

	/** Hold R, Sun Breaker: full after {@link #BREAKER_FULL_TICKS}; the shockwave does a share of the punch to everyone behind the one it hits. */
	public static final int BREAKER_FULL_TICKS = 30;
	public static final int BREAKER_MAX_TICKS = 100;
	public static final float BREAKER_MIN_DAMAGE = 34f;
	public static final float BREAKER_DAMAGE = 80f;
	public static final double BREAKER_REACH = 6.0;
	public static final double BREAKER_WAVE = 12.0;
	public static final double BREAKER_WAVE_DEGREES = 65.0;
	public static final float BREAKER_WAVE_SHARE = 0.45f;
	public static final float BREAKER_COST = 12f;
	public static final float BREAKER_VOID = 0.8f;
	public static final int BREAKER_COOLDOWN = 120;

	/** Tap C, Sky Drag: hold of it, {@link #DRAG_TICKS} along the ground, a slam. Bosses are hammered down where they stand. */
	public static final double DRAG_REACH = 8.0;
	public static final double DRAG_SPEED = 1.1;
	public static final int DRAG_TICKS = 20;
	public static final int DRAG_INTERVAL = 4;
	public static final float DRAG_TICK_DAMAGE = 5f;
	/** Everyone dragged through, and everyone round the slam. */
	public static final float DRAG_PATH_DAMAGE = 16f;
	public static final float DRAG_SLAM_DAMAGE = 32f;
	public static final double DRAG_SLAM_RADIUS = 4.5;
	public static final float DRAG_BOSS_DAMAGE = 48f;
	public static final float DRAG_COST = 14f;
	public static final float DRAG_VOID = 0.7f;
	public static final int DRAG_COOLDOWN = 160;

	/** X while flying, Comet: about 30 blocks along his look, through everyone in the way. */
	public static final int COMET_TICKS = 12;
	public static final double COMET_SPEED = 2.6;
	public static final float COMET_DAMAGE = 26f;
	public static final float COMET_COST = 8f;
	public static final float COMET_VOID = 0.4f;
	public static final int COMET_COOLDOWN = 120;

	/** Tap G, Photon Blasts. */
	public static final float BLAST_DAMAGE = 14f;
	public static final float BLAST_SPLASH_DAMAGE = 6f;
	public static final double BLAST_RADIUS = 1.8;
	public static final double BLAST_SPEED = 3.0;
	public static final double BLAST_RANGE = 48.0;
	public static final float BLAST_COST = 2f;
	public static final float BLAST_VOID = 0.06f;
	public static final int BLAST_COOLDOWN = 5;

	/** Tap Shift+G, Light Lances: six of them, {@link #LANCE_FORM_TICKS} to form, then one every {@link #LANCE_GAP}; fewer enemies share them. */
	public static final int LANCES = 6;
	public static final int LANCE_FORM_TICKS = 10;
	public static final int LANCE_GAP = 2;
	public static final double LANCE_RANGE = 32.0;
	public static final double LANCE_SPEED = 2.6;
	public static final float LANCE_DAMAGE = 15f;
	public static final float LANCE_COST = 16f;
	public static final float LANCE_VOID = 0.8f;
	public static final int LANCE_COOLDOWN = 160;

	/** Hold Z, Solar Storm: 4 s of sunbeams on the area he looks at; nobody is hit more often than every {@link #STORM_REPEAT}. */
	public static final int STORM_TICKS = 88;
	public static final int STORM_DELAY = 8;
	public static final int STORM_INTERVAL = 3;
	public static final int STORM_REPEAT = 15;
	public static final double STORM_RANGE = 36.0;
	public static final double STORM_RADIUS = 6.0;
	public static final double STORM_BEAM_RADIUS = 1.6;
	/** How far the area follows his look, a tick. */
	public static final double STORM_DRIFT = 0.6;
	public static final float STORM_DAMAGE = 14f;
	public static final float STORM_COST = 24f;
	public static final float STORM_VOID = 1.2f;
	public static final int STORM_COOLDOWN = 300;

	/** Hold C, Golden Cyclone: spun round for as long as C is down ({@link #CYCLONE_MIN_TICKS} to {@link #CYCLONE_TICKS}), then thrown. */
	public static final double CYCLONE_REACH = 6.0;
	public static final double CYCLONE_RADIUS = 5.0;
	/** Degrees a tick at full speed. */
	public static final float CYCLONE_SPIN = 36f;
	public static final int CYCLONE_MIN_TICKS = 16;
	public static final int CYCLONE_TICKS = 40;
	public static final int CYCLONE_INTERVAL = 6;
	public static final float CYCLONE_DAMAGE = 10f;
	public static final float CYCLONE_HELD_DAMAGE = 5f;
	public static final float CYCLONE_THROW_DAMAGE = 26f;
	public static final double CYCLONE_THROW_SPEED = 2.4;
	/** Too big to swing: it takes the spin's hits, then this. */
	public static final float CYCLONE_BOSS_DAMAGE = 26f;
	public static final float CYCLONE_COST = 18f;
	public static final float CYCLONE_VOID = 0.8f;
	public static final int CYCLONE_COOLDOWN = 240;

	// ---------------------------------------------------------------- v0.18.11: the comics
	/** The Void tempts him: his own hits do this much more from 50 / 75 Void (never merged: that has {@link #MERGED_DAMAGE}). */
	public static final float TEMPT_DAMAGE = 1.10f;
	public static final float TEMPT_DAMAGE_HIGH = 1.20f;
	/** Shift+X Light Step: he turns to light and is up to this far along his look the next moment. */
	public static final double LIGHT_STEP_RANGE = 40.0;
	public static final float LIGHT_STEP_COST = 10f;
	public static final int LIGHT_STEP_COOLDOWN = 160;
	/** Reform: a killing blow bursts him into light and he rebuilds (at this share of his health). Needs this much Sun, uses all of it, adds Void. */
	public static final int REFORM_TICKS = 40;
	/** ...he can be seen again from here (the light has gathered into a body). */
	public static final int REFORM_SHOWN_TICK = 28;
	public static final float REFORM_SUN = 25f;
	public static final float REFORM_HEALTH = 0.5f;
	public static final float REFORM_VOID = 40f;
	public static final int REFORM_COOLDOWN = 12000;
	/** Golden Guardian's calm: hostile mobs in the light (not bosses) leave off for this long. */
	public static final int CALM_TICKS = 80;
	/** CLOC: how often it looks, how long a line shows, how long before it names the same event again. */
	public static final int CLOC_INTERVAL = 40;
	public static final int CLOC_SHOW_TICKS = 240;
	public static final int CLOC_REPEAT_TICKS = 2400;

	// ---------------------------------------------------------------- Void Form kit (moveset 2, 2026-11-18)
	/** v0.18.11, the takeover only: a field of tendrils bursts out of the ground round its target after {@link #FIELD_WARN_TICKS} of warning. */
	public static final double FIELD_RANGE = 24.0;
	public static final double FIELD_RADIUS = 5.0;
	public static final int FIELD_SPOTS = 11;
	public static final double FIELD_SPOT_RADIUS = 1.25;
	public static final int FIELD_WARN_TICKS = 16;
	public static final int FIELD_RISE_TICKS = 16;
	public static final float FIELD_DAMAGE = 24f;
	public static final double FIELD_KNOCK_UP = 0.9;
	public static final int FIELD_HOLD_TICKS = 20;
	public static final int FIELD_COOLDOWN = 160;

	/** R Tendril Lash: two whips (a 100-degree cone), then the Impale (one creature, further out, pinned and pulled in). */
	public static final float LASH_DAMAGE = 20f;
	public static final double LASH_RANGE = 6.0;
	public static final float IMPALE_DAMAGE = 38f;
	public static final double IMPALE_RANGE = 9.0;
	public static final int IMPALE_PIN_TICKS = 20;
	public static final int LASH_COOLDOWN = 10;
	public static final int LASH_COMBO_WINDOW = 30;
	public static final float LASH_VOID = 0.3f;

	/** Shift+R Erase: the creature is seized and darkens for {@link #ERASE_DELAY_TICKS}, then wiped into a burnt shadow. */
	public static final float ERASE_DAMAGE = 138f;
	public static final double ERASE_RANGE = 24.0;
	public static final int ERASE_DELAY_TICKS = 15;
	public static final int ERASE_COOLDOWN = 400;
	public static final float ERASE_VOID = 2f;

	/** G Shadow Pool: a pool of shadow spreads on the ground; whoever stands in it is held down and hurt. */
	public static final double POOL_RANGE = 24.0;
	public static final double POOL_START_RADIUS = 2.0;
	public static final double POOL_RADIUS = 6.0;
	public static final int POOL_GROW_TICKS = 40;
	public static final int POOL_TICKS = 120;
	public static final float POOL_DAMAGE = 5f;
	public static final int POOL_DAMAGE_INTERVAL = 10;
	public static final int POOL_COOLDOWN = 240;
	public static final float POOL_VOID = 1f;

	/** Shift+G Swallow: the creature is shut inside a black void sphere (held, blind), then spat out. */
	public static final double SPHERE_RANGE = 16.0;
	public static final int SPHERE_TICKS = 60;
	public static final float SPHERE_DAMAGE = 7.5f;
	public static final int SPHERE_DAMAGE_INTERVAL = 10;
	public static final float SPHERE_SPIT_DAMAGE = 23f;
	/** A creature that dies inside is absorbed: the body heals this much. */
	public static final float SPHERE_ABSORB_HEAL = 6f;
	public static final int SPHERE_COOLDOWN = 360;
	public static final float SPHERE_VOID = 1.7f;

	/** Z Nightmare: a wave of horror; mobs flee, players see darkness and reel. */
	public static final double NIGHTMARE_RADIUS = 12.0;
	public static final float NIGHTMARE_DAMAGE = 10f;
	public static final int NIGHTMARE_TICKS = 100;
	public static final int NIGHTMARE_COOLDOWN = 400;
	public static final float NIGHTMARE_VOID = 1.7f;

	/** Shift+Z Shadow Eclipse: a wind-up, then a black sun over him; everything under it is drained, he regenerates; it ends in a collapse. */
	public static final int ECLIPSE_WINDUP_TICKS = 30;
	public static final double ECLIPSE_RADIUS = 16.0;
	public static final int ECLIPSE_TICKS = 200;
	public static final float ECLIPSE_DAMAGE = 7.5f;
	public static final float ECLIPSE_HEAL = 2f;
	public static final float ECLIPSE_COLLAPSE_DAMAGE = 50f;
	public static final int ECLIPSE_COOLDOWN = 1200;
	public static final float ECLIPSE_VOID = 3f;

	/** C Blot Out: drains life and light around him to heal (his remaining Sun burns into health too). */
	public static final double BLOT_RADIUS = 10.0;
	public static final float BLOT_DAMAGE = 12.5f;
	public static final float BLOT_HEAL_PER_VICTIM = 3f;
	public static final float BLOT_HEAL_MAX = 15f;
	/** Each this much Sun burned heals 1. */
	public static final float BLOT_SUN_PER_HEALTH = 5f;
	public static final int BLOT_COOLDOWN = 300;
	public static final float BLOT_VOID = 1f;

	/** Shift+C Shadow Clones: shadow doubles rise from his shadow and hunt. */
	public static final int CLONE_COUNT = 3;
	public static final int CLONE_TICKS = 160;
	public static final double CLONE_SPEED = 0.35;
	public static final double CLONE_HUNT_RANGE = 16.0;
	public static final float CLONE_DAMAGE = 12.5f;
	public static final int CLONE_STRIKE_INTERVAL = 20;
	public static final int CLONE_COOLDOWN = 600;
	public static final float CLONE_VOID = 2f;

	/** X Shadow Step (moveset 2): a blink along his look through a smear of shadow (no light rule any more); things on the path are hit. */
	public static final double STEP_RANGE = 24.0;
	public static final float STEP_DAMAGE = 12.5f;
	public static final int STEP_COOLDOWN = 60;
	public static final float STEP_VOID = 0.35f;

	/**
	 * V Umbral Shroud (round 3, new; the Void's answer to the Molecular Shield): a cloak of darkness for {@link #SHROUD_TICKS} -- damage taken
	 * x(1 - {@link #SHROUD_RESIST}), projectiles reaching it are swallowed, whoever strikes him in melee is withered and blinded.
	 */
	public static final double SHROUD_RADIUS = 3.0;
	public static final int SHROUD_TICKS = 160;
	public static final float SHROUD_RESIST = 0.4f;
	public static final int SHROUD_WITHER_TICKS = 60;
	public static final int SHROUD_COOLDOWN = 400;
	public static final float SHROUD_VOID = 1f;

	/**
	 * Shift+V Shadow Meld (round 3, new utility): he sinks into the shadows -- invisible, faster (Speed {@link #MELD_SPEED_AMP} + 1), and every
	 * mob hunting him within {@link #MELD_RADIUS} loses him -- for {@link #MELD_TICKS}, or until he uses a Void attack.
	 */
	public static final int MELD_TICKS = 120;
	public static final int MELD_SPEED_AMP = 1;
	public static final double MELD_RADIUS = 32.0;
	public static final int MELD_COOLDOWN = 600;
	public static final float MELD_VOID = 0.6f;

	/** H back to the Sentry while merged (round 3: H; was Shift+V / V): only below this. */
	public static final float RETURN_MAX_VOID = 90f;

	// ---------------------------------------------------------------- the takeover
	/** Moveset 2 (user: "when the void takes control only make him attack once every 2 seconds with an ability or an M1"; v0.18.11, user: every 1.2 s): one shared cooldown
	 * for every attack of the takeover's brain -- a Void move or a fist swing alike. (The decay disc and its weak-mob damage are not attacks.) */
	public static final int TAKEOVER_ATTACK_INTERVAL = 24;
	/** Its fists (an M1). */
	public static final float TAKEOVER_FIST_DAMAGE = 23f;
	public static final double TAKEOVER_FIST_REACH = 3.5;
	/** Nothing for the first 30 s. */
	public static final int MIND_DELAY_TICKS = 600;
	/** A failed room adds 20 s. */
	public static final int ROOM_FAIL_TICKS = 400;
	/** v0.18.12: no room can honestly be won faster than this (server check: the maze, the floor, face to face; the quickest of thousands of bot games took about twice as long), nor with less than this done in it: lights, lights, blows. */
	public static final int[] ROOM_MIN_TICKS = { 180, 180, 360 };
	public static final int[] ROOM_MIN_SCORE = { 3, 10, 6 };
	/** v0.18.12: the trial after the serum: a win sooner than this isn't one; no word after this long is a loss. */
	public static final int SUN_TRIAL_MIN_TICKS = 450;
	public static final int SUN_TRIAL_MAX_TICKS = 4800;
	/** v0.18.12 (user): how often the O.X.E. vat gives its Sentry Essence. */
	public static final float VAT_ESSENCE_CHANCE = 0.4f;
	public static final int ROOMS = 3;
	/**
	 * v0.18.11: the Void's control of the body, 0..100 ({@code SentryState.grip}): the one way to beat it. Each Shame Room cleared takes a third for
	 * good; helpers holding on drain it (this per counted click, a held click comes every 4 ticks and counts at most every {@link #HELP_INTERVAL}: about 1 a second each,
	 * x1.2 by day, x0.8 by night, doubled while the Void is staggered).
	 */
	public static final float HELP_PER_CLICK = 0.2f;
	public static final int HELP_INTERVAL = 3;
	public static final float HELP_STAGGERED = 2.0f;
	public static final float ROOM_CONTROL = 100f / 3f;
	/** Control creeps back a second when nobody holds on (day / night), never above what the cleared rooms left it. */
	public static final float GRIP_REGEN_DAY = 0.25f;
	public static final float GRIP_REGEN_NIGHT = 1.0f;
	/** Nobody has reached it for this long: the control starts to creep back. */
	public static final int GRIP_REGEN_DELAY = 60;
	/** The Void can't be killed. A big hit (after its resist; hits within {@link #STAGGER_WINDOW} add up) staggers it, then it can't be staggered again for a while. */
	public static final float STAGGER_DAMAGE = 12f;
	public static final int STAGGER_WINDOW = 40;
	public static final int STAGGER_TICKS = 60;
	public static final int STAGGER_IMMUNE_TICKS = 200;
	/** The Void with the body hits this much harder than merged by choice does unscaled (with the +25% on every move: +50% over v0.18.10). */
	public static final float TAKEOVER_DAMAGE = 1.2f;
	/** The safety limit: from {@code TAKEOVER_FADE_TICKS} before {@code TAKEOVER_MAX_TICKS} of takeover (time online) its control runs out by itself. */
	public static final int TAKEOVER_MAX_TICKS = 12000;
	public static final int TAKEOVER_FADE_TICKS = 1200;
	/** Nearby players see the control bar within this. */
	public static final double CONTROL_BAR_RANGE = 96.0;
	/** The body flies at this (blocks a tick) and hunts within this. */
	public static final double TAKEOVER_SPEED = 0.55;
	public static final double TAKEOVER_HUNT_RANGE = 24.0;
	public static final double TAKEOVER_WANDER_RANGE = 128.0;
	/** Rework 2 (2026-11-17): it hangs this high above the ground under it (clamped under the build height)... */
	public static final double TAKEOVER_HOVER_HEIGHT = 50.0;
	/** ...rising at most this fast (blocks a tick; it eases in over the last ~10 blocks: ~5-6 s from the ground)... */
	public static final double TAKEOVER_RISE_SPEED = 0.6;
	/** ...and comes down only for a strong target, slowly (blocks a tick). */
	public static final double TAKEOVER_DESCEND_SPEED = 0.25;
	/** A strong target this far away horizontally (and no more than 80 below / 40 above) brings it down. */
	public static final double TAKEOVER_ENGAGE_RANGE = 64.0;
	/** "Strong": any player, a {@code #c:bosses} mob, or max health / armour at least this. */
	public static final float TAKEOVER_STRONG_HEALTH = 40f;
	public static final double TAKEOVER_STRONG_ARMOR = 15.0;
	/** No progress for this long while it wants to move: it decays its way out. */
	public static final int TAKEOVER_STUCK_TICKS = 20;
	/** The sphere it carves around itself when stuck (and the most blocks one carve may take). */
	public static final double TAKEOVER_CARVE_RADIUS = 2.5;
	public static final int TAKEOVER_CARVE_MAX = 96;
	/** Weak mobs inside the spreading destruction take this much every second. */
	public static final float TAKEOVER_CONSUME_DAMAGE = 7.5f;
	/** A kill is absorbed: it heals the body this much. */
	public static final float ABSORB_HEAL = 4f;
	/** Void after the takeover: thrown out, death. */
	public static final float VOID_AFTER_WIN = 40f;
	public static final float VOID_AFTER_DEATH = 60f;
	public static final int KNEEL_TICKS = 60;

	// ---------------------------------------------------------------- the void matter
	/**
	 * Rework 2 (2026-11-17): the destruction is a disc on the ground under the Void, 8 blocks at first, growing 0.4 a second for the
	 * whole takeover up to 56 (reached after 2 minutes: ~9,850 columns).
	 */
	public static final double MATTER_START_RADIUS = 8.0;
	public static final double MATTER_GROWTH_PER_SECOND = 0.4;
	public static final double MATTER_MAX_RADIUS = 56.0;
	/** Each column is eaten from its original surface down this many layers at the edge... */
	public static final int MATTER_DEPTH_EDGE = 3;
	/** ...to this many under the centre (a bowl). Trees, plants and builds above the surface go too. */
	public static final int MATTER_DEPTH_CENTRE = 10;
	/** Blocks that start decaying per tick at most, out of this many column tries. */
	public static final int MATTER_BLOCKS_PER_TICK = 48;
	public static final int MATTER_TRIES_PER_TICK = 160;
	/** A decaying block fades to black over this many ticks (plus up to a quarter more by position) before it goes. */
	public static final int DECAY_TICKS = 40;
	/** Blocks carved out of its way (stuck, or a wall ahead) fade faster. */
	public static final int CARVE_DECAY_TICKS = 14;
	/** Decay batches are sent to players within this of the batch. */
	public static final double DECAY_SYNC_RANGE = 192.0;
	/** The old void matter block (kept registered for old worlds) turns to nothing after this. */
	public static final int MATTER_DISSOLVE_TICKS = 30;
	/** The eaten world comes back this long after control returns... */
	public static final int RESTORE_DELAY_TICKS = 1200;
	/** ...this many blocks a tick (in loaded chunks; the rest wait for theirs to load). */
	public static final int RESTORE_PER_TICK = 64;

	/** A burnt shadow on the ground fades after this. */
	public static final int SHADOW_TICKS = 2400;

	// ---------------------------------------------------------------- the Sentry Suit
	/** The suit mends 1 durability every this many ticks, worn or anywhere in the inventory. */
	public static final int SUIT_REPAIR_INTERVAL = 60;
	/** v0.18.11: the suit of light (H): how long it takes to build and to let go, when each piece locks on (boots, legs, belt, chest, arms, collar), the last flash. */
	public static final int SUIT_UP_TICKS = 80;
	public static final int SUIT_DOWN_TICKS = 30;
	public static final int SUIT_FORM_START = 22;
	public static final int SUIT_FORM_TICKS = 44;
	public static final int[] SUIT_PIECE_TICKS = { 28, 36, 41, 50, 60, 65 };
	public static final int SUIT_FLASH_TICK = 70;
	/** How long H is held for Let It Out (a shorter press is the suit). */
	public static final int H_HOLD_TICKS = 20;
}
