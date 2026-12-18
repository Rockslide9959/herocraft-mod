package com.projecthero.mod.doctordoom;

/**
 * v0.18.7: Doctor Doom's numbers in one place (see {@code docs/DOCTOR_DOOM_REFERENCE.md}). Ticks unless named otherwise.
 */
public final class DoomTuning {
	private DoomTuning() {
	}

	// ---------------------------------------------------------------- the trigger and replays
	/** The event starts 1-2 Minecraft days after the third big boss. */
	public static final long START_DELAY_MIN = 24000L, START_DELAY_MAX = 48000L;
	public static final int COOLDOWN_DAYS_WIN = 7, COOLDOWN_DAYS_LOSS = 12;

	// ---------------------------------------------------------------- the clock
	public static final long CLOCK_TICKS = 6L * 24000L;
	public static final int OPENING_TICKS = 60 * 20;
	public static final double ANCHOR_SLOW_PER = 0.25, MIN_CLOCK_RATE = 0.25;
	/** Clock fractions (left) at which the anchors open, the Embassy appears and the Great Rift tears open. */
	public static final double[] ANCHOR_AT = { 0.85, 0.65, 0.45 };
	public static final double EMBASSY_AT = 0.70, GREAT_RIFT_AT = 0.10;
	/** Rifts near players: how often, how far, when variants start. */
	public static final int RIFT_EVERY = 4 * 60 * 20;
	public static final double RIFT_CHANCE = 0.75;
	public static final int RIFT_MIN = 18, RIFT_MAX = 30;
	public static final double VARIANTS_FROM = 0.5, VARIANT_CHANCE = 0.3;
	public static final int MAX_EVENT_MOBS = 30;
	public static final int RIFT_SPAWN_DELAY = 60, RIFT_LIFE = 30 * 20;
	/** At zero with nobody at the Great Rift this long, Doom wins anyway. */
	public static final long FINALE_WAIT = 24000L;
	public static final int FINALE_TIMEOUT = 25 * 60 * 20;
	public static final double FINALE_RADIUS = 48.0;

	// ---------------------------------------------------------------- structures
	public static final double ANCHOR_HEALTH = 400.0, ANCHOR_HEALTH_PER = 150.0, TETHER_HEALTH = 250.0, LOCK_HEALTH = 300.0;
	public static final int ANCHOR_MIN = 120, ANCHOR_MAX = 220, EMBASSY_MIN = 300, EMBASSY_MAX = 500;
	public static final int GUARD_TOPUP = 2 * 60 * 20;
	public static final int PLATFORM_SPOOL = 5 * 20, PLATFORM_COLD = 24000;
	public static final double PLATFORM_REACH = 12.0;

	// ---------------------------------------------------------------- the boss
	/** v0.18.8 balance pass: 12000 / +50% made the fight a slog; the early Doom scales with the clock ({@link #earlyScale}). */
	public static final double HEALTH = 9000.0, HEALTH_PER_EXTRA = 0.55, EARLY_SCALE = 0.6;
	public static final double EARLY_MIN = 0.45, EARLY_SPAN = 0.30;
	/** Phase floors (fraction of max health where each phase starts): 2 at 75%, 3 at 55%, 4 at 35%, 5 at 15%. */
	public static final float[] PHASE_AT = { 1.0f, 0.75f, 0.55f, 0.35f, 0.15f };
	/** No ordinary hit takes more than this share of a player's max health (before armour). v0.18.8: 0.8 -> 0.45. */
	public static final float HIT_CAP = 0.45f;
	/** A named, telegraphed set piece or ultimate: never more than this. */
	public static final float BIG_HIT_CAP = 0.65f;
	public static final double ARMOR = 14.0, TOUGHNESS = 8.0;
	/** Phase cutscenes (v0.18.8: one per change); phase 5's ascension is longer. */
	public static final int TRANSITION_TICKS = 80, ASCEND_TICKS = 120, FALL_TICKS = 90;
	/** After every set piece: Exposed (damage taken x {@link #EXPOSED_MULT}). */
	public static final int EXPOSED_TICKS = 60;
	public static final float EXPOSED_MULT = 1.3f;
	/** The set-piece rhythm: the first 8 s after a phase starts, then every 22 s. */
	public static final int SET_PIECE_FIRST = 8 * 20, SET_PIECE_EVERY = 22 * 20;
	/** Gate of the Dark Dimension: this share of his max health in damage interrupts the channel. */
	public static final float GATE_BREAK = 0.03f;
	/** Phase 3's Doom variants: each this share of Doom's max health. */
	public static final float COUNCIL_SCALE = 0.06f;
	public static final double AEGIS_HEALTH = 60.0;
	public static final int STEAL_TICKS = 15 * 20;
	public static final float SHIELD_FRACTION = 0.04f;
	public static final float SHIELD_MAX = 700f;
	public static final int SHIELD_LIFE = 20 * 20;
	public static final float GRAB_BREAK = 0.03f;
	public static final int BIND_TICKS = 4 * 20, BIND_SWINGS = 8;
	public static final int CLONE_LIFE = 20 * 20;
	public static final int DEMON_LIFE = 30 * 20;

	// damage
	public static final float BEAM = 7f, MISSILE = 14f, GRAB_SHOCK = 6f, BOLT = 10f, CLONE_BOLT = 5f, TELE_STRIKE = 18f,
			STOLEN = 16f, KNEEL = 30f, STARFALL = 16f, UNMAKE = 26f, MELEE = 12f, DOOMBOT_BLAST = 5f, FALL_PENALTY = 6f;
	/** v0.18.8 moves. */
	public static final float REPULSE = 12f, ORBITAL = 22f, BANDS = 10f, HEX = 12f, GATE_FIRE = 14f, LANCE = 14f, INCURSION = 24f,
			WRATH = 8f, JUDGEMENT = 34f, BRUISER_DASH = 8f;
	public static final int BANDS_ROOT = 40;

	// ---------------------------------------------------------------- v0.18.8 the lead-up: strikes and incursions
	/** The clock strikes at these fractions left (IX, X, XI, the final hour). */
	public static final double[] STRIKES_AT = { 0.75, 0.50, 0.25, 0.10 };
	public static final int INCURSION_LIFE = 3 * 60 * 20, INCURSION_WAVE = 20 * 20;
	public static final int INCURSION_MIN = 40, INCURSION_MAX = 70;
	public static final double INCURSION_HEALTH = 300.0, INCURSION_HEALTH_PER = 120.0;
	/** Sealed: the clock goes back 6 in-game hours (never past the strike's fraction + 10%); missed: forward 3 hours. */
	public static final double SEAL_BACK = 6000.0, MISS_FORWARD = 3000.0, SEAL_CAP_OVER = 0.10;
	/** Arena obelisks round the Great Rift. */
	public static final int OBELISKS = 12;
	public static final double OBELISK_RADIUS = 44.0;
	/** Doombot roles. */
	public static final double BRUISER_HEALTH = 60.0, SENTINEL_HEALTH = 50.0, SENTINEL_LINK = 10.0;
	public static final float SENTINEL_SHARE = 0.5f;

	public static double health(int fighters, boolean early) {
		double h = HEALTH * (1.0 + HEALTH_PER_EXTRA * (Math.max(1, fighters) - 1));
		return early ? h * EARLY_SCALE : h;
	}

	/** v0.18.8: the early (Time Platform) Doom's share of full health, by the clock left: weaker the sooner you strike. */
	public static double earlyScale(double clockFraction) {
		double f = Math.max(0.0, Math.min(1.0, clockFraction));
		return EARLY_MIN + EARLY_SPAN * (1.0 - f);
	}

	public static double health(int fighters, double scale) {
		return HEALTH * (1.0 + HEALTH_PER_EXTRA * (Math.max(1, fighters) - 1)) * scale;
	}

	/** v0.18.8: the clock (ticks left) after an incursion: sealed turns it back (capped), missed pushes it on. */
	public static double afterIncursion(double clockLeft, boolean sealed, double strikeFraction) {
		if (sealed) {
			return Math.max(clockLeft, Math.min(clockLeft + SEAL_BACK, CLOCK_TICKS * Math.min(1.0, strikeFraction + SEAL_CAP_OVER)));
		}
		return Math.max(0.0, clockLeft - MISS_FORWARD);
	}

	/** The cap (share of max health) for a hit: ordinary or a set piece. */
	public static float cap(boolean big) {
		return big ? BIG_HIT_CAP : HIT_CAP;
	}

	/** The clock's speed with {@code anchorsDown} anchors destroyed (1 = full speed). */
	public static double clockRate(int anchorsDown) {
		return Math.max(MIN_CLOCK_RATE, 1.0 - ANCHOR_SLOW_PER * Math.max(0, anchorsDown));
	}

	/** Which phase (1..5) a health fraction belongs to. */
	public static int phaseFor(float fraction) {
		int p = 1;
		for (int i = 1; i < PHASE_AT.length; i++) {
			if (fraction <= PHASE_AT[i]) {
				p = i + 1;
			}
		}
		return p;
	}
}
