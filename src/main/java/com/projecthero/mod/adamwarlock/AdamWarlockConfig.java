package com.projecthero.mod.adamwarlock;

/**
 * v0.18.2 Adam Warlock: every number of the power in one place ({@code docs/ADAM_WARLOCK_DESIGN.md}). Ticks unless said otherwise.
 * v0.18.7 (user, second call: "Adam warlock should scale to S tier abilities ... Give him 70% damage shrug and S tier damage like superman
 * and Thor"): every hit set to the S tier, move by move against Thor's and the Kryptonian's kits by role (melee bonus +11 / +14, light
 * ranged 22 / 12-24, beam about 16 a second each, strong hit 26 / 28-32, AoE 26 / 30, ultimate 100 / 120), about their average; no single hit over
 * {@link #MAX_HIT} (Thor's cap). (The first v0.18.7 pass put him in the A tier with Cyborg and Shazam; the user took that back.)
 */
public final class AdamWarlockConfig {
	private AdamWarlockConfig() {
	}

	public static final int S = 20;
	/** No single Adam Warlock hit goes over this (Thor's S-tier cap, {@code ThorKit.MAX_HIT}). */
	public static final float MAX_HIT = 60f;

	// ---------------------------------------------------------------- passives (the perfect body)
	/** 20 + 20 = 40 health (Thor's). */
	public static final double HEALTH_BONUS = 20.0;
	/** v0.18.7 (user: "Give him 70% damage shrug"): 70% of every hit shrugged (was 75%; his own cut, not one of the 80% S-tier seven). */
	public static final float DAMAGE_RESIST = 0.70f;
	/** v0.18.7 (user: "diamond level Armour naturally"): a full diamond set's armour and toughness from the power, nothing worn (the shared
	 *  {@code combat.HeroNaturalArmour} pair). */
	public static final double ARMOR_BONUS = com.projecthero.mod.combat.HeroNaturalArmour.ARMOUR;
	public static final double TOUGHNESS_BONUS = com.projecthero.mod.combat.HeroNaturalArmour.TOUGHNESS;
	/** v0.18.7 (user: "Make adam warlock deal 13 damage per punch"): fists 1 + 12 = 13, between Thor +11 and the Kryptonian +14 (was +20). */
	public static final double MELEE_BONUS = 12.0;
	public static final double SPEED_BONUS = 0.20;
	public static final double KNOCKBACK_RESIST = 0.35;
	/** Heals 1 health this often while hurt. v0.18.7 (user: "lower adam warlocks regeneration to regen 1"): 50, Regeneration I's rate (was 40). */
	public static final int REGEN_INTERVAL = 50;

	// ---------------------------------------------------------------- Cosmic Energy (Meter)
	public static final float ENERGY_MAX = 100f;
	public static final float ENERGY_REGEN = 4f;
	/** Share of every hit taken (before his resistance) that refills the bar. */
	public static final float ABSORB_SHARE = 0.25f;
	/** Fire, lightning, magic and explosions: cut by this much more, and this share of the hit refills the bar. */
	public static final float ENERGY_HIT_RESIST = 0.5f;
	public static final float ENERGY_HIT_ABSORB = 0.5f;
	/** A creature killed by a Soul Gem move: the gem keeps the soul. */
	public static final float SOUL_KILL_ENERGY = 8f;
	public static final int SYNC_INTERVAL = 5;
	/** v0.18.7: the full Adam Warlock armour set makes every Cosmic Energy refill this much bigger (30% faster). */
	public static final float SUIT_ENERGY_MULT = com.projecthero.mod.combat.HeroNaturalArmour.SUIT_REGEN_MULTIPLIER;

	// ---------------------------------------------------------------- Soul Strain (Gauge)
	public static final float STRAIN_MAX = 100f;
	public static final float STRAIN_DECAY = 5f;
	/** No Soul Gem move for this long before the strain starts to fall. */
	public static final int STRAIN_DECAY_DELAY = 3 * S;
	public static final float STRAINED_AT = 50f;
	public static final float MAGUS_AT = 85f;
	/** Health drained each second while the Magus stirs (never below 1). */
	public static final float MAGUS_DRAIN = 1f;
	public static final float OVERLOAD_DAMAGE = 8f;
	public static final int OVERLOAD_LOCK = 15 * S;
	public static final float OVERLOAD_RESET = 60f;

	// ---------------------------------------------------------------- flight (double-tap Space, free)
	public static final int FLIGHT_TOGGLE_COOLDOWN = 10;
	public static final int FLIGHT_LIFTOFF_GRACE = 10;

	// ---------------------------------------------------------------- R: Quantum Blast
	public static final float BLAST_COST = 10f;
	public static final double BLAST_RANGE = 40.0;
	public static final float BLAST_DAMAGE = 22f; // v0.18.7 S tier: Thor's hurled Mjolnir / Palm 22, the Kryptonian's throw 24 (was 24)
	public static final float BLAST_SPLASH = 11f; // v0.18.7 S tier: half the bolt, as before (was 12)
	public static final double BLAST_SPLASH_RADIUS = 2.5;
	public static final int BLAST_COOLDOWN = 30;

	// ---------------------------------------------------------------- Shift+R (hold): Soul Gem Beam
	public static final float BEAM_START_COST = 8f;
	public static final float BEAM_COST_PER_SECOND = 10f;
	public static final double BEAM_RANGE = 32.0;
	public static final float BEAM_DAMAGE = 5f; // v0.18.7 S tier: 20 a second (a hit every 5 ticks); Thor's laser and the Kryptonian's Heat Vision both land about 16 a second, the Soul Strain pays for the rest (was 24)
	public static final int BEAM_HIT_INTERVAL = 5;
	public static final float BEAM_HEAL = 1f;
	public static final int BEAM_MAX_TICKS = 5 * S;
	public static final float BEAM_STRAIN_PER_SECOND = 12f;
	public static final int BEAM_COOLDOWN = 3 * S;

	// ---------------------------------------------------------------- G: Cosmic Strike
	public static final float STRIKE_COST = 8f;
	public static final float STRIKE_DAMAGE = 28f; // v0.18.7 S tier: Thor's Lightning Strike 26, the Kryptonian's Strike 28 / Punch 32 (was 26)
	public static final double STRIKE_REACH = 5.0;
	public static final double STRIKE_LAUNCH = 1.6;
	public static final double STRIKE_LIFT = 0.45;
	public static final int STRIKE_COOLDOWN = 30;

	// ---------------------------------------------------------------- Shift+G: Transmutation
	public static final float TRANSMUTE_COST = 15f;
	public static final double TRANSMUTE_RANGE = 8.0;
	/** Every block within this of the one looked at (a 3x3x3). */
	public static final int TRANSMUTE_RADIUS = 1;
	/** Creatures with this much max health or less (not bosses, players, pets, named mobs or villagers) turn to gold. */
	public static final float GOLD_MAX_HEALTH = 30f;
	public static final int GOLD_NUGGETS_MIN = 2;
	public static final int GOLD_NUGGETS_MAX = 5;
	/** Anything bigger: armour-ignoring damage and Slowness III. */
	public static final float TRANSMUTE_DAMAGE = 26f; // v0.18.7 S tier: armour-ignoring, so a little under Thor's Execute 28 / the Kryptonian's Strike 28 (was 28)
	public static final int TRANSMUTE_SLOW_TICKS = 3 * S;
	public static final int TRANSMUTE_COOLDOWN = 3 * S;

	// ---------------------------------------------------------------- Z: Cosmic Nova
	public static final float NOVA_COST = 25f;
	public static final float NOVA_DAMAGE = 28f; // v0.18.7 S tier: Thor's Thunderclap 26, the Kryptonian's Slam 30 (was 28)
	public static final double NOVA_RADIUS = 7.0;
	public static final double NOVA_LIFT = 0.8;
	public static final double NOVA_PUSH = 1.2;
	public static final int NOVA_COOLDOWN = 8 * S;

	// ---------------------------------------------------------------- Shift+Z: Soul Gem Judgement (ultimate)
	public static final float JUDGE_COST = 100f;
	public static final float JUDGE_STRAIN = 50f;
	public static final int JUDGE_TICKS = 2 * S;
	public static final double JUDGE_RADIUS = 16.0;
	public static final float JUDGE_DRAIN = 8f; // v0.18.7 S tier: 64 over the 2 s, as before
	public static final int JUDGE_DRAIN_INTERVAL = 5;
	public static final float JUDGE_HEAL_SHARE = 0.25f;
	public static final float JUDGE_DAMAGE = 60f; // v0.18.7 S tier: the ultimate: Thor's God of Thunder 100 / the Kryptonian's Flare 120, held to MAX_HIT 60 (was 55)
	/** A non-boss left at or under this share of its health has its soul taken. */
	public static final float JUDGE_EXECUTE = 0.15f;
	public static final int JUDGE_COOLDOWN = 2 * 60 * S;

	// ---------------------------------------------------------------- X: Quantum Step
	public static final float STEP_COST = 10f;
	public static final double STEP_RANGE = 32.0;
	public static final int STEP_COOLDOWN = 3 * S;

	// ---------------------------------------------------------------- Shift+X: Quantum Portal
	public static final float PORTAL_COST = 25f;
	public static final double PORTAL_RANGE = 48.0;
	/** The near end opens this far in front of him. */
	public static final double PORTAL_NEAR = 2.5;
	public static final double PORTAL_MIN_APART = 4.0;
	public static final int PORTAL_TICKS = 15 * S;
	/** Half-width and height of a portal's doorway. */
	public static final double PORTAL_HALF_WIDTH = 0.7;
	public static final double PORTAL_HEIGHT = 2.2;
	/** A creature that went through can't go back for this long. */
	public static final int PORTAL_REUSE = S;
	public static final int PORTAL_COOLDOWN = 20 * S;

	// ---------------------------------------------------------------- C: Telepathic Assault
	public static final float TELEPATHY_COST = 20f;
	public static final double TELEPATHY_RANGE = 12.0;
	/** Cosine of the cone's half-angle (0.5 = 60 degrees either side of his look). */
	public static final double TELEPATHY_CONE = 0.5;
	public static final float TELEPATHY_DAMAGE = 16f; // v0.18.7 S tier: a debuff hit, about Thor's Storm Call 22 less the confusion (was 16)
	public static final float TELEPATHY_BOSS_DAMAGE = 22f; // v0.18.7 S tier: bosses take Storm Call's 22 (was 22)
	public static final int TELEPATHY_CONFUSE_TICKS = 6 * S;
	public static final int TELEPATHY_PLAYER_TICKS = 3 * S;
	public static final double TELEPATHY_RIVAL_RADIUS = 10.0;
	public static final int TELEPATHY_COOLDOWN = 10 * S;

	// ---------------------------------------------------------------- Shift+C: Soul Siphon
	public static final float SIPHON_COST = 10f;
	public static final double SIPHON_RANGE = 16.0;
	public static final float SIPHON_DAMAGE = 24f; // v0.18.7 S tier: armour-ignoring and heals half (was 26)
	public static final float SIPHON_HEAL_SHARE = 0.5f;
	public static final float SIPHON_ENERGY = 10f;
	public static final float SIPHON_STRAIN = 20f;
	public static final int SIPHON_COOLDOWN = 6 * S;

	// ---------------------------------------------------------------- V: Cosmic Awareness
	public static final float AWARE_COST = 10f;
	public static final double AWARE_RADIUS = 48.0;
	public static final int AWARE_TICKS = 10 * S;
	public static final int AWARE_COOLDOWN = 15 * S;

	// ---------------------------------------------------------------- Shift+V: Quantum Cocoon / the death save
	public static final float COCOON_COST = 30f;
	public static final int COCOON_TICKS = 4 * S;
	/** The manual cocoon heals this share of his max health over its time. */
	public static final float COCOON_HEAL_SHARE = 0.5f;
	public static final float COCOON_STRAIN_CLEAR = 40f;
	public static final int COCOON_COOLDOWN = 60 * S;
	/** The death save: sealed this long, healed to full over it. */
	public static final int REBIRTH_TICKS = 6 * S;
	public static final int REBIRTH_COOLDOWN = 5 * 60 * S;
	public static final float REBIRTH_BURST_DAMAGE = 12f; // v0.18.7 S tier: the death save burst (was 12)
	public static final double REBIRTH_BURST_RADIUS = 5.0;
	/** Using the Sovereign Birthing Pod: sealed this long (no healing needed). */
	public static final int BIRTH_TICKS = 5 * S;
}
