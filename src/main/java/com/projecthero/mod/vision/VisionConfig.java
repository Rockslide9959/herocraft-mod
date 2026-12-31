package com.projecthero.mod.vision;

/**
 * v0.17.3 Vision: every number of the power in one place ({@code docs/VISION_DESIGN.md}). Ticks unless said otherwise; energy is
 * the 0..100 Mind Stone bar.
 */
public final class VisionConfig {
	private VisionConfig() {
	}

	public static final int S = 20;

	// ---------------------------------------------------------------- passives (the synthezoid body)
	/** 20 + 25 = 45 health. */
	public static final double HEALTH_BONUS = 25.0;
	/** Off every hit: v0.18.7 80%, as Thor (was 30%). */
	public static final float DAMAGE_RESIST = com.projecthero.mod.combat.HeroToughness.DAMAGE_RESIST;
	public static final double MELEE_BONUS = 6.0;
	/** No hunger: the food bar is held here with no saturation (a slow self-repair, never starving). */
	public static final int FOOD_LEVEL = 18;

	// ---------------------------------------------------------------- the Mind Stone bar (Meter)
	public static final float ENERGY_MAX = 100f;
	/** Regeneration a second: direct sunlight (the solar jewel), daylight in shade or night, the dark. */
	public static final float REGEN_SUN = 4f;
	public static final float REGEN_SHADE = 2.5f;
	public static final float REGEN_DARK = 1.5f;
	/** The bar ticks in place and is re-sent this often. */
	public static final int SYNC_INTERVAL = 5;

	// ---------------------------------------------------------------- flight (double-tap Space, free)
	public static final int FLIGHT_TOGGLE_COOLDOWN = 10;
	public static final int FLIGHT_LIFTOFF_GRACE = 10;

	// ---------------------------------------------------------------- R (hold): Mind Stone Beam
	/** v0.18.11 (user: "the beam takes too much mind stone energy"): half of the old 6 and 12, so a full bar is about 16 s of beam (was 8). */
	public static final float BEAM_START_COST = 3f;
	public static final float BEAM_COST_PER_SECOND = 6f;
	public static final double BEAM_RANGE = 32.0;
	public static final float BEAM_DAMAGE = 7f;
	public static final int BEAM_HIT_INTERVAL = 5;
	public static final int BEAM_MAX_TICKS = 8 * S;
	public static final double BEAM_PUSH = 0.18;
	public static final int BEAM_COOLDOWN = 30;

	// ---------------------------------------------------------------- R (tap): the quick shot
	/** R let go within this long is a shot; held longer it becomes the beam. */
	public static final int SHOT_TAP_TICKS = 5;
	public static final float SHOT_COST = 4f;
	public static final float SHOT_DAMAGE = 9f;
	public static final int SHOT_COOLDOWN = 8;

	// ---------------------------------------------------------------- Shift+R: Solar Lance
	public static final float LANCE_COST = 30f;
	/** The shortest charge (a tap) and the full one; the damage grows evenly between them. */
	public static final int LANCE_CHARGE_TICKS = 12;
	public static final int LANCE_FULL_TICKS = 2 * S;
	public static final float LANCE_DAMAGE = 20f;
	public static final float LANCE_FULL_DAMAGE = 40f;
	public static final double LANCE_RANGE = 48.0;
	public static final double LANCE_WIDTH = 0.9;
	public static final int LANCE_COOLDOWN = 6 * S;

	// ---------------------------------------------------------------- G: Density Combo (light, phased, diamond slam)
	public static final float COMBO_LIGHT_COST = 4f;
	public static final float COMBO_LIGHT_DAMAGE = 10f;
	public static final float COMBO_PHASED_COST = 6f;
	/** Ignores armour. */
	public static final float COMBO_PHASED_DAMAGE = 11f;
	/** Between two hits, and how long he has to throw the next one. */
	public static final int COMBO_GAP = 8;
	public static final int COMBO_WINDOW = 30;
	/** The slam: 18 to its target, this much to everything else round it. */
	public static final double COMBO_SLAM_RADIUS = 3.0;
	public static final float COMBO_SLAM_SPLASH = 8f;
	public static final float PUNCH_COST = 10f;
	public static final float PUNCH_DAMAGE = 18f;
	public static final double PUNCH_REACH = 5.0;
	public static final double PUNCH_LAUNCH = 1.8;
	public static final double PUNCH_LIFT = 0.4;
	public static final float PUNCH_WALL_DAMAGE = 6f;
	public static final int PUNCH_WALL_TICKS = 30;
	public static final int PUNCH_COOLDOWN = 30;

	// ---------------------------------------------------------------- Shift+G: Phase Strike
	public static final float STRIKE_COST = 15f;
	/** Ignores armour. */
	public static final float STRIKE_DAMAGE = 14f;
	public static final double STRIKE_REACH = 5.0;
	public static final int STRIKE_STUN_TICKS = 2 * S;
	public static final int STRIKE_COOLDOWN = 4 * S;

	/** What he can lift: not bosses or players, up to this much health. G throws it, R blasts it point-blank. */
	public static final float HOLD_MAX_HEALTH = 120f;
	public static final int HOLD_MAX_TICKS = 3 * S;
	public static final double HOLD_THROW_SPEED = 2.4;
	public static final float HOLD_IMPACT_DAMAGE = 10f;
	public static final int HOLD_IMPACT_TICKS = 2 * S;
	public static final float HOLD_BLAST_DAMAGE = 22f;
	public static final float HOLD_BLAST_COST = 10f;

	/** From this much health a creature counts as a boss for Mind Control, Entomb and the lift. */
	public static final float BOSS_HEALTH = 150f;

	// ---------------------------------------------------------------- Z: Mind Control
	public static final float MIND_COST = 35f;
	public static final double MIND_RANGE = 24.0;
	public static final int MIND_TICKS = 20 * S;
	public static final double MIND_HUNT_RADIUS = 16.0;
	public static final int MIND_COOLDOWN = 45 * S;

	// ---------------------------------------------------------------- Shift+Z: Mind Stone Unleashed
	public static final float UNLEASH_COST = 80f;
	public static final int UNLEASH_TICKS = 3 * S;
	public static final float UNLEASH_DAMAGE = 7f;
	public static final int UNLEASH_HIT_INTERVAL = 4;
	public static final double UNLEASH_RANGE = 48.0;
	/** The wide beam's reach either side of its line. */
	public static final double UNLEASH_RADIUS = 1.6;
	/** The finish: the beam doubles for its last moments, then goes up where it points. No blocks are harmed. */
	public static final int UNLEASH_FINISH_TICKS = 12;
	public static final float UNLEASH_BLAST_DAMAGE = 30f;
	public static final double UNLEASH_BLAST_RADIUS = 5.0;
	public static final int UNLEASH_COOLDOWN = 2 * 60 * S;

	// ---------------------------------------------------------------- X: Phase Dash
	public static final float DASH_COST = 8f;
	public static final double DASH_DISTANCE = 10.0;
	public static final int DASH_TICKS = 5;
	/** Intangible this long (a little past the dash). */
	public static final int DASH_IFRAMES = 8;
	public static final int DASH_COOLDOWN = S;

	// ---------------------------------------------------------------- Shift+X: Density Dive
	public static final float DIVE_COST = 25f;
	public static final double DIVE_RANGE = 24.0;
	/** Blocks a tick rushing at the target. */
	public static final double DIVE_SPEED = 2.6;
	public static final int DIVE_MAX_TICKS = 14;
	public static final float DIVE_DAMAGE = 22f;
	public static final double DIVE_KNOCKBACK = 1.8;
	public static final int DIVE_STUN_TICKS = S;
	/** Where he ends: this far past the target along his path. */
	public static final double DIVE_BEHIND = 2.5;
	/** The meteor drop: needs this much air below him. */
	public static final double METEOR_MIN_HEIGHT = 4.0;
	public static final double METEOR_SPEED = 2.4;
	public static final int METEOR_MAX_TICKS = 60;
	public static final float METEOR_DAMAGE = 14f;
	public static final float METEOR_PER_BLOCK = 0.6f;
	public static final float METEOR_BONUS_MAX = 16f;
	public static final double METEOR_RADIUS = 4.5;
	/** No target and no air: a short forward rush that hits the first creature. */
	public static final int RUSH_TICKS = 6;
	public static final double RUSH_SPEED = 1.6;
	public static final int DIVE_COOLDOWN = 5 * S;

	// ---------------------------------------------------------------- C: Entomb
	public static final float ENTOMB_COST = 20f;
	public static final double ENTOMB_RANGE = 16.0;
	public static final float ENTOMB_DAMAGE = 10f;
	public static final int ENTOMB_TICKS = 5 * S;
	/** A player is only rooted, and only this long. */
	public static final int ENTOMB_PLAYER_TICKS = 30;
	public static final int ENTOMB_SINK_TICKS = 6;
	public static final int ENTOMB_COOLDOWN = 10 * S;

	// ---------------------------------------------------------------- Shift+C: Diamond Density (toggle)
	public static final float DENSITY_DRAIN_PER_SECOND = 3f;
	/** Off every hit, on top of the passive (v0.18.7: 0.2 x 0.5 = 90% off in all). */
	public static final float DENSITY_RESIST = 0.5f;
	public static final double DENSITY_MELEE = 6.0;
	public static final double DENSITY_SLOW = -0.35;
	public static final int DENSITY_TOGGLE_COOLDOWN = S;

	/** Landing as diamond from this high shakes the ground. */
	public static final double QUAKE_MIN_FALL = 2.5;
	public static final float QUAKE_DAMAGE = 6f;
	public static final float QUAKE_PER_BLOCK = 0.5f;
	public static final float QUAKE_MAX_DAMAGE = 16f;
	public static final double QUAKE_RADIUS = 4.5;

	// ---------------------------------------------------------------- V: Phase Veil
	public static final float VEIL_COST = 40f;
	public static final double VEIL_RADIUS = 8.0;
	public static final int VEIL_TICKS = 3 * S;
	public static final int VEIL_COOLDOWN = 60 * S;

	// ---------------------------------------------------------------- H: Human Hologram (toggle)
	/** The hologram builds over him top-down / drains feet-first over this long. */
	public static final int HOLOGRAM_SHIMMER_TICKS = 16;
	public static final int HOLOGRAM_TOGGLE_COOLDOWN = 30;

	// ---------------------------------------------------------------- Shift+V: Intangibility (toggle)
	/** v0.18.11 (user: "the intangibility takes too much"): half of the old 10 and 8, so a full bar is about 24 s of phasing (was 11). */
	public static final float PHASE_START_COST = 5f;
	public static final float PHASE_DRAIN_PER_SECOND = 4f;
	public static final int PHASE_TOGGLE_COOLDOWN = S;
	/** Whoever hits him by hand through it is dazed this long. */
	public static final int PHASE_STUN_TICKS = S;
}
