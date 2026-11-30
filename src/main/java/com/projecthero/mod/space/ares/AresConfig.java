package com.projecthero.mod.space.ares;

import com.projecthero.mod.config.VersionedConfig;

/**
 * v0.17.7 space phase 3: the Ares Colossus's balance, at {@code config/projecthero_ares_colossus.json} (the shared
 * {@link VersionedConfig}, see {@code docs/CONFIGS.md}).
 *
 * <p>Tuned against the other bosses: the Abyssal Behemoth, Doomsday and Darkseid are 3000-HP endgame fights; the Frost Giant Jarl
 * is 1200 and Carnage 1000. The Colossus sits between them -- 2000 HP and armour 14 while its core is shut (a strong but
 * optional Mars boss reached with mid-to-late gear), hits of 10-22 like Doomsday's mid moves, and in phase 3 its armour drops to 4
 * and its exposed core takes {@code coreMultiplier} times damage.
 */
public final class AresConfig {
	public static final VersionedConfig<AresConfig> SPEC = VersionedConfig
			.builder(AresConfig.class, "projecthero_ares_colossus.json", AresConfig::new)
			.balance("stats", "attacks", "phases")
			.introduce(1, "v0.17.7: the Ares Colossus")
			.build();

	private static AresConfig instance = new AresConfig();

	public Integer configVersion;
	public Stats stats = new Stats();
	public Attacks attacks = new Attacks();
	public Phases phases = new Phases();

	public static final class Stats {
		public double health = 2000.0;
		public double armor = 14.0;
		/** Armour once the core is exposed (phase 3). */
		public double exposedArmor = 4.0;
		public double armorToughness = 6.0;
		public double knockbackResistance = 1.0;
		/** Walking speed (attribute; it is slow and heavy). */
		public double speed = 0.20;
		/** It wakes when a player comes within this many blocks of its dais (and stays inside it to fight). */
		public double arenaRadius = 30.0;
		/** With nobody to fight for this long it walks home, goes back to sleep and heals to full. */
		public int resetTicks = 30 * 20;
		public int experience = 400;
	}

	public static final class Attacks {
		/** Ground Slam: the fists' impact (radius 5) and the shockwave ring that rolls out to radius 14 (jump over it). */
		public float slamDamage = 18f;
		public float shockwaveDamage = 10f;
		public double shockwaveRadius = 14.0;
		public int slamCooldownTicks = 100;
		/** Crystal Beam: from the eye crystal, sweeping after the target; damage every 4 ticks while it touches. */
		public float beamDamage = 5f;
		public double beamRange = 32.0;
		public int beamCooldownTicks = 160;
		/** Stomp: point-blank, for anyone under its feet. */
		public float stompDamage = 12f;
		public int stompCooldownTicks = 40;
		/** Phase 2: Martian Raiders it calls in per wave (plus one per extra player), the live cap, and the wave gap. */
		public int raidersPerWave = 3;
		public int raiderCap = 6;
		public int waveGapTicks = 25 * 20;
	}

	public static final class Phases {
		/** Health fractions where phase 2 (dust storm, Raiders) and phase 3 (core exposed, frenzy) begin. */
		public double phase2At = 0.66;
		public double phase3At = 0.33;
		/** Phase 3: damage that lands on the exposed core (a hit from the front at chest height, or any projectile) is multiplied. */
		public float coreMultiplier = 1.75f;
		/** Phase 3: cooldowns are multiplied by this (faster attacks) and walking speed by {@code frenzySpeed}. */
		public double frenzyCooldown = 0.6;
		public double frenzySpeed = 1.35;
	}

	private AresConfig() {
	}

	public static Stats stats() {
		return instance.stats;
	}

	public static Attacks attacks() {
		return instance.attacks;
	}

	public static Phases phases() {
		return instance.phases;
	}

	public static void load() {
		instance = SPEC.load();
	}
}
